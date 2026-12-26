package com.cayadev.kulesavasi.game;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.Box;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.channels.FileChannel;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import java.util.zip.GZIPOutputStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;

/**
 * Arenanın görüntüleri. Her 16 x 16'lık parça içeriğinin özetiyle adlandırılan ayrı bir dosyadır; değişmeyen
 * parça yeniden yazılmaz, bu yüzden sık yedek az yer tutar. Görüntünün listesi en son yazılır: yarıda kalan
 * yazma eski görüntüleri bozmaz, yalnız kendisi listede görünmez.
 *
 * <p>Biçim sürümlüdür ({@link Index#version}). Yedekler ve kalıcı arşiv aynı biçimi kullanır.
 */
public final class Snapshots {
    public static final int VERSION = 1;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** Görüntünün listesi. */
    public static final class Index {
        public int version = VERSION;
        public String name;
        /** Bitiş anı, epoch milisaniye. */
        public long time;
        /** Yedek nedeni: "aralik", "elle", "raunt-basi" ve benzeri. */
        public String reason;
        public String match;
        public int round;
        public String phase;
        public long clock;
        public Box box;
        public int originX;
        public int originZ;
        public int groundY;
        public List<TeamInfo> teams = new ArrayList<>();
        /** Kazanan takımın rengi; berabere veya bitmemişse boş. */
        public String winner = "";
        public boolean finished;
        public List<Part> chunks = new ArrayList<>();
        /** Yedekte maçın durumu (durum.json içeriği) ve oyuncular; arşivde boş. */
        public String state = "";
        public String players = "";
    }

    public static final class TeamInfo {
        public String color;
        public String name;
        public Box area;
        public List<String> players = new ArrayList<>();
    }

    public record Part(int x, int z, String hash) {
    }

    /** Ana iş parçacığında alınan kopya; yazmak için dünyaya artık bakılmaz. */
    public static final class Copy {
        final Index index;
        final List<ChunkCopy> chunks = new ArrayList<>();
        CompoundTag players;

        Copy(Index index) {
            this.index = index;
        }
    }

    record ChunkCopy(int x, int z, int minSection, LevelChunkSection[] sections, List<CompoundTag> blockEntities, List<CompoundTag> entities) {
    }

    /** Geri yüklenecek parça. */
    public record Loaded(int x, int z, int minSection, BlockState[][] sections, List<CompoundTag> blockEntities, List<CompoundTag> entities) {
    }

    private final Path root;

    Snapshots(Path root) {
        this.root = root;
    }

    public Path backups() {
        return root.resolve("yedekler");
    }

    public Path archive() {
        return root.resolve("arsiv");
    }

    private Path blob(String hash) {
        return root.resolve("parcalar").resolve(hash.substring(0, 2)).resolve(hash + ".nbt.gz");
    }

    // --- Kopyalama (sunucu iş parçacığı)

    /** Parçayı dünyadan kopyalar. Yüklü değilse yükler. */
    static ChunkCopy copy(ServerLevel level, int cx, int cz) {
        LevelChunk chunk = level.getChunk(cx, cz);
        LevelChunkSection[] sections = new LevelChunkSection[chunk.getSectionsCount()];
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = chunk.getSection(i);
            sections[i] = section.hasOnlyAir() ? null : section.copy();
        }
        List<CompoundTag> blockEntities = new ArrayList<>();
        for (BlockEntity entity : chunk.getBlockEntities().values()) {
            blockEntities.add(entity.saveWithFullMetadata(level.registryAccess()));
        }
        blockEntities.sort(java.util.Comparator.comparingLong(tag -> BlockPos.asLong(tag.getIntOr("x", 0), tag.getIntOr("y", 0), tag.getIntOr("z", 0))));
        List<CompoundTag> entities = new ArrayList<>();
        int x = SectionPos.sectionToBlockCoord(cx);
        int z = SectionPos.sectionToBlockCoord(cz);
        AABB space = new AABB(x, level.getMinY(), z, x + 16, level.getMaxY() + 1, z + 16);
        for (Entity entity : level.getEntities((Entity) null, space, Snapshots::kept)) {
            if (entity.getBlockX() >> 4 != cx || entity.getBlockZ() >> 4 != cz) {
                continue;
            }
            TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            if (entity.save(output)) {
                entities.add(output.buildResult());
            }
        }
        return new ChunkCopy(cx, cz, chunk.getSectionYFromSectionIndex(0), sections, blockEntities, entities);
    }

    /** Eşya çerçevesi, zırh askısı, tablo, vagon gibi kalıcı varlıklar. */
    static boolean kept(Entity entity) {
        return !(entity instanceof Player || entity instanceof PrimedTnt || entity instanceof Projectile || entity instanceof ItemEntity
                || entity instanceof FallingBlockEntity) && !entity.isPassenger() && entity.shouldBeSaved();
    }

    // --- Yazma (arka plan)

    /** Kopyayı yazar, listesini verilen klasöre koyar. */
    void write(Copy copy, Path folder) throws IOException {
        for (ChunkCopy chunk : copy.chunks) {
            copy.index.chunks.add(new Part(chunk.x(), chunk.z(), store(encode(chunk))));
        }
        if (copy.players != null) {
            copy.index.players = store(copy.players);
        }
        replace(folder.resolve(copy.index.name + ".json"), GSON.toJson(copy.index).getBytes(StandardCharsets.UTF_8));
    }

    private static CompoundTag encode(ChunkCopy chunk) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("surum", VERSION);
        tag.putInt("enalt", chunk.minSection());
        ListTag sections = new ListTag();
        for (int i = 0; i < chunk.sections().length; i++) {
            LevelChunkSection section = chunk.sections()[i];
            if (section == null) {
                continue;
            }
            Map<BlockState, Integer> palette = new IdentityHashMap<>();
            ListTag names = new ListTag();
            int[] data = new int[4096];
            for (int n = 0; n < 4096; n++) {
                BlockState state = section.getBlockState(n & 15, n >> 8, n >> 4 & 15);
                Integer id = palette.get(state);
                if (id == null) {
                    id = palette.size();
                    palette.put(state, id);
                    names.add(NbtUtils.writeBlockState(state));
                }
                data[n] = id;
            }
            CompoundTag one = new CompoundTag();
            one.putInt("sira", i);
            one.put("bloklar", names);
            if (palette.size() > 1) {
                if (palette.size() <= 256) {
                    byte[] small = new byte[4096];
                    for (int n = 0; n < 4096; n++) {
                        small[n] = (byte) data[n];
                    }
                    one.putByteArray("veri", small);
                } else {
                    one.putIntArray("genis", data);
                }
            }
            sections.add(one);
        }
        tag.put("katlar", sections);
        tag.put("icerik", list(chunk.blockEntities()));
        tag.put("varliklar", list(chunk.entities()));
        return tag;
    }

    private static ListTag list(List<CompoundTag> tags) {
        ListTag list = new ListTag();
        list.addAll(tags);
        return list;
    }

    private String store(CompoundTag tag) throws IOException {
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        NbtIo.write(tag, new DataOutputStream(raw));
        byte[] bytes = raw.toByteArray();
        String hash;
        try {
            hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)).substring(0, 40);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        Path file = blob(hash);
        if (!Files.exists(file)) {
            ByteArrayOutputStream packed = new ByteArrayOutputStream();
            try (GZIPOutputStream gzip = new GZIPOutputStream(packed)) {
                gzip.write(bytes);
            }
            replace(file, packed.toByteArray());
        }
        return hash;
    }

    /** Önce geçici dosyaya yazar, diske indirir, sonra yerine koyar. */
    private static void replace(Path file, byte[] bytes) throws IOException {
        Files.createDirectories(file.getParent());
        Path temporary = file.resolveSibling(file.getFileName() + ".yeni");
        try (FileChannel channel = FileChannel.open(temporary, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
            java.nio.ByteBuffer buffer = java.nio.ByteBuffer.wrap(bytes);
            while (buffer.hasRemaining()) {
                channel.write(buffer);
            }
            channel.force(true);
        }
        Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    // --- Okuma

    /** Klasördeki görüntüler, en yenisi başta. Okunamayan dosya atlanır. */
    static List<Index> list(Path folder) {
        List<Index> result = new ArrayList<>();
        if (!Files.exists(folder)) {
            return result;
        }
        try (Stream<Path> files = Files.list(folder)) {
            for (Path file : files.filter(path -> path.getFileName().toString().endsWith(".json")).toList()) {
                try {
                    Index index = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), Index.class);
                    if (index != null && index.version <= VERSION && index.name != null) {
                        result.add(index);
                    }
                } catch (IOException | RuntimeException e) {
                    KuleSavasi.LOGGER.warn("Görüntü listesi okunamadı, atlandı: {}", file, e);
                }
            }
        } catch (IOException e) {
            KuleSavasi.LOGGER.error("Görüntüler okunamadı: {}", folder, e);
        }
        result.sort(java.util.Comparator.comparingLong((Index index) -> index.time).reversed());
        return result;
    }

    CompoundTag read(String hash) throws IOException {
        return NbtIo.readCompressed(new ByteArrayInputStream(Files.readAllBytes(blob(hash))), NbtAccounter.unlimitedHeap());
    }

    /** Parçayı okur; kimliği artık bilinmeyen blok hava olur. */
    Loaded load(Part part) throws IOException {
        CompoundTag tag = read(part.hash());
        int count = 0;
        ListTag list = tag.getListOrEmpty("katlar");
        for (Tag entry : list) {
            count = Math.max(count, ((CompoundTag) entry).getIntOr("sira", 0) + 1);
        }
        BlockState[][] sections = new BlockState[Math.max(count, 24)][];
        for (Tag entry : list) {
            CompoundTag one = (CompoundTag) entry;
            ListTag names = one.getListOrEmpty("bloklar");
            BlockState[] palette = new BlockState[names.size()];
            for (int i = 0; i < palette.length; i++) {
                palette[i] = NbtUtils.readBlockState(BuiltInRegistries.BLOCK, (CompoundTag) names.get(i));
            }
            BlockState[] states = new BlockState[4096];
            byte[] small = one.getByteArray("veri").orElse(null);
            int[] wide = one.getIntArray("genis").orElse(null);
            for (int n = 0; n < 4096; n++) {
                int id = small != null ? small[n] & 255 : wide != null ? wide[n] : 0;
                states[n] = id < palette.length ? palette[id] : Blocks.AIR.defaultBlockState();
            }
            sections[one.getIntOr("sira", 0)] = states;
        }
        return new Loaded(part.x(), part.z(), tag.getIntOr("enalt", -4), sections, tags(tag, "icerik"), tags(tag, "varliklar"));
    }

    private static List<CompoundTag> tags(CompoundTag tag, String key) {
        List<CompoundTag> result = new ArrayList<>();
        for (Tag entry : tag.getListOrEmpty(key)) {
            result.add((CompoundTag) entry);
        }
        return result;
    }

    // --- Temizlik

    /** En yeni {@code keep} yedek kalır. Arşivin kullandığı parçalara hiç dokunulmaz. */
    void prune(int keep) throws IOException {
        List<Index> kept = list(backups());
        if (kept.size() <= keep) {
            return;
        }
        for (Index old : kept.subList(keep, kept.size())) {
            Files.deleteIfExists(backups().resolve(old.name + ".json"));
        }
        Set<String> used = new HashSet<>();
        for (Path folder : List.of(backups(), archive())) {
            try (Stream<Path> files = Files.exists(folder) ? Files.list(folder) : Stream.empty()) {
                for (Path file : files.filter(path -> path.getFileName().toString().endsWith(".json")).toList()) {
                    // Okunamayan bir liste varken hiçbir parça silinmez.
                    Index index = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), Index.class);
                    index.chunks.forEach(part -> used.add(part.hash()));
                    used.add(index.players);
                }
            } catch (RuntimeException e) {
                KuleSavasi.LOGGER.warn("Bir görüntü listesi okunamadığı için eski parçalar silinmedi", e);
                return;
            }
        }
        try (Stream<Path> files = Files.walk(root.resolve("parcalar"))) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                String name = file.getFileName().toString();
                if (name.endsWith(".nbt.gz") && !used.contains(name.substring(0, name.length() - 7))) {
                    Files.deleteIfExists(file);
                }
            }
        }
    }
}
