package com.cayadev.kulesavasi.core;

import java.util.List;

/**
 * Arenanın geometrisi. Bütün bölge soruları buradan yanıtlanır.
 *
 * <p>Orta duvar iki blok kalındır ve eksenin -1 ile 0 sütunlarındadır. Şerit 31 (veya 15) blok olunca takım
 * alanları 16'nın katında başlar. Rakip alanları gizleyen {@code Veil} buna dayanır.
 *
 * <p>Tarafsız şeridin kuzey ve güney dış duvarlarının ötesine iki yeni yan kanat açılır:
 * kuzey kanadında içine girilebilir hedef karakolu, güney kanadında tırmanılabilir gözetleme kulesi bulunur.
 */
public final class ArenaLayout {
    private static final int WALL_MIN = -1;
    private static final int WALL_MAX = 0;
    /** Yan kanat yarı genişliği (toplam 15 blok: centerX - 7 .. centerX + 7). */
    public static final int WING_HALF = 7;
    /** Yan kanat dışa uzanma derinliği (blok). */
    public static final int WING_DEPTH = 14;

    private final ArenaSettings settings;
    private final int originX;
    private final int originZ;
    private final Box[] areas;
    private final Box inner;
    private final Box objectiveWing;
    private final Box watchWing;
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
        int wingHalf = Math.min(WING_HALF, Math.max(4, settings.strip() - 1));
        int wingMinX;
        int wingMaxX;
        if (wallsX.length == 1) {
            // 2-blok genişliğindeki katman kayası orta çizgisi (originX - 1 .. originX) etrafında tam simetrik kanat!
            wingMinX = originX - 1 - wingHalf;
            wingMaxX = originX + wingHalf;
        } else if (inner.sizeX() % 2 == 0) {
            int cx = inner.centerX();
            wingMinX = cx - wingHalf;
            wingMaxX = cx + 1 + wingHalf;
        } else {
            int cx = inner.centerX();
            wingMinX = cx - wingHalf;
            wingMaxX = cx + wingHalf;
        }
        this.objectiveWing = new Box(wingMinX, inner.minY(), inner.minZ() - WING_DEPTH,
                wingMaxX, inner.maxY(), inner.minZ() - 1);
        this.watchWing = new Box(wingMinX, inner.minY(), inner.maxZ() + 1,
                wingMaxX, inner.maxY(), inner.maxZ() + WING_DEPTH);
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

    private static int columns(ArenaSettings s) {
        return slotCount(s.teams()) == 8 ? 3 : 2;
    }

    private static int rows(ArenaSettings s) {
        int slots = slotCount(s.teams());
        return slots == 2 ? 1 : slots == 4 ? 2 : 3;
    }

    private static int[] starts(ArenaSettings s, int count, int size) {
        int step = size + 2 * s.strip() + 2;
        return switch (count) {
            case 1 -> new int[] {0};
            case 2 -> new int[] {WALL_MIN - s.strip() - size, WALL_MAX + s.strip() + 1};
            default -> new int[] {-step, 0, step};
        };
    }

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

    /** Ana dış duvarın içinde kalan hacim. */
    public Box inner() {
        return inner;
    }

    /** Kuzey yan kanadı: içine girilebilir hedef karakolu. */
    public Box objectiveWing() {
        return objectiveWing;
    }

    /** Güney yan kanadı: tırmanılabilir gözetleme kulesi. */
    public Box watchWing() {
        return watchWing;
    }

    /** Ana arena ve iki yan kanadı kapsayan toplam sınırlayıcı kutu. */
    public Box totalBounds() {
        return new Box(
                Math.min(inner.minX(), Math.min(objectiveWing.minX(), watchWing.minX())),
                inner.minY(),
                objectiveWing.minZ(),
                Math.max(inner.maxX(), Math.max(objectiveWing.maxX(), watchWing.maxX())),
                inner.maxY(),
                watchWing.maxZ()
        );
    }

    /** Hedef karakolunun merkez koordinatı (x, y, z). */
    public int[] objectiveCenter() {
        return new int[] {objectiveWing.centerX(), settings.groundY() + 1, objectiveWing.centerZ()};
    }

    /** Gözetleme kulesinin merkez koordinatı (x, y, z). */
    public int[] watchCenter() {
        return new int[] {watchWing.centerX(), settings.groundY() + 1, watchWing.centerZ()};
    }

    /** Hedef karakolunun tam geometrik merkezi (çift genişlikli kanatlarda yarım blok hassasiyetle). */
    public double[] objectiveExactCenter() {
        return new double[] {
            (objectiveWing.minX() + objectiveWing.maxX() + 1) / 2.0,
            settings.groundY() + 1.0,
            (objectiveWing.minZ() + objectiveWing.maxZ() + 1) / 2.0
        };
    }

    /** Gözetleme kulesinin tam geometrik merkezi. */
    public double[] watchExactCenter() {
        return new double[] {
            (watchWing.minX() + watchWing.maxX() + 1) / 2.0,
            settings.groundY() + 1.0,
            (watchWing.minZ() + watchWing.maxZ() + 1) / 2.0
        };
    }

    /** Orta duvar boyunca iki uçtan da %100 ayna simetrik sütun konumu. */
    public static boolean isSymmetricPillar(int offset, int span) {
        if (span <= 0 || offset < 0 || offset >= span) {
            return false;
        }
        int d = Math.min(offset, span - 1 - offset);
        if (d == 0) {
            return true;
        }
        int gapToMirror = (span - 1) - 2 * d;
        return d % 8 == 0 && (gapToMirror == 0 || gapToMirror >= 4);
    }

    /** Orta duvar boyunca iki uçtan da %100 ayna simetrik fener konumu. */
    public static boolean isSymmetricLantern(int offset, int span) {
        if (span <= 0 || offset < 0 || offset >= span || isSymmetricPillar(offset, span)) {
            return false;
        }
        int d = Math.min(offset, span - 1 - offset);
        int gapToMirror = (span - 1) - 2 * d;
        return d % 8 == 4 && (gapToMirror == 0 || gapToMirror >= 2);
    }

    /** Bu (x, z) sütunu ana arena veya yan kanatlardan birinin içinde mi. */
    public boolean inArenaColumn(int x, int z) {
        return inner.containsColumn(x, z) || objectiveWing.containsColumn(x, z) || watchWing.containsColumn(x, z);
    }

    public int bottomY() {
        return inner.minY();
    }

    public int buildTopY() {
        return inner.maxY();
    }

    public int groundY() {
        return settings.groundY();
    }

    public int middleWallTopY() {
        return settings.groundY() + settings.middleWall();
    }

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

    /** Tarafsız şeridin tam ortasındaki kırılmaz zemin katman kayası çizgisi mi (yalnız groundY yüksekliğinde). */
    public boolean isCenterLine(int x, int y, int z) {
        return y == settings.groundY() && isMiddleWallColumn(x, z);
    }

    private static boolean along(int[] walls, int at) {
        for (int wall : walls) {
            if (at == wall || at == wall + 1) {
                return true;
            }
        }
        return false;
    }

    /** Dış duvarın sütunu mu: ana arena ve yan kanatların hemen çevresindeki tek sıra. */
    public boolean isOuterWallColumn(int x, int z) {
        if (inArenaColumn(x, z)) {
            return false;
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if ((dx != 0 || dz != 0) && inArenaColumn(x + dx, z + dz)) {
                    return true;
                }
            }
        }
        return false;
    }

    public Zone zoneAt(int x, int y, int z, boolean wallStanding) {
        if (!inArenaColumn(x, z)) {
            return isOuterWallColumn(x, z) && y < inner.maxY() + 1 ? Zone.OUTER_WALL : Zone.OUTSIDE;
        }
        if (y < inner.minY()) {
            return Zone.FLOOR;
        }
        if (isCenterLine(x, y, z)) {
            return Zone.CENTER_LINE;
        }
        if (wallStanding && y > settings.groundY() && y <= middleWallTopY() && isMiddleWallColumn(x, z)) {
            return Zone.MIDDLE_WALL;
        }
        if (y > inner.maxY()) {
            return Zone.ABOVE;
        }
        if (objectiveWing.containsColumn(x, z) || watchWing.containsColumn(x, z)) {
            return y > settings.groundY() ? Zone.STRIP : Zone.STRIP_UNDERGROUND;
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
