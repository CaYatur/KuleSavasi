package com.cayadev.kulesavasi.core;

import java.util.List;

/**
 * Arenanın geometrisi. Bütün bölge soruları buradan yanıtlanır.
 *
 * <p>Orta duvar iki blok kalındır ve eksenin -1 ile 0 sütunlarındadır. Şerit 15 blok olunca takım
 * alanları 16'nın katında başlar. Rakip alanları gizleyen sonraki adım buna dayanır.
 */
public final class ArenaLayout {
    private static final int WALL_MIN = -1;
    private static final int WALL_MAX = 0;

    private final ArenaSettings settings;
    private final int originX;
    private final int originZ;
    private final Box[] areas;
    private final Box inner;
    private final int[] wallsX;
    private final int[] wallsZ;
    private final Zone[] areaZones;
    private final Zone[] bufferZones;

    /**
     * @param colors her bölmenin sahibi; kullanılmayan bölme için null
     */
    public ArenaLayout(ArenaSettings settings, int originX, int originZ, List<TeamColor> colors) {
        String problem = settings.problem();
        if (!problem.isEmpty()) {
            throw new IllegalArgumentException("Geçersiz arena ayarı: " + problem);
        }
        this.settings = settings;
        this.originX = originX;
        this.originZ = originZ;
        this.areas = computeAreas(settings, originX, originZ);
        this.inner = computeInner(settings, originX, originZ);
        this.wallsX = walls(starts(settings, columns(settings), settings.length()), settings.length(), settings.strip());
        this.wallsZ = walls(starts(settings, rows(settings), settings.width()), settings.width(), settings.strip());
        this.areaZones = new Zone[areas.length];
        this.bufferZones = new Zone[areas.length];
        for (int i = 0; i < areas.length; i++) {
            TeamColor color = i < colors.size() ? colors.get(i) : null;
            areaZones[i] = color == null ? null : Zone.area(color);
            bufferZones[i] = color == null ? null : Zone.buffer(color);
        }
    }

    /** Takım sayısına göre bölme sayısı: 2 takımda iki, 3-4'te dört, 5-6'da altı, 7-8'de sekiz. */
    public static int slotCount(int teams) {
        return teams <= 2 ? 2 : teams <= 4 ? 4 : teams <= 6 ? 6 : 8;
    }

    /** x ekseninde kaç bölme yan yana. */
    private static int columns(ArenaSettings s) {
        return slotCount(s.teams()) == 8 ? 3 : 2;
    }

    /** z ekseninde kaç bölme art arda. */
    private static int rows(ArenaSettings s) {
        int slots = slotCount(s.teams());
        return slots == 2 ? 1 : slots == 4 ? 2 : 3;
    }

    /**
     * Bir eksende bölmelerin başladığı yerler. İki bölmede ortadaki duvar -1 ile 0 arasındadır, üç bölmede ortadaki
     * bölme 16'nın katında başlar. Böylece hazır ölçülerde her takım alanı parça sınırına oturur.
     */
    private static int[] starts(ArenaSettings s, int count, int size) {
        int step = size + 2 * s.strip() + 2;
        return switch (count) {
            case 1 -> new int[] {0};
            case 2 -> new int[] {WALL_MIN - s.strip() - size, WALL_MAX + s.strip() + 1};
            default -> new int[] {-step, 0, step};
        };
    }

    /** Yan yana iki bölmenin arasındaki iki blokluk duvarların ilk sıraları. */
    private static int[] walls(int[] starts, int size, int strip) {
        int[] result = new int[starts.length - 1];
        for (int i = 0; i < result.length; i++) {
            result[i] = starts[i] + size + strip;
        }
        return result;
    }

    private static Box computeInner(ArenaSettings s, int ox, int oz) {
        int[] xs = starts(s, columns(s), s.length());
        int[] zs = starts(s, rows(s), s.width());
        return new Box(xs[0], s.groundY() - s.underground(), zs[0],
                xs[xs.length - 1] + s.length() - 1, s.groundY() + s.outerWall(), zs[zs.length - 1] + s.width() - 1).move(ox, oz);
    }

    private static Box[] computeAreas(ArenaSettings s, int ox, int oz) {
        int[] xs = starts(s, columns(s), s.length());
        int[] zs = starts(s, rows(s), s.width());
        // Önce komşu olmayan bölmeler dolar; eksik takımda karşılıklı oturulur.
        int[][] cells = switch (slotCount(s.teams())) {
            case 2 -> new int[][] {{1, 0}, {0, 0}};
            case 4 -> new int[][] {{1, 1}, {0, 0}, {0, 1}, {1, 0}};
            case 6 -> new int[][] {{0, 0}, {1, 2}, {1, 0}, {0, 2}, {0, 1}, {1, 1}};
            default -> new int[][] {{0, 0}, {2, 2}, {2, 0}, {0, 2}, {1, 0}, {1, 2}, {0, 1}, {2, 1}};
        };
        Box[] result = new Box[cells.length];
        for (int i = 0; i < cells.length; i++) {
            int x = xs[cells[i][0]];
            int z = zs[cells[i][1]];
            result[i] = new Box(x, s.groundY() - s.underground(), z, x + s.length() - 1, s.groundY() + s.outerWall(), z + s.width() - 1).move(ox, oz);
        }
        return result;
    }

    public ArenaSettings settings() {
        return settings;
    }

    public int originX() {
        return originX;
    }

    public int originZ() {
        return originZ;
    }

    /** Arenanın ortası; duvarla ikiye bölünen arenada duvarın üstüdür. */
    public int centerX() {
        return wallsX.length == 1 ? originX : inner.centerX();
    }

    public int slots() {
        return areas.length;
    }

    /** Yalnız kazılabilir ve yapılabilir hacim; duvar, taban ve tavan dahil değildir. */
    public Box area(int slot) {
        return areas[slot];
    }

    public TeamColor owner(int slot) {
        return areaZones[slot] == null ? null : areaZones[slot].owner();
    }

    public int slotOf(TeamColor color) {
        for (int i = 0; i < areaZones.length; i++) {
            if (areaZones[i] != null && areaZones[i].owner() == color) {
                return i;
            }
        }
        return -1;
    }

    /** Dış duvarın içinde kalan hacim. */
    public Box inner() {
        return inner;
    }

    public int bottomY() {
        return inner.minY();
    }

    /** Blok konabilen en üst yükseklik. */
    public int buildTopY() {
        return inner.maxY();
    }

    public int groundY() {
        return settings.groundY();
    }

    /** Orta duvarın en üst bloğu. */
    public int middleWallTopY() {
        return settings.groundY() + settings.middleWall();
    }

    /** Yapımda oyuncunun çıkabildiği en üst yükseklik. */
    public int flightTopY() {
        return settings.groundY() + settings.flightCeiling();
    }

    /** Orta duvarın sütunu mu (yükseklikten bağımsız). */
    public boolean isMiddleWallColumn(int x, int z) {
        if (!inner.containsColumn(x, z)) {
            return false;
        }
        int lx = x - originX;
        int lz = z - originZ;
        return along(wallsX, lx) || along(wallsZ, lz);
    }

    private static boolean along(int[] walls, int at) {
        for (int wall : walls) {
            if (at == wall || at == wall + 1) {
                return true;
            }
        }
        return false;
    }

    /** Dış duvarın sütunu mu: iç hacmin hemen çevresindeki tek sıra. */
    public boolean isOuterWallColumn(int x, int z) {
        return !inner.containsColumn(x, z)
                && x >= inner.minX() - 1 && x <= inner.maxX() + 1
                && z >= inner.minZ() - 1 && z <= inner.maxZ() + 1;
    }

    public Zone zoneAt(int x, int y, int z, boolean wallStanding) {
        if (!inner.containsColumn(x, z)) {
            return isOuterWallColumn(x, z) && y < inner.maxY() + 1 ? Zone.OUTER_WALL : Zone.OUTSIDE;
        }
        if (y < inner.minY()) {
            return Zone.FLOOR;
        }
        if (wallStanding && y > settings.groundY() && y <= middleWallTopY() && isMiddleWallColumn(x, z)) {
            return Zone.MIDDLE_WALL;
        }
        if (y > inner.maxY()) {
            return Zone.ABOVE;
        }
        for (int i = 0; i < areas.length; i++) {
            if (areaZones[i] == null) {
                continue;
            }
            Box area = areas[i];
            if (area.containsColumn(x, z)) {
                return areaZones[i];
            }
            int b = settings.buffer();
            if (x >= area.minX() - b && x <= area.maxX() + b && z >= area.minZ() - b && z <= area.maxZ() + b) {
                return bufferZones[i];
            }
        }
        return y > settings.groundY() ? Zone.STRIP : Zone.STRIP_UNDERGROUND;
    }
}
