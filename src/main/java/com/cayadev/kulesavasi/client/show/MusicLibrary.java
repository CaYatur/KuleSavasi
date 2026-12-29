package com.cayadev.kulesavasi.client.show;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.show.Clip;
import com.cayadev.kulesavasi.game.ImageStore;
import com.cayadev.kulesavasi.show.PartBook;
import com.cayadev.kulesavasi.show.ShowPayloads;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * Öteki oyuncuların yüklediği müzikler, bu bilgisayarda. Savaş sürerken azar azar gelir, içeriğin özetiyle adlandırılıp
 * saklanır ve bir daha indirilmez. Kendi müziğini göndermek de buradan yürür.
 */
final class MusicLibrary {
    /** Saklanan müziklerin en çok sayısı; en eskisi silinir. */
    private static final int KEEP = 60;
    /** Tick başına sunucuya gönderilen parça: saniyede 80 KB. */
    private static final int UPLOAD_EVERY = 2;

    private final Map<String, PartBook> coming = new HashMap<>();
    private final Set<String> ready = new HashSet<>();
    private final Deque<ShowPayloads.Upload> going = new ArrayDeque<>();
    private int goingTotal;
    private int ticks;

    private static Path folder() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("kulesavasi-onbellek").resolve("muzik");
    }

    void clear() {
        coming.clear();
        going.clear();
        ready.clear();
    }

    /** Sunucuda bir müzik olduğu bildirildi; burada yoksa istenir. */
    void offered(String hash) {
        if (!ImageStore.validId(hash) || read(hash) != null) {
            return;
        }
        ClientPacketDistributor.sendToServer(new ShowPayloads.Want(hash));
    }

    void received(ShowPayloads.Part part) {
        if (!ImageStore.validId(part.hash()) || ready.contains(part.hash())) {
            return;
        }
        PartBook book = coming.computeIfAbsent(part.hash(), hash -> PartBook.open(hash, part.total()));
        if (book == null || book.total() != part.total() || !book.add(part.index(), part.data())) {
            coming.remove(part.hash());
            return;
        }
        if (book.full()) {
            coming.remove(part.hash());
            byte[] data = book.join();
            if (Clip.read(data) != null && ImageStore.sha256(data).equals(part.hash())) {
                store(part.hash(), data);
            }
        }
    }

    private void store(String hash, byte[] data) {
        try {
            Path folder = folder();
            Files.createDirectories(folder);
            Files.write(folder.resolve(hash + ".ksm"), data);
            ready.add(hash);
            try (Stream<Path> files = Files.list(folder)) {
                List<Path> all = new ArrayList<>(files.filter(file -> file.getFileName().toString().matches("[0-9a-f]{64}\\.ksm")).toList());
                all.sort(Comparator.comparingLong(file -> file.toFile().lastModified()));
                for (int i = 0; i < all.size() - KEEP; i++) {
                    Files.deleteIfExists(all.get(i));
                }
            }
        } catch (IOException e) {
            KuleSavasi.LOGGER.warn("Müzik saklanamadı", e);
        }
    }

    /** @return burada yoksa veya bozuksa null */
    Clip read(String hash) {
        if (!ImageStore.validId(hash)) {
            return null;
        }
        Path file = folder().resolve(hash + ".ksm");
        try {
            if (Files.isRegularFile(file) && Files.size(file) <= Clip.MAX_BYTES) {
                byte[] data = Files.readAllBytes(file);
                if (ImageStore.sha256(data).equals(hash)) {
                    return Clip.read(data);
                }
            }
        } catch (IOException e) {
            KuleSavasi.LOGGER.warn("Müzik okunamadı", e);
        }
        return null;
    }

    // --- Kendi müziğini gönderme

    /** @return müziğin özeti */
    String upload(Clip clip) {
        byte[] data = clip.bytes();
        String hash = ImageStore.sha256(data);
        store(hash, data);
        going.clear();
        int total = (data.length + ShowPayloads.PART - 1) / ShowPayloads.PART;
        for (int i = 0; i < total; i++) {
            going.add(new ShowPayloads.Upload(hash, i, total,
                    Arrays.copyOfRange(data, i * ShowPayloads.PART, Math.min(data.length, (i + 1) * ShowPayloads.PART))));
        }
        goingTotal = total;
        return hash;
    }

    /** @return gönderilen oran; gönderim yoksa -1 */
    double progress() {
        return going.isEmpty() ? -1 : 1 - going.size() / (double) goingTotal;
    }

    void tick() {
        if (!going.isEmpty() && ++ticks % UPLOAD_EVERY == 0) {
            ClientPacketDistributor.sendToServer(going.poll());
        }
    }
}
