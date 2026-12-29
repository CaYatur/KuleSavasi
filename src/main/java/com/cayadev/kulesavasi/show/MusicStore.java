package com.cayadev.kulesavasi.show;

import com.cayadev.kulesavasi.KuleConfig;
import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.show.Clip;
import com.cayadev.kulesavasi.core.show.Tune;
import com.cayadev.kulesavasi.game.ImageStore;
import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Oyuncuların sahne müziği seçimleri ve yükledikleri müzikler. Dosyalar içeriklerinin özetiyle adlandırılır; oyuncudan
 * gelen hiçbir ad dosya yoluna girmez. Müzikler gösteriden çok önce, savaşı yormayacak hızla öteki oyunculara dağıtılır.
 */
public final class MusicStore {
    private static final Gson GSON = new Gson();
    /** Bütün oyunculara birlikte saniyede gönderilen en çok parça: 12 x 8 KB. */
    private static final int PARTS_PER_SECOND = 12;
    /** Aynı oyuncunun iki yüklemesi arasında en az süre, tick. */
    private static final int UPLOAD_REST = 100;

    /** Kayıttaki seçim; alan adları dosyada durur. */
    private static final class Pick {
        String tune = "";
        String own = "";
    }

    private record Sending(String hash, byte[] data, int[] next) {
    }

    private final MinecraftServer server;
    private final Path folder;
    private final Map<String, Pick> picks = new TreeMap<>();
    private final Map<UUID, PartBook> uploads = new HashMap<>();
    private final Map<UUID, Integer> lastUpload = new HashMap<>();
    private final Map<UUID, Deque<Sending>> queues = new LinkedHashMap<>();
    private final Map<UUID, Set<String>> offered = new HashMap<>();
    private final Map<String, byte[]> cache = new LinkedHashMap<>(8, .75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, byte[]> eldest) {
            return size() > 12;
        }
    };

    public MusicStore(MinecraftServer server, Path folder) {
        this.server = server;
        this.folder = folder;
        Path file = folder.resolve("secimler.json");
        if (Files.isRegularFile(file)) {
            try {
                Map<String, Pick> read = GSON.fromJson(Files.readString(file), new TypeToken<Map<String, Pick>>() {
                }.getType());
                if (read != null) {
                    read.forEach((id, pick) -> {
                        if (pick != null) {
                            picks.put(id, pick);
                        }
                    });
                }
            } catch (IOException | JsonParseException e) {
                // Seçimler oyunun gidişini etkilemez; bozuksa herkes hazır müziğe döner.
                KuleSavasi.LOGGER.warn("Müzik seçimleri okunamadı", e);
            }
        }
    }

    private void save() {
        try {
            Files.createDirectories(folder);
            Path fresh = folder.resolve("secimler.json.yeni");
            Files.writeString(fresh, GSON.toJson(picks));
            Files.move(fresh, folder.resolve("secimler.json"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            KuleSavasi.LOGGER.warn("Müzik seçimleri yazılamadı", e);
        }
    }

    private Pick pick(UUID id) {
        return picks.getOrDefault(id.toString(), new Pick());
    }

    /** Oyuncunun sahnede çalacak müziği. Kendi müziği yoksa, kapalıysa veya dosyası gittiyse hazır müzik çalar. */
    public ShowPayloads.Music of(UUID id, String name) {
        Pick pick = pick(id);
        Tune tune = Tune.parse(pick.tune);
        boolean own = Tune.OWN.equals(pick.tune) && KuleConfig.SHOW_CUSTOM_MUSIC.get() && bytes(pick.own) != null;
        return new ShowPayloads.Music(name, (tune == null ? Tune.usual(id) : tune).id(), own ? pick.own : "");
    }

    /** İçeriği özetine uymayan veya bozulmuş dosya yok sayılır. */
    private byte[] bytes(String hash) {
        if (!ImageStore.validId(hash)) {
            return null;
        }
        byte[] known = cache.get(hash);
        if (known != null) {
            return known;
        }
        Path file = folder.resolve(hash + ".ksm");
        try {
            if (Files.isRegularFile(file) && Files.size(file) <= Clip.MAX_BYTES) {
                byte[] data = Files.readAllBytes(file);
                if (Clip.read(data) != null && ImageStore.sha256(data).equals(hash)) {
                    cache.put(hash, data);
                    return data;
                }
            }
        } catch (IOException e) {
            KuleSavasi.LOGGER.warn("Müzik okunamadı: {}", hash, e);
        }
        return null;
    }

    // --- Seçim

    public void choose(ServerPlayer player, String tune) {
        boolean own = Tune.OWN.equals(tune);
        if (!own && Tune.parse(tune) == null || own && pick(player.getUUID()).own.isEmpty()) {
            tell(player);
            return;
        }
        picks.computeIfAbsent(player.getUUID().toString(), id -> new Pick()).tune = tune;
        save();
        tell(player);
        offerAll();
    }

    /** Oyuncuya kendi seçimini bildirir. */
    public void tell(ServerPlayer player) {
        if (player.connection.hasChannel(ShowPayloads.Choice.TYPE)) {
            Pick pick = pick(player.getUUID());
            String tune = Tune.OWN.equals(pick.tune) && !pick.own.isEmpty() ? Tune.OWN : Tune.parse(pick.tune) == null ? Tune.usual(player.getUUID()).id() : pick.tune;
            PacketDistributor.sendToPlayer(player, new ShowPayloads.Choice(tune, pick.own, KuleConfig.SHOW_CUSTOM_MUSIC.get()));
        }
    }

    // --- Yükleme

    public void receive(ServerPlayer player, ShowPayloads.Upload payload) {
        UUID id = player.getUUID();
        if (!KuleConfig.SHOW_CUSTOM_MUSIC.get() || !ImageStore.validId(payload.hash())) {
            uploads.remove(id);
            return;
        }
        PartBook book = uploads.get(id);
        if (book == null || !book.hash().equals(payload.hash()) || book.total() != payload.total()) {
            Integer last = lastUpload.get(id);
            if (payload.index() != 0 || last != null && server.getTickCount() - last < UPLOAD_REST) {
                return;
            }
            lastUpload.put(id, server.getTickCount());
            book = PartBook.open(payload.hash(), payload.total());
            if (book == null) {
                return;
            }
            uploads.put(id, book);
        }
        if (!book.add(payload.index(), payload.data())) {
            uploads.remove(id);
            return;
        }
        if (!book.full()) {
            return;
        }
        uploads.remove(id);
        byte[] data = book.join();
        if (Clip.read(data) == null || !ImageStore.sha256(data).equals(payload.hash())) {
            player.sendSystemMessage(Component.translatable("kulesavasi.music.bad").withStyle(ChatFormatting.RED));
            return;
        }
        try {
            Files.createDirectories(folder);
            Files.write(folder.resolve(payload.hash() + ".ksm"), data);
        } catch (IOException e) {
            KuleSavasi.LOGGER.error("Müzik yazılamadı", e);
            player.sendSystemMessage(Component.translatable("kulesavasi.music.failed").withStyle(ChatFormatting.RED));
            return;
        }
        cache.put(payload.hash(), data);
        Pick pick = picks.computeIfAbsent(id.toString(), key -> new Pick());
        String old = pick.own;
        pick.own = payload.hash();
        pick.tune = Tune.OWN;
        save();
        drop(old);
        tell(player);
        offerAll();
    }

    /** Kimsenin kullanmadığı eski müziği siler. */
    private void drop(String hash) {
        if (!ImageStore.validId(hash) || picks.values().stream().anyMatch(pick -> hash.equals(pick.own))) {
            return;
        }
        cache.remove(hash);
        try {
            Files.deleteIfExists(folder.resolve(hash + ".ksm"));
        } catch (IOException e) {
            KuleSavasi.LOGGER.warn("Eski müzik silinemedi: {}", hash, e);
        }
    }

    // --- Dağıtım

    public void joined(ServerPlayer player) {
        offered.remove(player.getUUID());
        queues.remove(player.getUUID());
        tell(player);
        offerAll();
    }

    public void left(UUID id) {
        offered.remove(id);
        queues.remove(id);
        uploads.remove(id);
    }

    /** Çevrimiçi oyuncuların seçtiği kendi müzikleri herkese duyurulur; kimde yoksa o ister. */
    private void offerAll() {
        if (!KuleConfig.SHOW_CUSTOM_MUSIC.get()) {
            return;
        }
        Set<String> all = new HashSet<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Pick pick = pick(player.getUUID());
            if (Tune.OWN.equals(pick.tune) && bytes(pick.own) != null) {
                all.add(pick.own);
            }
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!player.connection.hasChannel(ShowPayloads.Offer.TYPE)) {
                continue;
            }
            Set<String> known = offered.computeIfAbsent(player.getUUID(), id -> new HashSet<>());
            for (String hash : all) {
                if (known.add(hash)) {
                    PacketDistributor.sendToPlayer(player, new ShowPayloads.Offer(hash));
                }
            }
        }
    }

    /** Yalnız duyurulan müzik istenebilir, aynı bağlantıda bir kez. */
    public void want(ServerPlayer player, String hash) {
        Set<String> known = offered.get(player.getUUID());
        byte[] data = known != null && known.contains(hash) ? bytes(hash) : null;
        Deque<Sending> queue = queues.computeIfAbsent(player.getUUID(), id -> new ArrayDeque<>());
        if (data != null && queue.size() < 32 && queue.stream().noneMatch(sending -> sending.hash.equals(hash))) {
            queue.add(new Sending(hash, data, new int[1]));
        }
    }

    public void tick() {
        if (queues.isEmpty() || server.getTickCount() % 5 != 0) {
            return;
        }
        int left = Math.max(1, PARTS_PER_SECOND / 4);
        for (UUID id : java.util.List.copyOf(queues.keySet())) {
            Deque<Sending> queue = queues.get(id);
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null || queue.isEmpty()) {
                queues.remove(id);
                continue;
            }
            if (left-- > 0) {
                queues.remove(id);
                Sending sending = queue.peek();
                int total = (sending.data.length + ShowPayloads.PART - 1) / ShowPayloads.PART;
                int index = sending.next[0]++;
                int from = index * ShowPayloads.PART;
                byte[] part = java.util.Arrays.copyOfRange(sending.data, from, Math.min(sending.data.length, from + ShowPayloads.PART));
                PacketDistributor.sendToPlayer(player, new ShowPayloads.Part(sending.hash, index, total, part));
                if (index + 1 >= total) {
                    queue.poll();
                }
                if (!queue.isEmpty()) {
                    // Sıra ötekilere geçsin diye sona eklenir.
                    queues.put(id, queue);
                }
            }
        }
    }
}
