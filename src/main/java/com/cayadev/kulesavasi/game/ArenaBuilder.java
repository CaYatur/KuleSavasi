package com.cayadev.kulesavasi.game;

import com.cayadev.kulesavasi.KuleConfig;
import com.cayadev.kulesavasi.core.ArenaLayout;
import com.cayadev.kulesavasi.core.Box;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.rules.Context;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Arenanın bloklarını parça parça koyar, sunucuyu dondurmaz. Her iş baştan başlatılabilir; sunucu
 * yarıda kapanırsa açılışta yeniden kurulur ve zaten doğru olan bloklara dokunulmaz.
 */
public final class ArenaBuilder {
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final BlockState OUTER = Blocks.BEDROCK.defaultBlockState();
    static final BlockState MIDDLE = Blocks.REINFORCED_DEEPSLATE.defaultBlockState();
    private static final BlockState POLISHED = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
    private static final BlockState CHISELED = Blocks.CHISELED_DEEPSLATE.defaultBlockState();
    private static final BlockState BRICKS = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
    private static final BlockState TILES = Blocks.DEEPSLATE_TILES.defaultBlockState();
    private static final BlockState STONE_BRICK = Blocks.STONE_BRICKS.defaultBlockState();
    private static final BlockState SMOOTH_QUARTZ = Blocks.SMOOTH_QUARTZ.defaultBlockState();
    private static final BlockState TINTED = Blocks.TINTED_GLASS.defaultBlockState();
    private static final BlockState BLACK_GLASS = Blocks.STAINED_GLASS.black().defaultBlockState();
    private static final BlockState GLASS = Blocks.GLASS.defaultBlockState();
    private static final BlockState LIGHT = Blocks.SEA_LANTERN.defaultBlockState();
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

    /** Dış duvar, yan kanatlar, zemin orta çizgisi, mimari orta duvar, alan çizgileri ve bekleme platformu. */
    public static ArenaBuilder arena(ServerLevel level, Match match, List<TeamColor> colors, Runnable whenDone) {
        ArenaLayout layout = new ArenaLayout(match.arena(), match.originX(), match.originZ(), colors);
        Box total = layout.totalBounds();
        List<Column> work = new ArrayList<>();
        // Dış duvar: ana arena + iki yan kanadın çevresini kesintisiz sarar, koridor ağızları açık kalır.
        for (int x = total.minX() - 1; x <= total.maxX() + 1; x++) {
            for (int z = total.minZ() - 1; z <= total.maxZ() + 1; z++) {
                if (layout.isOuterWallColumn(x, z)) {
                    work.add(new Column(x, z, total.minY(), total.maxY(), OUTER));
                }
            }
        }
        // Tarafsız şeridin tam ortasındaki tek sıra kırılmaz zemin katman kayası çizgisi (yalnız groundY).
        for (int[] col : middleColumns(layout)) {
            work.add(new Column(col[0], col[1], layout.groundY(), layout.groundY(), OUTER));
        }
        // Mimari camlı-çerçeveli orta duvar.
        work.addAll(architecturalWall(layout));
        // Takım alan çizgileri.
        for (int slot = 0; slot < layout.slots(); slot++) {
            TeamColor color = layout.owner(slot);
            if (color != null) {
                line(work, layout.area(slot), layout.groundY(), concrete(color));
            }
        }
        work.addAll(wings(layout));
        // Yenilenmiş üst orta bekleme/gözlem platformu.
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

    /** Yeni raunt: orta duvar geri gelir, karakol ve gözetleme kulesi boyasız ve sağlam hâline döner. */
    public static ArenaBuilder raiseWall(ServerLevel level, ArenaLayout layout, Runnable whenDone) {
        List<Column> work = architecturalWall(layout);
        work.addAll(wings(layout));
        return new ArenaBuilder(level, work, whenDone);
    }

    /**
     * Kuzeydeki karakol ve güneydeki gözetleme kulesi. Her blok yalnız son hâliyle bir kez yazılır; parçası geç
     * yüklenen bir sütunun sırası kaysa da üst üste binen tanımlar (önce hava, sonra duvar) birbirini silmez.
     */
    private static List<Column> wings(ArenaLayout layout) {
        List<Column> drawn = new ArrayList<>();
        buildObjectiveBunker(drawn, layout);
        buildWatchtower(drawn, layout);
        Map<Long, BlockState> last = new LinkedHashMap<>();
        for (Column column : drawn) {
            for (int y = column.from(); y <= column.to(); y++) {
                last.put(BlockPos.asLong(column.x(), y, column.z()), column.state());
            }
        }
        List<Column> work = new ArrayList<>();
        last.forEach((at, state) -> work.add(new Column(BlockPos.getX(at), BlockPos.getZ(at), BlockPos.getY(at), BlockPos.getY(at), state)));
        return work;
    }

    /**
     * Güçlendirilmiş derin arduvaz sütunlar, cilalı/oymalı çerçeveler, deniz feneri vurgu şeritleri ve
     * gizliliği koruyan koyu/renkli cam panellerden oluşan mimari orta engel.
     */
    private static List<Column> architecturalWall(ArenaLayout layout) {
        List<Column> work = new ArrayList<>();
        int base = layout.groundY() + 1;
        int top = layout.middleWallTopY();
        Box in = layout.inner();
        int spanX = in.sizeX();
        int spanZ = in.sizeZ();
        for (int[] col : middleColumns(layout)) {
            int x = col[0];
            int z = col[1];
            // Duvarın yatay mı dikey mi olduğunu kontrol edip her iki uçtan %100 ayna simetrik aralık hesapla.
            boolean vertical = layout.isMiddleWallColumn(x, Math.min(in.maxZ(), z + 1))
                    && layout.isMiddleWallColumn(x, Math.max(in.minZ(), z - 1));
            boolean horizontal = layout.isMiddleWallColumn(Math.min(in.maxX(), x + 1), z)
                    && layout.isMiddleWallColumn(Math.max(in.minX(), x - 1), z);
            int offZ = z - in.minZ();
            int offX = x - in.minX();
            boolean pillar;
            boolean lantern;
            int glassParity;
            if (vertical && horizontal) {
                pillar = true;
                lantern = false;
                glassParity = 0;
            } else if (vertical) {
                pillar = ArenaLayout.isSymmetricPillar(offZ, spanZ);
                lantern = ArenaLayout.isSymmetricLantern(offZ, spanZ);
                glassParity = Math.min(offZ, spanZ - 1 - offZ);
            } else {
                pillar = ArenaLayout.isSymmetricPillar(offX, spanX);
                lantern = ArenaLayout.isSymmetricLantern(offX, spanX);
                glassParity = Math.min(offX, spanX - 1 - offX);
            }
            // Alt kaide ve üst taç her sütunda sağlam çerçeve oluşturur.
            work.add(new Column(x, z, base, Math.min(base + 2, top), MIDDLE));
            if (top - 2 > base + 2) {
                work.add(new Column(x, z, top - 2, top, POLISHED));
            }
            if (pillar) {
                for (int y = base + 3; y <= top - 3; y++) {
                    int rel = y - base;
                    BlockState state = rel % 12 == 0 ? LIGHT : rel % 6 == 0 ? CHISELED : MIDDLE;
                    work.add(new Column(x, z, y, y, state));
                }
            } else {
                for (int y = base + 3; y <= top - 3; y++) {
                    int rel = y - base;
                    BlockState state;
                    if (rel % 12 == 0) {
                        state = POLISHED;
                    } else if (rel % 12 == 6 && lantern) {
                        state = LIGHT;
                    } else {
                        state = (glassParity + rel) % 2 == 0 ? TINTED : BLACK_GLASS;
                    }
                    work.add(new Column(x, z, y, y, state));
                }
            }
        }
        return work;
    }

    /** Kuzey yan kanadı: katman kayası orta çizgisine tam ortalanmış, içine girilebilir taktik hedef karakolu. */
    private static void buildObjectiveBunker(List<Column> work, ArenaLayout layout) {
        Box wing = layout.objectiveWing();
        int g = layout.groundY();
        boolean evenX = wing.sizeX() % 2 == 0;
        int cxL = wing.centerX();
        int cxR = evenX ? cxL + 1 : cxL;
        int cz = wing.centerZ();
        for (int x = wing.minX(); x <= wing.maxX(); x++) {
            for (int z = wing.minZ(); z <= wing.maxZ(); z++) {
                boolean rim = x == wing.minX() || x == wing.maxX() || z == wing.minZ();
                work.add(new Column(x, z, g, g, rim ? POLISHED : STONE_BRICK));
                work.add(new Column(x, z, g + 1, g + 10, AIR));
            }
        }
        // Orta çizgiye tam ortalanmış taktik karakol (çift genişlikte 10x9, tek genişlikte 9x9).
        int x0 = cxL - 4;
        int x1 = cxR + 4;
        int z0 = cz - 4;
        int z1 = cz + 4;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean wall = x == x0 || x == x1 || z == z0 || z == z1;
                boolean door = z == z1 && x >= cxL - 1 && x <= cxR + 1;
                boolean sideWindow = (x == x0 || x == x1) && Math.abs(z - cz) <= 1;
                boolean backWindow = z == z0 && x >= cxL - 1 && x <= cxR + 1;
                boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
                boolean inPad = x >= cxL - 2 && x <= cxR + 2 && Math.abs(z - cz) <= 2;
                if (inPad) {
                    boolean ring = x == cxL - 2 || x == cxR + 2 || Math.abs(z - cz) == 2;
                    work.add(new Column(x, z, g, g, ring ? LIGHT : CHISELED));
                }
                if (wall && !door) {
                    work.add(new Column(x, z, g + 1, g + 5, corner ? POLISHED : BRICKS));
                    if (sideWindow || backWindow) {
                        work.add(new Column(x, z, g + 2, g + 3, TINTED));
                    }
                } else if (door) {
                    work.add(new Column(x, z, g + 4, g + 5, POLISHED));
                }
                // Tavan ve simetrik mazgallı parapet.
                work.add(new Column(x, z, g + 6, g + 6, corner ? LIGHT : TILES));
                if (wall) {
                    int symX = Math.min(x - x0, x1 - x);
                    int symZ = Math.min(z - z0, z1 - z);
                    boolean merlon = corner || ((symX + symZ) % 2 == 0);
                    work.add(new Column(x, z, g + 7, g + 7, merlon ? POLISHED : AIR));
                }
            }
        }
        // İçeride simetrik köşe siperleri ve merkez tavan ışıkları.
        work.add(new Column(cxL - 2, cz + 2, g + 1, g + 2, POLISHED));
        work.add(new Column(cxR + 2, cz + 2, g + 1, g + 2, POLISHED));
        work.add(new Column(cxL, cz, g + 5, g + 5, LIGHT));
        if (cxR != cxL) {
            work.add(new Column(cxR, cz, g + 5, g + 5, LIGHT));
        }
    }

    /** Güney yan kanadı: katman kayası orta çizgisine tam ortalanmış, merdivenle çıkılan gözetleme kulesi. */
    private static void buildWatchtower(List<Column> work, ArenaLayout layout) {
        Box wing = layout.watchWing();
        int g = layout.groundY();
        boolean evenX = wing.sizeX() % 2 == 0;
        int cxL = wing.centerX();
        int cxR = evenX ? cxL + 1 : cxL;
        int cz = wing.centerZ();
        for (int x = wing.minX(); x <= wing.maxX(); x++) {
            for (int z = wing.minZ(); z <= wing.maxZ(); z++) {
                boolean rim = x == wing.minX() || x == wing.maxX() || z == wing.maxZ();
                work.add(new Column(x, z, g, g, rim ? POLISHED : STONE_BRICK));
                work.add(new Column(x, z, g + 1, g + 15, AIR));
            }
        }
        // Orta çizgiye tam ortalanmış gözetleme kulesi (çift genişlikte 8x7, tek genişlikte 7x7).
        int x0 = cxL - 3;
        int x1 = cxR + 3;
        int z0 = cz - 3;
        int z1 = cz + 3;
        int deckY = g + 7;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean wall = x == x0 || x == x1 || z == z0 || z == z1;
                boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
                boolean door = z == z0 && x >= cxL - 1 && x <= cxR + 1;
                boolean ladderHole = (x == cxL || x == cxR) && z == z1 - 1;
                if (wall) {
                    if (door) {
                        work.add(new Column(x, z, g + 4, deckY, POLISHED));
                    } else {
                        work.add(new Column(x, z, g + 1, deckY, corner ? POLISHED : BRICKS));
                        if (!corner && ((x >= cxL && x <= cxR) || z == cz)) {
                            work.add(new Column(x, z, g + 3, g + 4, TINTED));
                        }
                    }
                }
                if (!ladderHole) {
                    work.add(new Column(x, z, deckY, deckY, corner ? LIGHT : TILES));
                }
                if (wall) {
                    work.add(new Column(x, z, deckY + 1, deckY + 1, POLISHED));
                    int symX = Math.min(x - x0, x1 - x);
                    int symZ = Math.min(z - z0, z1 - z);
                    if (corner) {
                        work.add(new Column(x, z, deckY + 2, deckY + 4, POLISHED));
                        work.add(new Column(x, z, deckY + 5, deckY + 5, LIGHT));
                    } else if ((symX + symZ) % 2 == 0) {
                        work.add(new Column(x, z, deckY + 2, deckY + 2, BRICKS));
                    }
                }
                work.add(new Column(x, z, deckY + 5, deckY + 5, corner ? LIGHT : TILES));
            }
        }
        // Güney iç duvarda simetrik yukarı çıkan merdivenler (g+1 .. deckY).
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH);
        work.add(new Column(cxL, z1 - 1, g + 1, deckY, ladder));
        work.add(new Column(cxL, cz, g, g, LIGHT));
        work.add(new Column(cxL, cz, deckY + 4, deckY + 4, LIGHT));
        if (cxR != cxL) {
            work.add(new Column(cxR, z1 - 1, g + 1, deckY, ladder));
            work.add(new Column(cxR, cz, g, g, LIGHT));
            work.add(new Column(cxR, cz, deckY + 4, deckY + 4, LIGHT));
        }
    }

    /** Ele geçirilen Hedef Karakolu'nun çatı kenarı ve iç zemin çerçevesini kazanan takımın rengine boyar. */
    public static void paintObjectiveBunker(ServerLevel level, ArenaLayout layout, TeamColor color) {
        Box wing = layout.objectiveWing();
        int g = layout.groundY();
        boolean evenX = wing.sizeX() % 2 == 0;
        int cxL = wing.centerX();
        int cxR = evenX ? cxL + 1 : cxL;
        int cz = wing.centerZ();
        int x0 = cxL - 4;
        int x1 = cxR + 4;
        int z0 = cz - 4;
        int z1 = cz + 4;
        BlockState paint = concrete(color);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        Context.asSystem(() -> {
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    boolean wall = x == x0 || x == x1 || z == z0 || z == z1;
                    boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
                    if (wall && !corner) {
                        pos.set(x, g + 6, z);
                        level.setBlock(pos, paint, FLAGS);
                    }
                    boolean innerPad = x >= cxL - 1 && x <= cxR + 1 && Math.abs(z - cz) <= 1;
                    if (innerPad) {
                        pos.set(x, g, z);
                        level.setBlock(pos, paint, FLAGS);
                    }
                }
            }
        });
    }

    /** Ele geçirilen Gözetleme Kulesi'nin güverte korkuluğu ve çatı şeridini kazanan takımın rengine boyar. */
    public static void paintWatchtower(ServerLevel level, ArenaLayout layout, TeamColor color) {
        Box wing = layout.watchWing();
        int g = layout.groundY();
        boolean evenX = wing.sizeX() % 2 == 0;
        int cxL = wing.centerX();
        int cxR = evenX ? cxL + 1 : cxL;
        int cz = wing.centerZ();
        int x0 = cxL - 3;
        int x1 = cxR + 3;
        int z0 = cz - 3;
        int z1 = cz + 3;
        int deckY = g + 7;
        BlockState paint = concrete(color);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        Context.asSystem(() -> {
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    boolean wall = x == x0 || x == x1 || z == z0 || z == z1;
                    boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
                    if (wall && !corner) {
                        pos.set(x, deckY + 1, z);
                        level.setBlock(pos, paint, FLAGS);
                        pos.set(x, deckY + 5, z);
                        level.setBlock(pos, paint, FLAGS);
                    }
                }
            }
        });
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

    /**
     * Orta duvarın üstünde, çerçeveli zemini, cam gözlem penceresi, köşe sütunları ve görünmez bariyer
     * korumasıyla yenilenmiş 16x16 bekleme ve gözlem platformu.
     */
    private static void platform(List<Column> work, ArenaLayout layout) {
        int cx = layout.centerX();
        int cz = layout.inner().centerZ();
        int y = platformY(layout);
        int x0 = cx - 8;
        int x1 = cx + 7;
        int z0 = cz - 8;
        int z1 = cz + 7;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                boolean innerRim = x == x0 + 1 || x == x1 - 1 || z == z0 + 1 || z == z1 - 1;
                boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
                boolean window = Math.abs(x - cx) <= 2 && Math.abs(z - cz) <= 2;
                BlockState floor;
                if (corner) {
                    floor = LIGHT;
                } else if (edge) {
                    floor = (x + z) % 4 == 0 ? LIGHT : POLISHED;
                } else if (window) {
                    floor = GLASS;
                } else if (innerRim) {
                    floor = SMOOTH_QUARTZ;
                } else {
                    floor = (x + z) % 2 == 0 ? STONE_BRICK : TILES;
                }
                work.add(new Column(x, z, y, y, floor));
                if (corner) {
                    work.add(new Column(x, z, y + 1, y + 4, POLISHED));
                    work.add(new Column(x, z, y + 5, y + 5, LIGHT));
                } else if (edge) {
                    work.add(new Column(x, z, y + 1, y + 1, TINTED));
                    work.add(new Column(x, z, y + 2, y + 4, Blocks.BARRIER.defaultBlockState()));
                    work.add(new Column(x, z, y + 5, y + 5, (x + z) % 3 == 0 ? POLISHED : Blocks.BARRIER.defaultBlockState()));
                } else {
                    work.add(new Column(x, z, y + 1, y + 4, AIR));
                    work.add(new Column(x, z, y + 5, y + 5, Blocks.BARRIER.defaultBlockState()));
                }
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
                    if (!level.getBlockState(pos).equals(column.state())) {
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

    /** Orta duvarı yukarıdan aşağıya satır satır indirir; zemin katman kayası çizgisine dokunmaz. */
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
                    for (int[] col : columns) {
                        pos.set(col[0], y, col[1]);
                        if (!level.getBlockState(pos).isAir()) {
                            level.setBlock(pos, AIR, FLAGS);
                        }
                    }
                }
            });
            return y < bottom;
        }
    }
}
