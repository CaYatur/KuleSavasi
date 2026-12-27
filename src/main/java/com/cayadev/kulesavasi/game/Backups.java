package com.cayadev.kulesavasi.game;

import com.cayadev.kulesavasi.KuleConfig;
import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.ArenaLayout;
import com.cayadev.kulesavasi.core.ArenaSettings;
import com.cayadev.kulesavasi.core.Box;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.StateFile;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.TeamState;
import com.cayadev.kulesavasi.rules.Context;
import com.google.gson.Gson;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntitySpawnRequest;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;

/** Kendiliğinden yedek, geri yükleme ve bitmiş maçların kalıcı arşivi. */
public final class Backups {
    private static final DateTimeFormatter NAME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    /** İstemciye bildir; komşu, eşya düşürme ve blok varlığı yan etkileri olmasın. */
    static final int FLAGS = Block.UPDATE_CLIENTS | 816;
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final Gson GSON = new Gson();

    private final GameService game;
    private final Snapshots store;
    private final ExecutorService writer = Executors.newSingleThreadExecutor(work -> {
        Thread thread = new Thread(work, "Kule Savaşı yedek");
        thread.setDaemon(true);
        return thread;
    });
    private final ArrayDeque<Integer> oldArenas = new ArrayDeque<>();
    private OldArena oldArena;
    private Restore restore;
    private boolean loading;
    private long lastClock = Long.MIN_VALUE;

    Backups(GameService game) {
        this.game = game;
        Path world = game.server().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        this.store = new Snapshots(Backup.folder(game.server()).resolve(world.getFileName().toString()));
    }

    public Snapshots store() {
        return store;
    }

    public static String now() {
        return LocalDateTime.now().format(NAME);
    }

    void close() {
        writer.shutdown();
        try {
            if (!writer.awaitTermination(2, TimeUnit.MINUTES)) {
                KuleSavasi.LOGGER.error("Son yedek yazılamadan sunucu kapandı, bir önceki yedek duruyor");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // --- Alma

    /** Açık maçın görüntüsünü alır, arka planda yazar. */
    public String take(String reason, Consumer<Boolean> whenDone) {
        // Deneme sürüyorsa önce geri alınır, yarım hâli yedeğe girmez.
        game.traps().trial().finish();
        Match match = game.match();
        long started = System.nanoTime();
        Snapshots.Copy copy = copy(match, reason);
        lastClock = match.clock();
        long millis = (System.nanoTime() - started) / 1_000_000;
        boolean archive = reason.equals("raunt-basi") || reason.equals("raunt-sonu");
        writer.execute(() -> {
            boolean done = true;
            try {
                store.write(copy, store.backups());
                if (archive) {
                    archive(copy.index, copy.index.match + "-r" + copy.index.round + (reason.equals("raunt-basi") ? "-bas" : "-son"));
                }
                store.prune(KuleConfig.BACKUP_KEEP.get());
            } catch (IOException | RuntimeException e) {
                KuleSavasi.LOGGER.error("Yedek yazılamadı, önceki yedekler duruyor", e);
                done = false;
            }
            boolean result = done;
            KuleSavasi.LOGGER.info("Yedek {} ({}): kopya {} ms, yazma {}", copy.index.name, reason, millis, done ? "tamam" : "başarısız");
            game.server().execute(() -> whenDone.accept(result));
        });
        return copy.index.name;
    }

    private void archive(Snapshots.Index source, String name) throws IOException {
        Snapshots.Index index = GSON.fromJson(GSON.toJson(source), Snapshots.Index.class);
        index.name = name;
        // Arşivden 'Devam et' için maç durumu (state) ve oyuncu verisi (players) korunur.
        List<Snapshots.Part> parts = List.copyOf(index.chunks);
        index.chunks.clear();
        Snapshots.Copy empty = new Snapshots.Copy(index);
        index.chunks.addAll(parts);
        store.write(empty, store.archive());
    }

    private Snapshots.Copy copy(Match match, String reason) {
        ArenaLayout layout = match.layout();
        Snapshots.Index index = new Snapshots.Index();
        String name = now();
        Set<String> taken = new HashSet<>();
        store.list(store.backups()).forEach(old -> taken.add(old.name));
        index.name = name;
        for (int i = 2; taken.contains(index.name) || index.name.equals(lastName); i++) {
            index.name = name + "_" + i;
        }
        lastName = index.name;
        index.time = System.currentTimeMillis();
        index.reason = reason;
        index.match = match.id();
        index.round = match.round();
        index.phase = match.phase().name();
        index.clock = match.clock();
        index.box = layout.inner().expandSides(1);
        index.originX = match.originX();
        index.originZ = match.originZ();
        index.groundY = layout.groundY();
        index.finished = match.phase() == Phase.ENDED;
        index.winner = match.winner() == null ? "" : match.winner().key();
        for (TeamState team : match.teams()) {
            Snapshots.TeamInfo info = new Snapshots.TeamInfo();
            info.color = team.color().key();
            info.name = team.name();
            info.area = layout.area(team.slot());
            for (PlayerState player : match.members(team.color())) {
                info.players.add(player.name());
            }
            index.teams.add(info);
        }
        index.state = StateFile.toJson(game.state());
        Snapshots.Copy copy = new Snapshots.Copy(index);
        copy.players = players(match);
        ServerLevel level = game.arena();
        for (int cx = index.box.minX() >> 4; cx <= index.box.maxX() >> 4; cx++) {
            for (int cz = index.box.minZ() >> 4; cz <= index.box.maxZ() >> 4; cz++) {
                copy.chunks.add(Snapshots.copy(level, cx, cz));
            }
        }
        return copy;
    }

    private String lastName = "";

    private RegistryOps<Tag> ops() {
        return game.server().registryAccess().createSerializationContext(NbtOps.INSTANCE);
    }

    private CompoundTag players(Match match) {
        CompoundTag tag = new CompoundTag();
        for (PlayerState state : match.players()) {
            ServerPlayer player = game.server().getPlayerList().getPlayer(state.id());
            if (player == null || player.level() != game.arena()) {
                continue;
            }
            CompoundTag one = new CompoundTag();
            one.put("hal", SavedPlayer.CODEC.encodeStart(ops(), SavedPlayer.of(player)).getOrThrow());
            if (player.hasData(ModAttachments.BATTLE_GEAR)) {
                one.put("donanim", SavedPlayer.CODEC.encodeStart(ops(), player.getData(ModAttachments.BATTLE_GEAR)).getOrThrow());
            }
            tag.put(state.id().toString(), one);
        }
        return tag;
    }

    // --- Zaman

    void tick() {
        Match match = game.match();
        if (restore != null) {
            if (restore.tick()) {
                Restore done = restore;
                restore = null;
                finish(done);
            }
            return;
        }
        if (match != null && (match.phase() == Phase.BUILD || match.phase() == Phase.COUNTDOWN)) {
            if (lastClock == Long.MIN_VALUE || lastClock > match.clock()) {
                lastClock = match.clock();
            }
            if (match.clock() - lastClock >= KuleConfig.BACKUP_INTERVAL.get() * 20L) {
                take("aralik", done -> {
                    if (!done) {
                        game.broadcast(Component.translatable("kulesavasi.backup.failed").withStyle(ChatFormatting.RED));
                    }
                });
            }
        }
        if (oldArena != null || !oldArenas.isEmpty()) {
            tickOldArenas();
        }
    }

    /** Geri yükleme sürerken kimse blok değiştiremez ve maç ilerlemez. */
    public boolean busy() {
        return restore != null || loading;
    }

    /** Görüntünün bütün parçalarını arka planda okur. Okunamazsa null verir. */
    void load(Snapshots.Index index, Consumer<List<Snapshots.Loaded>> then) {
        writer.execute(() -> {
            List<Snapshots.Loaded> parts = new ArrayList<>();
            boolean done = true;
            try {
                for (Snapshots.Part part : index.chunks) {
                    parts.add(store.load(part));
                }
            } catch (Throwable e) {
                KuleSavasi.LOGGER.error("Arşiv okunamadı: {}", index.name, e);
                done = false;
            }
            List<Snapshots.Loaded> result = done ? parts : null;
            game.server().execute(() -> then.accept(result));
        });
    }

    /** Arşivdeki bir görüntüden blok okur; dünyaya dokunmaz. Görüntü yoksa null verir. */
    public void read(String name, Box area, Consumer<java.util.function.Function<net.minecraft.core.BlockPos, net.minecraft.world.level.block.state.BlockState>> then) {
        writer.execute(() -> {
            java.util.Map<Long, Snapshots.Loaded> parts = new java.util.HashMap<>();
            for (Snapshots.Index index : store.list(store.archive())) {
                if (!index.name.equals(name)) {
                    continue;
                }
                for (Snapshots.Part part : index.chunks) {
                    if (part.x() >= area.minX() >> 4 && part.x() <= area.maxX() >> 4 && part.z() >= area.minZ() >> 4 && part.z() <= area.maxZ() >> 4) {
                        try {
                            parts.put(net.minecraft.world.level.ChunkPos.pack(part.x(), part.z()), store.load(part));
                        } catch (IOException | RuntimeException e) {
                            KuleSavasi.LOGGER.error("Arşiv parçası okunamadı: {}", name, e);
                        }
                    }
                }
            }
            game.server().execute(() -> then.accept(parts.isEmpty() ? null : pos -> {
                Snapshots.Loaded part = parts.get(net.minecraft.world.level.ChunkPos.pack(pos.getX() >> 4, pos.getZ() >> 4));
                int section = part == null ? -1 : (pos.getY() >> 4) - part.minSection();
                if (section < 0 || section >= part.sections().length || part.sections()[section] == null) {
                    return null;
                }
                return part.sections()[section][(pos.getY() & 15) << 8 | (pos.getZ() & 15) << 4 | pos.getX() & 15];
            }));
        });
    }

    public List<String> archived() {
        return Snapshots.list(store.archive()).stream().map(index -> index.name).toList();
    }

    // --- Geri yükleme

    public Snapshots.Index find(String name) {
        for (Snapshots.Index index : store.list(store.backups())) {
            if (index.name.equals(name)) {
                return index;
            }
        }
        return null;
    }

    public Snapshots.Index findArchived(String name) {
        for (Snapshots.Index index : Snapshots.list(store.archive())) {
            if (index.name.equals(name)) {
                return index;
            }
        }
        return null;
    }

    /** Arşivdeki bir maçı aktif arena dünyasına geri yükleyip kaldığı yerden devam ettirir (Gez'den ayrıdır). */
    public boolean resumeFromArchive(Snapshots.Index index) {
        if (busy() || index == null || index.state == null || index.state.isEmpty()) {
            return false;
        }
        Match preview;
        try {
            preview = StateFile.fromJson(index.state).match();
        } catch (RuntimeException e) {
            KuleSavasi.LOGGER.error("Arşiv maç durumu çözülemedi: {}", index.name, e);
            return false;
        }
        if (preview == null) {
            return false;
        }
        preview.resumeFromArchive();
        ArenaLayout layout = preview.layout();
        Box area = layout.inner();
        loading = true;
        game.traps().reset();
        writer.execute(() -> {
            try {
                List<Snapshots.Loaded> parts = new ArrayList<>();
                for (Snapshots.Part part : index.chunks) {
                    if (part.x() >= area.minX() >> 4 && part.x() <= area.maxX() >> 4 && part.z() >= area.minZ() >> 4 && part.z() <= area.maxZ() >> 4) {
                        parts.add(store.load(part));
                    }
                }
                CompoundTag players = index.players != null && !index.players.isEmpty() ? store.read(index.players) : new CompoundTag();
                game.server().execute(() -> {
                    loading = false;
                    restore = new Restore(game.arena(), layout, area, parts, index, null, players, true);
                });
            } catch (IOException | RuntimeException e) {
                KuleSavasi.LOGGER.error("Arşivden devam edilemedi: {}", index.name, e);
                game.server().execute(() -> {
                    loading = false;
                    game.broadcast(Component.translatable("kulesavasi.backup.failed").withStyle(ChatFormatting.RED));
                });
            }
        });
        return true;
    }

    /**
     * Önce şu anki hâlin yedeğini alır, sonra görüntüyü geri koyar.
     *
     * @param scope yalnız bu takımın alanı; null ise bütün arena, maçın durumu ve oyuncular
     */
    public boolean restore(Snapshots.Index index, TeamColor scope) {
        Match match = game.match();
        if (busy() || match == null || !match.id().equals(index.match)) {
            return false;
        }
        Box area = scope == null ? match.layout().inner() : match.layout().area(match.team(scope).slot());
        loading = true;
        game.traps().reset();
        take("geri-yukleme-oncesi", saved -> {
        });
        writer.execute(() -> {
            try {
                List<Snapshots.Loaded> parts = new ArrayList<>();
                for (Snapshots.Part part : index.chunks) {
                    if (part.x() >= area.minX() >> 4 && part.x() <= area.maxX() >> 4 && part.z() >= area.minZ() >> 4 && part.z() <= area.maxZ() >> 4) {
                        parts.add(store.load(part));
                    }
                }
                CompoundTag players = scope == null ? store.read(index.players) : null;
                game.server().execute(() -> {
                    loading = false;
                    restore = new Restore(game.arena(), match.layout(), area, parts, index, scope, players, false);
                });
            } catch (IOException | RuntimeException e) {
                KuleSavasi.LOGGER.error("Yedek okunamadı, dünyaya dokunulmadı: {}", index.name, e);
                game.server().execute(() -> {
                    loading = false;
                    game.broadcast(Component.translatable("kulesavasi.backup.failed").withStyle(ChatFormatting.RED));
                });
            }
        });
        return true;
    }

    private void finish(Restore done) {
        if (done.scope == null) {
            Match restored = StateFile.fromJson(done.index.state).match();
            if (done.fromArchive) {
                restored.resumeFromArchive();
            } else {
                restored.votes().clear();
            }
            for (PlayerState player : restored.players()) {
                restored.setOnline(player.id(), game.server().getPlayerList().getPlayer(player.id()) != null);
            }
            restored.drainEvents();
            game.state().setMatch(restored);
            for (PlayerState state : restored.players()) {
                ServerPlayer player = game.server().getPlayerList().getPlayer(state.id());
                if (player != null) {
                    CompoundTag saved = done.players == null ? null : done.players.getCompound(state.id().toString()).orElse(null);
                    if (saved != null) {
                        applyPlayer(player, saved);
                    } else if (done.fromArchive) {
                        game.players().sendHome(player, restored, state);
                    }
                } else if (!done.fromArchive) {
                    game.state().waitingRestore().put(state.id(), done.index.name);
                }
            }
            game.continueFrom(restored);
        }
        lastClock = game.match().clock();
        game.broadcast(Component.translatable(done.fromArchive ? "kulesavasi.archive.resumed" : "kulesavasi.backup.restored", done.index.name).withStyle(ChatFormatting.GREEN));
        game.save();
    }

    private void applyPlayer(ServerPlayer player, CompoundTag tag) {
        if (tag == null) {
            return;
        }
        SavedPlayer.CODEC.parse(ops(), tag.get("hal")).result().ifPresent(saved -> {
            player.closeContainer();
            player.stopRiding();
            player.teleportTo(game.arena(), saved.position().x, saved.position().y, saved.position().z, Set.of(), saved.yaw(), saved.pitch(), true);
            saved.giveItems(player);
            player.setHealth(Math.max(1, saved.health()));
            player.getFoodData().setFoodLevel(saved.food());
        });
        player.removeData(ModAttachments.BATTLE_GEAR);
        if (tag.contains("donanim")) {
            SavedPlayer.CODEC.parse(ops(), tag.get("donanim")).result().ifPresent(gear -> player.setData(ModAttachments.BATTLE_GEAR, gear));
        }
    }

    /** Yedek yüklenirken çevrimdışı olan oyuncu dönünce kendi hâline getirilir. */
    void applyWaiting(ServerPlayer player) {
        String name = game.state().waitingRestore().remove(player.getUUID());
        Snapshots.Index index = name == null ? null : find(name);
        if (index == null || game.match() == null || !index.match.equals(game.match().id())) {
            return;
        }
        try {
            applyPlayer(player, store.read(index.players).getCompound(player.getUUID().toString()).orElse(null));
        } catch (IOException e) {
            KuleSavasi.LOGGER.error("{} için yedekteki hâli okunamadı", player.getScoreboardName(), e);
        }
    }

    /** Görüntüyü parça parça dünyaya koyar. */
    private static final class Restore {
        private final ServerLevel level;
        private final ArenaLayout layout;
        private final Box area;
        private final ArrayDeque<Snapshots.Loaded> parts;
        private final int total;
        private final Snapshots.Index index;
        private final TeamColor scope;
        private final CompoundTag players;
        private final boolean fromArchive;

        Restore(ServerLevel level, ArenaLayout layout, Box area, List<Snapshots.Loaded> parts, Snapshots.Index index, TeamColor scope, CompoundTag players, boolean fromArchive) {
            this.level = level;
            this.layout = layout;
            this.area = area;
            this.parts = new ArrayDeque<>(parts);
            this.total = Math.max(1, parts.size());
            this.index = index;
            this.scope = scope;
            this.players = players;
            this.fromArchive = fromArchive;
        }

        boolean tick() {
            long end = System.nanoTime() + KuleConfig.BUILD_MILLIS.get() * 1_000_000L;
            Context.asSystem(() -> {
                while (!parts.isEmpty() && System.nanoTime() < end) {
                    // Orta duvarın yeri maçın aşamasına göre ayrıca kurulur veya indirilir.
                    apply(level, parts.poll(), area, 0, 0, (x, y, z) -> y <= layout.groundY() || !layout.isMiddleWallColumn(x, z));
                }
            });
            return parts.isEmpty();
        }

        int percent() {
            return 100 - parts.size() * 100 / total;
        }
    }

    interface Filter {
        boolean test(int x, int y, int z);
    }

    /** Bir parçayı verilen kaydırmayla dünyaya koyar. Yalnız {@code area} içine (kaydırılmış hâliyle) dokunur. */
    static void apply(ServerLevel level, Snapshots.Loaded part, Box area, int dx, int dz, Filter filter) {
        int cx = part.x() + (dx >> 4);
        int cz = part.z() + (dz >> 4);
        LevelChunk chunk = level.getChunk(cx, cz);
        int baseX = SectionPos.sectionToBlockCoord(cx);
        int baseZ = SectionPos.sectionToBlockCoord(cz);
        AABB space = new AABB(Math.max(baseX, area.minX()), area.minY(), Math.max(baseZ, area.minZ()),
                Math.min(baseX + 16, area.maxX() + 1), area.maxY() + 1, Math.min(baseZ + 16, area.maxZ() + 1));
        for (Entity entity : level.getEntities((Entity) null, space, Snapshots::kept)) {
            entity.discard();
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < part.sections().length; i++) {
            BlockState[] states = part.sections()[i];
            int baseY = SectionPos.sectionToBlockCoord(part.minSection() + i);
            int own = chunk.getSectionIndex(baseY);
            if (own < 0 || own >= chunk.getSectionsCount() || baseY > area.maxY() || baseY + 15 < area.minY()
                    || states == null && chunk.getSection(own).hasOnlyAir()) {
                continue;
            }
            for (int n = 0; n < 4096; n++) {
                int x = baseX + (n & 15);
                int y = baseY + (n >> 8);
                int z = baseZ + (n >> 4 & 15);
                if (!area.contains(x, y, z) || !filter.test(x, y, z)) {
                    continue;
                }
                BlockState wanted = states == null ? AIR : states[n];
                if (chunk.getSection(own).getBlockState(n & 15, n >> 8, n >> 4 & 15) != wanted) {
                    level.setBlock(pos.set(x, y, z), wanted, FLAGS);
                }
            }
        }
        for (CompoundTag tag : part.blockEntities()) {
            CompoundTag moved = tag.copy();
            BlockPos at = new BlockPos(tag.getIntOr("x", 0) + dx, tag.getIntOr("y", 0), tag.getIntOr("z", 0) + dz);
            moved.putInt("x", at.getX());
            moved.putInt("z", at.getZ());
            BlockEntity entity = area.contains(at.getX(), at.getY(), at.getZ()) ? level.getBlockEntity(at) : null;
            if (entity != null) {
                entity.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), moved));
                entity.setChanged();
                level.sendBlockUpdated(at, entity.getBlockState(), entity.getBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        for (CompoundTag tag : part.entities()) {
            Entity entity = EntityType.loadEntityRecursive(tag.copy(), level, new EntitySpawnRequest(EntitySpawnReason.LOAD, false), loaded -> {
                if (dx != 0 || dz != 0) {
                    loaded.snapTo(loaded.getX() + dx, loaded.getY(), loaded.getZ() + dz, loaded.getYRot(), loaded.getXRot());
                    loaded.setUUID(UUID.randomUUID());
                }
                return loaded;
            });
            if (entity != null && space.contains(entity.position())) {
                level.addFreshEntity(entity);
            }
        }
    }

    public int percent() {
        return restore == null ? loading ? 0 : -1 : restore.percent();
    }

    // --- Eski sürümde kalan arenalar

    /** Arşivi olmayan eski arenaları sıraya koyar. Arenalar dünyadan hiç silinmediği için sonradan da arşivlenebilir. */
    void queueOldArenas() {
        Set<Integer> known = new HashSet<>();
        store.list(store.archive()).forEach(index -> known.add(index.originX));
        for (int i = 0; i < game.state().arenaCount(); i++) {
            int x = i * GameService.ARENA_STEP;
            if (!known.contains(x) && (game.match() == null || game.match().originX() != x)) {
                oldArenas.add(x);
            }
        }
    }

    private static final class OldArena {
        final Snapshots.Copy copy;
        final ArrayDeque<int[]> chunks = new ArrayDeque<>();

        OldArena(Snapshots.Copy copy) {
            this.copy = copy;
        }
    }

    private void tickOldArenas() {
        if (oldArena == null) {
            int x = oldArenas.poll();
            Box box = findWalls(game.arena(), x);
            if (box == null) {
                return;
            }
            Snapshots.Index index = new Snapshots.Index();
            index.name = "eski-arena-" + (x / GameService.ARENA_STEP + 1);
            index.time = System.currentTimeMillis();
            index.reason = "eski-arena";
            index.match = "";
            index.round = 1;
            index.phase = Phase.ENDED.name();
            index.finished = true;
            index.box = box;
            index.originX = x;
            index.groundY = ArenaSettings.GROUND_Y;
            oldArena = new OldArena(new Snapshots.Copy(index));
            for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
                for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                    oldArena.chunks.add(new int[] {cx, cz});
                }
            }
            return;
        }
        for (int i = 0; i < 2 && !oldArena.chunks.isEmpty(); i++) {
            int[] at = oldArena.chunks.poll();
            oldArena.copy.chunks.add(Snapshots.copy(game.arena(), at[0], at[1]));
        }
        if (oldArena.chunks.isEmpty()) {
            Snapshots.Copy copy = oldArena.copy;
            oldArena = null;
            writer.execute(() -> {
                try {
                    store.write(copy, store.archive());
                    KuleSavasi.LOGGER.info("Eski arena arşive alındı: {}", copy.index.name);
                } catch (IOException | RuntimeException e) {
                    KuleSavasi.LOGGER.error("Eski arena arşivlenemedi", e);
                }
            });
        }
    }

    /** Dış duvarı arayarak eski arenanın kutusunu bulur; arena yoksa null. */
    private static Box findWalls(ServerLevel level, int originX) {
        int y = ArenaSettings.GROUND_Y + 1;
        int reach = -1;
        for (int d = 10; d < 330; d++) {
            if (level.getBlockState(new BlockPos(originX + d, y, 5)).is(Blocks.BEDROCK)) {
                reach = d;
                break;
            }
        }
        if (reach < 0) {
            return null;
        }
        int maxZ = -1;
        int minZ = 1;
        for (int d = 6; d < 330 && maxZ < 0; d++) {
            maxZ = level.getBlockState(new BlockPos(originX + 5, y, d)).is(Blocks.BEDROCK) ? d : -1;
        }
        for (int d = 0; d > -330 && minZ > 0; d--) {
            minZ = level.getBlockState(new BlockPos(originX + 5, y, d)).is(Blocks.BEDROCK) ? d : 1;
        }
        if (maxZ < 0 || minZ > 0) {
            return null;
        }
        int top = y;
        while (top < 300 && level.getBlockState(new BlockPos(originX + reach, top + 1, 5)).is(Blocks.BEDROCK)) {
            top++;
        }
        return new Box(originX - 1 - reach, ArenaSettings.GROUND_Y - ArenaSettings.MAX_UNDERGROUND, minZ, originX + reach, top, maxZ);
    }
}
