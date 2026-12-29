package com.cayadev.kulesavasi.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Alanın çevresindeki 3 blok: rakibe her zaman kapalı, sahibine tamirde ve savaşta açık. */
class BufferRulesTest {
    private static final EnumSet<ActionType> CHANGES = EnumSet.of(ActionType.BREAK, ActionType.PLACE, ActionType.FLUID_PLACE,
            ActionType.IGNITE, ActionType.ITEM_ON_BLOCK, ActionType.BREAK_ENTITY);

    private static Reason player(Phase phase, int round, TeamColor team, ActionType action, Zone zone) {
        return RuleEngine.checkArena(phase, round, Actor.player(team, true), action, zone);
    }

    private static ArenaLayout layout(int teams) {
        return new ArenaLayout(ArenaSettings.defaults(teams), 512, -256, Arrays.asList(TeamColor.values()).subList(0, teams));
    }

    @Test
    void sahibiTamirdeTamponunaKoyarVeKirar() {
        for (ActionType action : EnumSet.complementOf(EnumSet.of(ActionType.CHANGE))) {
            for (int round = 2; round <= 5; round++) {
                assertEquals(Reason.ALLOWED, player(Phase.BUILD, round, TeamColor.RED, action, Zone.buffer(TeamColor.RED)), action + " " + round);
                assertEquals(Reason.ENEMY_BUFFER, player(Phase.BUILD, round, TeamColor.RED, action, Zone.buffer(TeamColor.BLUE)), action + " " + round);
                assertEquals(Reason.ENEMY_AREA, player(Phase.BUILD, round, TeamColor.RED, action, Zone.area(TeamColor.BLUE)), action + " " + round);
            }
            // İlk yapımda alanın önü boş kalır.
            assertEquals(Reason.ONLY_OWN_AREA, player(Phase.BUILD, 1, TeamColor.RED, action, Zone.buffer(TeamColor.RED)), action.name());
        }
    }

    @Test
    void duzenekTamirdeKendiTamponundaCalisir() {
        Actor red = Actor.machine(TeamColor.RED);
        assertEquals(Reason.ALLOWED, RuleEngine.checkArena(Phase.BUILD, 2, red, ActionType.CHANGE, Zone.buffer(TeamColor.RED)));
        assertEquals(Reason.ONLY_OWN_AREA, RuleEngine.checkArena(Phase.BUILD, 2, red, ActionType.CHANGE, Zone.buffer(TeamColor.BLUE)));
        assertEquals(Reason.ONLY_OWN_AREA, RuleEngine.checkArena(Phase.BUILD, 2, red, ActionType.CHANGE, Zone.STRIP));
        assertEquals(Reason.ONLY_OWN_AREA, RuleEngine.checkArena(Phase.BUILD, 1, red, ActionType.CHANGE, Zone.buffer(TeamColor.RED)));
        assertEquals(Reason.COUNTDOWN, player(Phase.COUNTDOWN, 2, TeamColor.RED, ActionType.PLACE, Zone.buffer(TeamColor.RED)));
    }

    /** Her takım sayısında, alanın dört yanındaki ve köşelerindeki tampon, tabandan tavana kadar. */
    @Test
    void ikidenSekizeHerTakimVeHerYan() {
        for (int teams = 2; teams <= 8; teams++) {
            ArenaLayout layout = layout(teams);
            int buffer = layout.settings().buffer();
            assertEquals(3, buffer);
            for (int slot = 0; slot < layout.slots(); slot++) {
                TeamColor owner = layout.owner(slot);
                if (owner == null) {
                    continue;
                }
                Box area = layout.area(slot);
                int seen = 0;
                for (int x = area.minX() - buffer; x <= area.maxX() + buffer; x++) {
                    for (int z = area.minZ() - buffer; z <= area.maxZ() + buffer; z++) {
                        if (area.containsColumn(x, z)) {
                            continue;
                        }
                        for (int y : new int[] {area.minY(), layout.groundY(), layout.groundY() + 1, area.maxY()}) {
                            Zone zone = layout.zoneAt(x, y, z, true);
                            String where = teams + " takım, " + owner + " " + x + "," + y + "," + z + " " + zone.type();
                            // Alanın yanı ya duvardır ya yan kanattır ya da sahibinin kendi tamponudur; başkasının olamaz.
                            assertTrue(zone.owner() == null || zone.owner() == owner, where);
                            if (zone.type() != ZoneType.BUFFER) {
                                continue;
                            }
                            seen++;
                            for (ActionType action : CHANGES) {
                                assertEquals(Reason.ALLOWED, player(Phase.BUILD, 2, owner, action, zone), where);
                                assertEquals(Reason.ALLOWED, player(Phase.BATTLE, 1, owner, action, zone), where);
                                for (TeamColor other : TeamColor.values()) {
                                    if (other != owner) {
                                        assertEquals(Reason.ENEMY_BUFFER, player(Phase.BUILD, 2, other, action, zone), where);
                                        assertEquals(Reason.ENEMY_BUFFER, player(Phase.BATTLE, 1, other, action, zone), where);
                                    }
                                }
                            }
                        }
                        // Tabanın altı ve tavanın üstü kimseye açılmaz.
                        assertNull(layout.zoneAt(x, area.minY() - 1, z, true).owner());
                        assertNull(layout.zoneAt(x, area.maxY() + 1, z, true).owner());
                    }
                }
                assertTrue(seen > 0, teams + " takımda " + owner + " tamponu yok");
            }
        }
    }

    /** Arenada iki tampon hiç üst üste gelmez: alanların arası iki tampondan geniştir. */
    @Test
    void arenadaTamponlarCakismaz() {
        for (int teams = 2; teams <= 8; teams++) {
            ArenaLayout layout = layout(teams);
            for (int a = 0; a < layout.slots(); a++) {
                for (int b = a + 1; b < layout.slots(); b++) {
                    int buffer = layout.settings().buffer();
                    assertTrue(!layout.area(a).expandSides(buffer).intersects(layout.area(b).expandSides(buffer)), teams + " takım, " + a + " ve " + b);
                }
            }
        }
    }

    /** Elle çizilen bölgede tampon altı yöndedir; iki takımınki çakışırsa orası kimsenin değildir. */
    @Test
    void bolgedeAltiYonVeCakisma() {
        RegionBook book = new RegionBook();
        book.add(new Region("a", "w", new Box(0, 60, 0, 9, 69, 9), TeamColor.RED));
        for (int[] at : new int[][] {{-3, 65, 5}, {12, 65, 5}, {5, 57, 5}, {5, 72, 5}, {5, 65, -3}, {5, 65, 12}}) {
            Zone zone = book.zoneAt("w", at[0], at[1], at[2], 3);
            assertEquals(Zone.buffer(TeamColor.RED), zone);
            assertEquals(Reason.ALLOWED, RuleEngine.checkRegion(Actor.player(TeamColor.RED, true), ActionType.PLACE, zone));
            assertEquals(Reason.ENEMY_BUFFER, RuleEngine.checkRegion(Actor.player(TeamColor.BLUE, true), ActionType.PLACE, zone));
        }
        book.add(new Region("b", "w", new Box(14, 60, 0, 20, 69, 9), TeamColor.BLUE));
        Zone both = book.zoneAt("w", 12, 65, 5, 3);
        assertEquals(Zone.CONTESTED_BUFFER, both);
        for (TeamColor team : List.of(TeamColor.RED, TeamColor.BLUE)) {
            assertEquals(Reason.ENEMY_BUFFER, RuleEngine.checkRegion(Actor.player(team, true), ActionType.PLACE, both));
            assertEquals(Reason.ENEMY_BUFFER, player(Phase.BUILD, 2, team, ActionType.PLACE, both));
        }
    }
}
