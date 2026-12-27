package com.cayadev.kulesavasi.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class ArenaLayoutTest {
    private static ArenaSettings plan(int teams) {
        ArenaSettings d = ArenaSettings.defaults(teams);
        return new ArenaSettings(d.teams(), d.length(), d.width(), 15, d.buffer(), d.outerWall(), d.middleWall(), 90, d.underground(), d.groundY());
    }
    private static final Zone RED = Zone.area(TeamColor.RED);
    private static final Zone BLUE = Zone.area(TeamColor.BLUE);

    private static ArenaLayout two() {
        return new ArenaLayout(plan(2), 0, 0, List.of(TeamColor.RED, TeamColor.BLUE));
    }

    private static ArenaLayout four() {
        return new ArenaLayout(plan(4), 0, 0,
                List.of(TeamColor.RED, TeamColor.BLUE, TeamColor.GREEN, TeamColor.YELLOW));
    }

    @Test
    void ikiTakimliOlculerPlandakiGibi() {
        ArenaLayout layout = two();
        assertEquals(new Box(16, -60, 0, 66, 104, 82), layout.area(0));
        assertEquals(new Box(-67, -60, 0, -17, 104, 82), layout.area(1));
        assertEquals(134, layout.inner().sizeX());
        assertEquals(83, layout.inner().sizeZ());
        assertEquals(136, layout.middleWallTopY());
        assertEquals(130, layout.flightTopY());
    }

    @Test
    void dortTakimliOlculerPlandakiGibi() {
        ArenaLayout layout = four();
        assertEquals(134, layout.inner().sizeX());
        assertEquals(198, layout.inner().sizeZ());
        assertEquals(new Box(16, -60, 16, 66, 104, 98), layout.area(0));
        assertEquals(new Box(-67, -60, -99, -17, 104, -17), layout.area(1));
    }

    @Test
    void altiVeSekizTakimliOlculerPlandakiGibi() {
        for (int teams = 5; teams <= 8; teams++) {
            ArenaLayout layout = new ArenaLayout(plan(teams), 0, 0, Arrays.asList(TeamColor.values()).subList(0, ArenaLayout.slotCount(teams)));
            assertEquals(teams <= 6 ? 6 : 8, layout.slots());
            assertEquals(teams <= 6 ? 128 : 208, layout.inner().sizeX());
            assertEquals(208, layout.inner().sizeZ());
            int walls = 0;
            for (int x = layout.inner().minX(); x <= layout.inner().maxX(); x++) {
                walls += layout.isMiddleWallColumn(x, layout.inner().minZ()) ? 1 : 0;
            }
            assertEquals(teams <= 6 ? 2 : 4, walls);
            for (int slot = 0; slot < layout.slots(); slot++) {
                Box area = layout.area(slot);
                assertEquals(48, area.sizeX());
                assertEquals(48, area.sizeZ());
                assertEquals(0, area.minX() & 15);
                assertEquals(0, area.minZ() & 15);
                assertEquals(Zone.area(TeamColor.values()[slot]), layout.zoneAt(area.centerX(), 60, area.centerZ(), true));
            }
        }
    }

    /** Sekiz takımda ortadaki bölme kimsenin değildir; üç bölmeli kenarda duvar boşluğun ortasındadır. */
    @Test
    void sekizTakimdaOrtaTarafsizdir() {
        ArenaLayout layout = new ArenaLayout(plan(8), 1024, 0, Arrays.asList(TeamColor.values()));
        assertEquals(Zone.STRIP, layout.zoneAt(1024 + 24, 60, 24, false));
        assertEquals(Zone.MIDDLE_WALL, layout.zoneAt(1024 + 63, 60, 24, true));
        assertEquals(Zone.MIDDLE_WALL, layout.zoneAt(1024 + 24, 60, -17, true));
        assertEquals(1024 + 23, layout.centerX(), 1);
        assertEquals(plan(6).sized(0).problem(), "");
        assertEquals(plan(8).sized(2).length(), 64);
    }

    /** Sonraki adımdaki gizleme buna dayanır: rakip alandan hiçbir sütun ortak parçaya düşmez. */
    @Test
    void takimAlanlariParcaPaylasmaz() {
        for (int teams = 2; teams <= 8; teams++) {
            ArenaLayout layout = new ArenaLayout(ArenaSettings.defaults(teams), 1024, -512, Arrays.asList(TeamColor.values()));
            for (int a = 0; a < layout.slots(); a++) {
                for (int b = a + 1; b < layout.slots(); b++) {
                    Box one = layout.area(a);
                    Box two = layout.area(b);
                    boolean shareX = one.minX() >> 4 <= two.maxX() >> 4 && two.minX() >> 4 <= one.maxX() >> 4;
                    boolean shareZ = one.minZ() >> 4 <= two.maxZ() >> 4 && two.minZ() >> 4 <= one.maxZ() >> 4;
                    assertFalse(shareX && shareZ, teams + " takım, bölme " + a + " ve " + b);
                }
            }
        }
    }

    @Test
    void tamponUcBlokturVeDorduncuSerbesttir() {
        ArenaLayout layout = two();
        assertEquals(RED, layout.zoneAt(16, 41, 40, false));
        assertEquals(Zone.buffer(TeamColor.RED), layout.zoneAt(15, 41, 40, false));
        assertEquals(Zone.buffer(TeamColor.RED), layout.zoneAt(13, 41, 40, false));
        assertEquals(Zone.STRIP, layout.zoneAt(12, 41, 40, false));
        assertEquals(BLUE, layout.zoneAt(-17, 41, 40, false));
        assertEquals(Zone.buffer(TeamColor.BLUE), layout.zoneAt(-14, 41, 40, false));
        assertEquals(Zone.STRIP, layout.zoneAt(-13, 41, 40, false));
    }

    @Test
    void koseler() {
        ArenaLayout layout = two();
        Box area = layout.area(0);
        for (int x : new int[] {area.minX(), area.maxX()}) {
            for (int z : new int[] {area.minZ(), area.maxZ()}) {
                for (int y : new int[] {area.minY(), area.maxY()}) {
                    assertEquals(RED, layout.zoneAt(x, y, z, true));
                }
                assertEquals(Zone.FLOOR, layout.zoneAt(x, area.minY() - 1, z, true));
                assertEquals(Zone.ABOVE, layout.zoneAt(x, area.maxY() + 1, z, true));
            }
        }
        assertEquals(Zone.OUTER_WALL, layout.zoneAt(67, 41, 83, true));
        assertEquals(Zone.OUTER_WALL, layout.zoneAt(67, 41, 40, true));
        assertEquals(Zone.OUTER_WALL, layout.zoneAt(-68, -60, -1, true));
        assertEquals(Zone.OUTSIDE, layout.zoneAt(68, 41, 40, true));
        assertEquals(Zone.OUTSIDE, layout.zoneAt(67, 105, 40, true));
    }

    @Test
    void dortTakimdaCaprazTampon() {
        ArenaLayout layout = four();
        assertEquals(Zone.buffer(TeamColor.RED), layout.zoneAt(13, 41, 13, false));
        assertEquals(Zone.STRIP, layout.zoneAt(12, 41, 13, false));
        assertEquals(Zone.STRIP, layout.zoneAt(13, 41, 12, false));
    }

    @Test
    void ortaDuvarYalnizAyaktaykenVeYerUstunde() {
        ArenaLayout layout = two();
        for (int x : new int[] {-1, 0}) {
            assertEquals(Zone.MIDDLE_WALL, layout.zoneAt(x, 41, 5, true));
            assertEquals(Zone.MIDDLE_WALL, layout.zoneAt(x, 136, 5, true));
            assertEquals(Zone.ABOVE, layout.zoneAt(x, 137, 5, true));
            assertEquals(Zone.CENTER_LINE, layout.zoneAt(x, 40, 5, true));
            assertEquals(Zone.STRIP_UNDERGROUND, layout.zoneAt(x, 39, 5, true));
            assertEquals(Zone.STRIP, layout.zoneAt(x, 41, 5, false));
            assertEquals(Zone.ABOVE, layout.zoneAt(x, 105, 5, false));
        }
        assertEquals(Zone.STRIP, layout.zoneAt(1, 41, 5, true));
        assertFalse(layout.isMiddleWallColumn(20, 0));
        assertTrue(four().isMiddleWallColumn(20, 0));
    }

    @Test
    void ucTakimdaBosBolmeTarafsizdir() {
        ArenaLayout layout = new ArenaLayout(ArenaSettings.defaults(3), 0, 0,
                Arrays.asList(TeamColor.RED, TeamColor.BLUE, TeamColor.GREEN, null));
        Box empty = layout.area(3);
        assertEquals(Zone.STRIP, layout.zoneAt(empty.minX(), 60, empty.minZ(), false));
        assertEquals(Zone.STRIP, layout.zoneAt(empty.minX() - 1, 60, empty.minZ(), false));
    }

    @Test
    void baslangicNoktasiKaydirilabilir() {
        ArenaLayout layout = new ArenaLayout(plan(2), 2048, 512, List.of(TeamColor.RED, TeamColor.BLUE));
        assertEquals(RED, layout.zoneAt(2048 + 16, 41, 512, true));
        assertEquals(Zone.OUTSIDE, layout.zoneAt(16, 41, 0, true));
    }

    @Test
    void ayarSinirlari() {
        assertEquals("", plan(2).problem());
        assertEquals("", ArenaSettings.small(4).problem());
        assertEquals("", ArenaSettings.large(3).problem());
        assertEquals("teams", ArenaSettings.defaults(9).problem());
        assertEquals("", plan(8).problem());
        assertEquals("teams", ArenaSettings.defaults(1).problem());
        assertEquals("area", plan(2).withArea(4, 50).problem());
        assertEquals("height", plan(2).withHeights(64, 80, 90, 100).problem());
        assertEquals("height", plan(2).withHeights(64, 280, 90, 100).problem());
        assertEquals("underground", plan(2).withHeights(64, 96, 90, 101).problem());
    }
}
