package com.cayadev.kulesavasi.game;

import com.cayadev.kulesavasi.KuleConfig;
import com.cayadev.kulesavasi.core.ArenaLayout;
import com.cayadev.kulesavasi.core.Box;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.rules.Context;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Arenanın bloklarını parça parça koyar, sunucuyu dondurmaz. Her iş baştan başlatılabilir; sunucu
 * yarıda kapanırsa açılışta yeniden kurulur ve zaten doğru olan bloklara dokunulmaz.
 */
public final class ArenaBuilder {
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final BlockState OUTER = Blocks.BEDROCK.defaultBlockState();
    static final BlockState MIDDLE = Blocks.REINFORCED_DEEPSLATE.defaultBlockState();
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    /** Bir sütun parçası: from ile to arası (ikisi dahil) aynı blok. */
    private record Column(int x, int z, int from, int to, BlockState state) {
    }

    private final ServerLevel level;
    private final ArrayDeque<Column> columns = new ArrayDeque<>();
    private final int total;
    private final Runnable whenDone;
    private final ChunkQueue chunks;

    private ArenaBuilder(ServerLevel level, List<Column> work, Runnable whenDone) {
        this.level = level;
        this.columns.addAll(work);
        this.total = Math.max(1, work.size());
        this.whenDone = whenDone;
        this.chunks = new ChunkQueue(level);
        for (Column column : work) {
            chunks.ask(column.x() >> 4, column.z() >> 4);
        }
    }

    /** Dış duvar, orta duvar, alan çizgileri ve bekleme platformu. Zemin arena dünyasında hazır gelir. */
    public static ArenaBuilder arena(ServerLevel level, Match match, List<TeamColor> colors, Runnable whenDone) {
        ArenaLayout layout = new ArenaLayout(match.arena(), match.originX(), match.originZ(), colors);
        Box in = layout.inner();
        List<Column> work = new ArrayList<>();
        for (int x = in.minX() - 1; x <= in.maxX() + 1; x++) {
            work.add(new Column(x, in.minZ() - 1, in.minY(), in.maxY(), OUTER));
        }
        for (int z = in.minZ(); z <= in.maxZ(); z++) {
            work.add(new Column(in.minX() - 1, z, in.minY(), in.maxY(), OUTER));
            work.add(new Column(in.maxX() + 1, z, in.minY(), in.maxY(), OUTER));
        }
        for (int x = in.minX() - 1; x <= in.maxX() + 1; x++) {
            work.add(new Column(x, in.maxZ() + 1, in.minY(), in.maxY(), OUTER));
        }
        work.addAll(wallColumns(layout, MIDDLE));
        for (int slot = 0; slot < layout.slots(); slot++) {
            TeamColor color = layout.owner(slot);
            if (color != null) {
                line(work, layout.area(slot), layout.groundY(), concrete(color));
            }
        }
        platform(work, layout);
        return new ArenaBuilder(level, work, whenDone);
    }

    /** Kullanılan takımlar başka renkteyse çizgiler yeniden boyanır. */
    public static ArenaBuilder lines(ServerLevel level, ArenaLayout layout, Runnable whenDone) {
        List<Column> work = new ArrayList<>();
        for (int slot = 0; slot < layout.slots(); slot++) {
            TeamColor color = layout.owner(slot);
            line(work, layout.area(slot), layout.groundY(), color == null ? Blocks.GRASS_BLOCK.defaultBlockState() : concrete(color));
        }
        return new ArenaBuilder(level, work, whenDone);
    }

    public static ArenaBuilder raiseWall(ServerLevel level, ArenaLayout layout, Runnable whenDone) {
        return new ArenaBuilder(level, wallColumns(layout, MIDDLE), whenDone);
    }

    private static List<Column> wallColumns(ArenaLayout layout, BlockState state) {
        List<Column> work = new ArrayList<>();
        for (int[] column : middleColumns(layout)) {
            work.add(new Column(column[0], column[1], layout.groundY() + 1, layout.middleWallTopY(), state));
        }
        return work;
    }

    static List<int[]> middleColumns(ArenaLayout layout) {
        List<int[]> result = new ArrayList<>();
        Box in = layout.inner();
        for (int x = in.minX(); x <= in.maxX(); x++) {
            for (int z = in.minZ(); z <= in.maxZ(); z++) {
                if (layout.isMiddleWallColumn(x, z)) {
                    result.add(new int[] {x, z});
                }
            }
        }
        return result;
    }

    private static void line(List<Column> work, Box area, int y, BlockState state) {
        for (int x = area.minX(); x <= area.maxX(); x++) {
            work.add(new Column(x, area.minZ(), y, y, state));
            work.add(new Column(x, area.maxZ(), y, y, state));
        }
        for (int z = area.minZ() + 1; z < area.maxZ(); z++) {
            work.add(new Column(area.minX(), z, y, y, state));
            work.add(new Column(area.maxX(), z, y, y, state));
        }
    }

    /** Orta duvarın üstünde, çevresi görünmez engelle kapalı bekleme yeri. */
    private static void platform(List<Column> work, ArenaLayout layout) {
        int cx = layout.centerX();
        int cz = layout.inner().centerZ();
        int y = platformY(layout);
        for (int x = cx - 7; x <= cx + 6; x++) {
            for (int z = cz - 7; z <= cz + 6; z++) {
                boolean edge = x == cx - 7 || x == cx + 6 || z == cz - 7 || z == cz + 6;
                work.add(new Column(x, z, y, y, edge ? Blocks.SEA_LANTERN.defaultBlockState() : Blocks.SMOOTH_STONE.defaultBlockState()));
                if (edge) {
                    work.add(new Column(x, z, y + 1, y + 4, Blocks.BARRIER.defaultBlockState()));
                }
                work.add(new Column(x, z, y + 5, y + 5, Blocks.BARRIER.defaultBlockState()));
            }
        }
    }

    public static int platformY(ArenaLayout layout) {
        return Math.max(layout.middleWallTopY(), layout.buildTopY()) + 8;
    }

    static BlockState concrete(TeamColor color) {
        return (switch (color) {
            case RED -> Blocks.CONCRETE.red();
            case BLUE -> Blocks.CONCRETE.blue();
            case GREEN -> Blocks.CONCRETE.lime();
            case YELLOW -> Blocks.CONCRETE.yellow();
            case PURPLE -> Blocks.CONCRETE.purple();
            case AQUA -> Blocks.CONCRETE.cyan();
            case GOLD -> Blocks.CONCRETE.orange();
            case GRAY -> Blocks.CONCRETE.gray();
        }).defaultBlockState();
    }

    public int percent() {
        return 100 - columns.size() * 100 / total;
    }

    /** İş bittiyse true döner. */
    public boolean tick() {
        long end = System.nanoTime() + KuleConfig.BUILD_MILLIS.get() * 1_000_000L;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        chunks.tick();
        Context.asSystem(() -> {
            int skipped = 0;
            while (skipped < columns.size() && System.nanoTime() < end) {
                Column column = columns.poll();
                if (!chunks.ready(column.x() >> 4, column.z() >> 4)) {
                    columns.add(column);
                    skipped++;
                    continue;
                }
                for (int y = column.from(); y <= column.to(); y++) {
                    pos.set(column.x(), y, column.z());
                    if (level.getBlockState(pos) != column.state()) {
                        level.setBlock(pos, column.state(), FLAGS);
                    }
                }
            }
        });
        if (columns.isEmpty()) {
            whenDone.run();
            return true;
        }
        return false;
    }

    /** Orta duvarı üstten aşağı, katman katman indirir. */
    public static final class WallDrop {
        private final ServerLevel level;
        private final List<int[]> columns;
        private final int bottom;
        private final int perTick;
        private int y;

        WallDrop(ServerLevel level, ArenaLayout layout, int ticks) {
            this.level = level;
            this.columns = middleColumns(layout);
            this.bottom = layout.groundY() + 1;
            this.y = layout.middleWallTopY();
            this.perTick = Math.max(1, (y - bottom + 1 + ticks - 1) / Math.max(1, ticks));
        }

        boolean tick() {
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            Context.asSystem(() -> {
                for (int i = 0; i < perTick && y >= bottom; i++, y--) {
                    for (int[] column : columns) {
                        pos.set(column[0], y, column[1]);
                        if (level.getBlockState(pos) == MIDDLE) {
                            level.setBlock(pos, AIR, FLAGS);
                        }
                    }
                }
            });
            return y < bottom;
        }
    }
}
