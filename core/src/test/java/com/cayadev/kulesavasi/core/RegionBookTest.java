package com.cayadev.kulesavasi.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class RegionBookTest {
    private static final String WORLD = "minecraft:overworld";

    private static Region region(String name, int x, TeamColor owner) {
        return new Region(name, WORLD, new Box(x, 60, 0, x + 9, 70, 9), owner);
    }

    @Test
    void tamponAltiYondeUcBlok() {
        RegionBook book = new RegionBook();
        book.add(region("a", 0, TeamColor.RED));
        Zone buffer = Zone.buffer(TeamColor.RED);
        assertEquals(Zone.area(TeamColor.RED), book.zoneAt(WORLD, 0, 60, 0, 3));
        assertEquals(buffer, book.zoneAt(WORLD, -3, 57, -3, 3));
        assertEquals(buffer, book.zoneAt(WORLD, 12, 73, 12, 3));
        assertEquals(Zone.NONE, book.zoneAt(WORLD, -4, 60, 0, 3));
        assertEquals(Zone.NONE, book.zoneAt(WORLD, 0, 74, 0, 3));
        assertEquals(Zone.NONE, book.zoneAt("minecraft:the_nether", 0, 60, 0, 3));
    }

    /** Eski eklentide yakın iki bölgenin sahibi rastgele seçiliyordu. */
    @Test
    void yakinBolgelerSiradanBagimsiz() {
        for (boolean redFirst : new boolean[] {true, false}) {
            RegionBook book = new RegionBook();
            Region red = region("k", 0, TeamColor.RED);
            Region blue = region("m", 12, TeamColor.BLUE);
            book.add(redFirst ? red : blue);
            book.add(redFirst ? blue : red);
            assertEquals(Zone.area(TeamColor.RED), book.zoneAt(WORLD, 9, 60, 0, 3));
            assertEquals(Zone.area(TeamColor.BLUE), book.zoneAt(WORLD, 12, 60, 0, 3));
            assertEquals(Zone.CONTESTED_BUFFER, book.zoneAt(WORLD, 10, 60, 0, 3));
        }
    }

    @Test
    void cakisanBolgeKurulmaz() {
        RegionBook book = new RegionBook();
        assertEquals(RegionBook.Result.OK, book.add(region("a", 0, TeamColor.RED)));
        assertEquals(RegionBook.Result.NAME_TAKEN, book.add(region("A", 50, TeamColor.RED)));
        assertEquals(RegionBook.Result.OVERLAPS, book.add(region("b", 9, TeamColor.BLUE)));
        assertEquals(RegionBook.Result.OK, book.add(region("b", 9, TeamColor.RED)));
        assertEquals(RegionBook.Result.OVERLAPS, book.transfer("b", TeamColor.BLUE));
        assertEquals(TeamColor.RED, book.byName("b").owner());
        assertTrue(book.remove("a"));
        assertEquals(RegionBook.Result.OK, book.transfer("b", TeamColor.BLUE));
    }

    @Test
    void takimAdlari() {
        Roster roster = Roster.withDefaults();
        assertSame(roster.byColor(TeamColor.RED), roster.find("kirmizi"));
        assertSame(roster.byColor(TeamColor.RED), roster.find("KIRMIZI"));
        assertSame(roster.byColor(TeamColor.BLUE), roster.find("blue"));
        assertNull(roster.create("Başka", TeamColor.RED), "renk dolu");
        assertNull(roster.create("MAVİ", TeamColor.GREEN), "ad dolu");
        assertNotNull(roster.create("Yeşiller", TeamColor.GREEN));
        UUID id = new UUID(0, 9);
        roster.join(id, "x", roster.find("mavi"));
        roster.join(id, "x", roster.find("yesiller"));
        assertEquals(TeamColor.GREEN, roster.teamOf(id).color());
        assertEquals(0, roster.find("mavi").members().size());
    }
}
