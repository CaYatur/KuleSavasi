package com.cayadev.kulesavasi.client.show;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

/**
 * Patlamanın yıkıntısı. Yalnız bu oyuncunun bilgisayarındaki dünya kopyası değişir, sunucuya hiçbir şey gitmez. Değişen
 * her hücrenin eski hâli saklanır; geri alırken yalnız hâlâ buranın yazdığı duran hücreler eski hâline döner, böylece o
 * arada sunucudan gelen gerçek bir değişiklik ezilmez.
 */
final class Ruin {
    private static final int TILE = 8;
    /** Yıkımın zeminden yukarı ve aşağı sınırı; dış duvarlar da içindedir. */
    private static final int UP = 100;
    private static final int DOWN = 18;

    /** Bir bölümün değişen hücreleri; sırası {@link #cell}. */
    private static final class Cells {
        /** Eski hâl; değişmeyen hücrede null. */
        final BlockState[] old = new BlockState[4096];
        /** Yazılan hâlin {@link RuinShape} numarası. */
        final byte[] fresh = new byte[4096];
        /** Eski gök ışığının bir fazlası; dokunulmadıysa 0. */
        final byte[] light = new byte[4096];
    }

    private record Tile(int x, int z, double away) {
    }

    private final ClientLevel level;
    private final RuinShape shape;
    private final int cx;
    private final int cy;
    private final int cz;
    private final List<Tile> tiles = new ArrayList<>();
    private final Map<Long, Cells> changed = new HashMap<>();
    private int next;
    private int count;

    /** @param reachX patlamanın değdiği alanın yarısı; arenadan geniştir */
    Ruin(ClientLevel level, RuinShape shape, double x, double y, double z, int reachX, int reachZ) {
        this.level = level;
        this.shape = shape;
        cx = (int) Math.floor(x);
        cy = (int) Math.floor(y);
        cz = (int) Math.floor(z);
        for (int tx = Math.floorDiv(cx - reachX, TILE); tx <= Math.floorDiv(cx + reachX, TILE); tx++) {
            for (int tz = Math.floorDiv(cz - reachZ, TILE); tz <= Math.floorDiv(cz + reachZ, TILE); tz++) {
                double dx = tx * TILE + TILE / 2.0 - cx;
                double dz = tz * TILE + TILE / 2.0 - cz;
                double away = Math.sqrt(dx * dx + dz * dz);
                if (away < 156) {
                    tiles.add(new Tile(tx * TILE, tz * TILE, away));
                }
            }
        }
        tiles.sort(Comparator.comparingDouble(Tile::away));
    }

    /** Dalganın ulaştığı yerleri yıkar. */
    void spread(double wave) {
        Map<Long, Boolean> dirty = new HashMap<>();
        while (next < tiles.size() && tiles.get(next).away - TILE * .6 < wave) {
            shatter(tiles.get(next++), dirty);
        }
        repaint(dirty);
    }

    int changedCells() {
        return count;
    }

    private void shatter(Tile tile, Map<Long, Boolean> dirty) {
        if (!(level.getChunkSource().getChunkNow(tile.x >> 4, tile.z >> 4) instanceof LevelChunk chunk)) {
            return;
        }
        for (int x = tile.x; x < tile.x + TILE; x++) {
            for (int z = tile.z; z < tile.z + TILE; z++) {
                int dx = x - cx;
                int dz = z - cz;
                int top = shape.top(dx, dz);
                for (int y = cy + UP; y >= cy - DOWN; y--) {
                    int index = level.getSectionIndex(y);
                    if (index < 0 || index >= chunk.getSections().length) {
                        continue;
                    }
                    LevelChunkSection section = chunk.getSections()[index];
                    if (section.hasOnlyAir()) {
                        // Boş bölüm hiç çizilmez; bir sonrakine atlanır.
                        y = Math.max(cy - DOWN, y & ~15);
                        continue;
                    }
                    BlockState old = section.getBlockState(x & 15, y & 15, z & 15);
                    int what = shape.of(dx, y - cy, dz, top, !old.isAir());
                    if (what != RuinShape.KEEP) {
                        write(section, x, y, z, old, what, dirty);
                    }
                }
            }
        }
    }

    private static BlockState state(int what) {
        return (switch (what) {
            case RuinShape.CLEAR -> Blocks.AIR;
            case RuinShape.EMBER -> Blocks.MAGMA_BLOCK;
            case RuinShape.SOIL -> Blocks.COARSE_DIRT;
            case RuinShape.FLAME -> Blocks.FIRE;
            default -> Blocks.BLACKSTONE;
        }).defaultBlockState();
    }

    private void write(LevelChunkSection section, int x, int y, int z, BlockState old, int what, Map<Long, Boolean> dirty) {
        long key = SectionPos.asLong(x >> 4, y >> 4, z >> 4);
        Cells cells = changed.computeIfAbsent(key, k -> new Cells());
        int cell = cell(x, y, z);
        section.setBlockState(x & 15, y & 15, z & 15, state(what), false);
        cells.old[cell] = old;
        cells.fresh[cell] = (byte) what;
        count++;
        if (what == RuinShape.CLEAR) {
            // Açılan yer gün ışığını alır; yoksa krater kapkara görünürdü.
            DataLayer sky = sky(SectionPos.of(x >> 4, y >> 4, z >> 4));
            if (sky != null) {
                int before = sky.get(x & 15, y & 15, z & 15);
                if (before < 15) {
                    sky.set(x & 15, y & 15, z & 15, 15);
                    cells.light[cell] = (byte) (before + 1);
                }
            }
        }
        mark(dirty, x, y, z);
    }

    private static int cell(int x, int y, int z) {
        return (y & 15) << 8 | (z & 15) << 4 | x & 15;
    }

    private DataLayer sky(SectionPos at) {
        return level.getLightEngine().getLayerListener(LightLayer.SKY).getDataLayerData(at);
    }

    /** Bölümün kendisi ve hücre kenardaysa komşusu yeniden çizilir. */
    private static void mark(Map<Long, Boolean> dirty, int x, int y, int z) {
        dirty.put(SectionPos.asLong(x >> 4, y >> 4, z >> 4), true);
        if ((x & 15) == 0 || (x & 15) == 15) {
            dirty.put(SectionPos.asLong((x & 15) == 0 ? (x >> 4) - 1 : (x >> 4) + 1, y >> 4, z >> 4), true);
        }
        if ((y & 15) == 0 || (y & 15) == 15) {
            dirty.put(SectionPos.asLong(x >> 4, (y & 15) == 0 ? (y >> 4) - 1 : (y >> 4) + 1, z >> 4), true);
        }
        if ((z & 15) == 0 || (z & 15) == 15) {
            dirty.put(SectionPos.asLong(x >> 4, y >> 4, (z & 15) == 0 ? (z >> 4) - 1 : (z >> 4) + 1), true);
        }
    }

    private void repaint(Map<Long, Boolean> dirty) {
        for (long key : dirty.keySet()) {
            int x = SectionPos.x(key);
            int y = SectionPos.y(key);
            int z = SectionPos.z(key);
            level.setSectionRangeDirty(x, y, z, x, y, z);
        }
    }

    /** Dünyanın görüntüsünü patlamadan önceki hâline getirir. */
    void restore() {
        Map<Long, Boolean> dirty = new HashMap<>();
        changed.forEach((key, cells) -> {
            SectionPos at = SectionPos.of(key);
            if (!(level.getChunkSource().getChunkNow(at.x(), at.z()) instanceof LevelChunk chunk)) {
                return;
            }
            LevelChunkSection section = chunk.getSections()[level.getSectionIndexFromSectionY(at.y())];
            DataLayer sky = sky(at);
            for (int cell = 0; cell < 4096; cell++) {
                int x = cell & 15;
                int y = cell >> 8;
                int z = cell >> 4 & 15;
                if (cells.old[cell] != null && section.getBlockState(x, y, z) == state(cells.fresh[cell])) {
                    section.setBlockState(x, y, z, cells.old[cell], false);
                    mark(dirty, at.minBlockX() + x, at.minBlockY() + y, at.minBlockZ() + z);
                }
                if (cells.light[cell] > 0 && sky != null && sky.get(x, y, z) == 15) {
                    sky.set(x, y, z, cells.light[cell] - 1);
                }
            }
        });
        count = 0;
        changed.clear();
        next = tiles.size();
        repaint(dirty);
    }

    /** Dalga bu yeri geçti mi; havada kalan varlıklar gizlensin diye. */
    static boolean passed(double wave, double dx, double dz) {
        return dx * dx + dz * dz < wave * wave;
    }
}
