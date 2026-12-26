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
        this.areaZones = new Zone[areas.length];
        this.bufferZones = new Zone[areas.length];
        for (int i = 0; i < areas.length; i++) {
            TeamColor color = i < colors.size() ? colors.get(i) : null;
            areaZones[i] = color == null ? null : Zone.area(color);
            bufferZones[i] = color == null ? null : Zone.buffer(color);
        }
    }

    /** Takım sayısına göre bölme sayısı: 2 takımda iki, 3 ve 4 takımda dört. */
    public static int slotCount(int teams) {
        return teams <= 2 ? 2 : 4;
    }

    private static Box computeInner(ArenaSettings s, int ox, int oz) {
        int reachX = s.strip() + s.length();
        int minZ;
        int maxZ;
        if (slotCount(s.teams()) == 2) {
            minZ = -(s.width() / 2);
            maxZ = minZ + s.width() - 1;
        } else {
            int reachZ = s.strip() + s.width();
            minZ = WALL_MIN - reachZ;
            maxZ = WALL_MAX + reachZ;
        }
        return new Box(WALL_MIN - reachX, s.groundY() - s.underground() + 1, minZ,
                WALL_MAX + reachX, s.groundY() + s.outerWall(), maxZ).move(ox, oz);
    }

    private static Box[] computeAreas(ArenaSettings s, int ox, int oz) {
        int bottom = s.groundY() - s.underground() + 1;
        int top = s.groundY() + s.outerWall();
        int posX1 = WALL_MAX + s.strip() + 1;
        int posX2 = WALL_MAX + s.strip() + s.length();
        int negX1 = WALL_MIN - s.strip() - s.length();
        int negX2 = WALL_MIN - s.strip() - 1;
        if (slotCount(s.teams()) == 2) {
            int z1 = -(s.width() / 2);
            int z2 = z1 + s.width() - 1;
            return new Box[] {
                    new Box(posX1, bottom, z1, posX2, top, z2).move(ox, oz),
                    new Box(negX1, bottom, z1, negX2, top, z2).move(ox, oz),
            };
        }
        int posZ1 = WALL_MAX + s.strip() + 1;
        int posZ2 = WALL_MAX + s.strip() + s.width();
        int negZ1 = WALL_MIN - s.strip() - s.width();
        int negZ2 = WALL_MIN - s.strip() - 1;
        return new Box[] {
                new Box(posX1, bottom, posZ1, posX2, top, posZ2).move(ox, oz),
                new Box(negX1, bottom, negZ1, negX2, top, negZ2).move(ox, oz),
                new Box(negX1, bottom, posZ1, negX2, top, posZ2).move(ox, oz),
                new Box(posX1, bottom, negZ1, posX2, top, negZ2).move(ox, oz),
        };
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
        boolean alongX = lx >= WALL_MIN && lx <= WALL_MAX;
        boolean alongZ = areas.length == 4 && lz >= WALL_MIN && lz <= WALL_MAX;
        return alongX || alongZ;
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
