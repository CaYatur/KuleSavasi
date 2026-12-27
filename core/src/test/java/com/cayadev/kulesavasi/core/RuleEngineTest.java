package com.cayadev.kulesavasi.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Plandaki 7.2 izin tablosunun her hücresi. */
class RuleEngineTest {
    private static final Actor RED = Actor.player(TeamColor.RED, true);
    private static final Zone OWN = Zone.area(TeamColor.RED);
    private static final Zone OWN_BUFFER = Zone.buffer(TeamColor.RED);
    private static final Zone ENEMY = Zone.area(TeamColor.BLUE);
    private static final Zone ENEMY_BUFFER = Zone.buffer(TeamColor.BLUE);
    private static final EnumSet<ActionType> CHANGES = EnumSet.of(ActionType.BREAK, ActionType.PLACE, ActionType.FLUID_PLACE,
            ActionType.IGNITE, ActionType.ITEM_ON_BLOCK, ActionType.BREAK_ENTITY);
    private static final EnumSet<ActionType> TOUCHES = EnumSet.of(ActionType.INTERACT, ActionType.FLUID_TAKE);

    private static Reason check(Phase phase, Actor actor, ActionType action, Zone zone) {
        return RuleEngine.checkArena(phase, actor, action, zone);
    }

    @Test
    void yapimdaYalnizKendiAlani() {
        for (ActionType action : EnumSet.complementOf(EnumSet.of(ActionType.CHANGE))) {
            assertEquals(Reason.ALLOWED, check(Phase.BUILD, RED, action, OWN), action.name());
            assertEquals(Reason.ENEMY_AREA, check(Phase.BUILD, RED, action, ENEMY), action.name());
            for (Zone zone : List.of(OWN_BUFFER, ENEMY_BUFFER, Zone.STRIP, Zone.STRIP_UNDERGROUND)) {
                assertEquals(Reason.ONLY_OWN_AREA, check(Phase.BUILD, RED, action, zone), action + " " + zone);
            }
            assertEquals(Reason.MIDDLE_WALL, check(Phase.BUILD, RED, action, Zone.MIDDLE_WALL));
        }
    }

    @Test
    void savastaKendiAlaniVeSerit() {
        for (Zone zone : List.of(OWN, OWN_BUFFER, Zone.STRIP, Zone.STRIP_UNDERGROUND)) {
            for (ActionType action : EnumSet.complementOf(EnumSet.of(ActionType.CHANGE))) {
                assertEquals(Reason.ALLOWED, check(Phase.BATTLE, RED, action, zone), action + " " + zone);
            }
        }
    }

    @Test
    void savastaRakipAlanVeTampon() {
        for (ActionType action : CHANGES) {
            assertEquals(Reason.ENEMY_AREA, check(Phase.BATTLE, RED, action, ENEMY), action.name());
            assertEquals(Reason.ENEMY_BUFFER, check(Phase.BATTLE, RED, action, ENEMY_BUFFER), action.name());
        }
        for (ActionType action : TOUCHES) {
            assertEquals(Reason.ALLOWED, check(Phase.BATTLE, RED, action, ENEMY), action.name());
            assertEquals(Reason.ALLOWED, check(Phase.BATTLE, RED, action, ENEMY_BUFFER), action.name());
        }
    }

    @Test
    void sabitYerlereKimseDokunamaz() {
        for (Phase phase : Phase.values()) {
            for (Actor actor : List.of(RED, Actor.machine(TeamColor.RED), Actor.explosion(TeamColor.RED), Actor.projectile(null), Actor.UNKNOWN)) {
                assertEquals(Reason.OUTER_WALL, check(phase, actor, ActionType.BREAK, Zone.OUTER_WALL));
                assertEquals(phase == Phase.BUILD ? Reason.ALLOWED : Reason.OUTSIDE_ARENA, check(phase, actor, ActionType.PLACE, Zone.OUTSIDE));
                assertEquals(Reason.TOO_HIGH, check(phase, actor, ActionType.PLACE, Zone.ABOVE));
                assertEquals(Reason.ARENA_FLOOR, check(phase, actor, ActionType.BREAK, Zone.FLOOR));
            }
            assertEquals(Reason.ALLOWED, check(phase, Actor.SYSTEM, ActionType.CHANGE, Zone.OUTER_WALL));
        }
    }

    @Test
    void maciOlmayanVeOlenDokunamaz() {
        assertEquals(Reason.NOT_IN_MATCH, check(Phase.BATTLE, Actor.player(null, true), ActionType.PLACE, Zone.STRIP));
        assertEquals(Reason.NOT_IN_MATCH, check(Phase.BATTLE, Actor.player(null, true), ActionType.INTERACT, OWN));
        for (ActionType action : ActionType.values()) {
            assertEquals(Reason.DEAD, check(Phase.BATTLE, Actor.player(TeamColor.RED, false), action, OWN));
        }
    }

    @Test
    void beklemeAsamalari() {
        assertEquals(Reason.MATCH_NOT_STARTED, check(Phase.LOBBY, RED, ActionType.PLACE, OWN));
        assertEquals(Reason.COUNTDOWN, check(Phase.COUNTDOWN, RED, ActionType.PLACE, OWN));
        assertEquals(Reason.COUNTDOWN, check(Phase.OPENING, RED, ActionType.INTERACT, OWN));
        assertEquals(Reason.MATCH_ENDED, check(Phase.ENDED, RED, ActionType.BREAK, ENEMY));
        assertEquals(Reason.ALLOWED, check(Phase.ENDED, RED, ActionType.INTERACT, ENEMY));
    }

    @Test
    void kurucuYalnizMacDisindaDuzenler() {
        assertEquals(Reason.ALLOWED, check(Phase.LOBBY, Actor.arenaEditor(), ActionType.PLACE, Zone.OUTSIDE));
        assertEquals(Reason.ALLOWED, check(Phase.ENDED, Actor.arenaEditor(), ActionType.BREAK, ENEMY));
        assertEquals(Reason.NOT_IN_MATCH, check(Phase.BATTLE, Actor.arenaEditor(), ActionType.BREAK, ENEMY));
        assertEquals(Reason.NOT_IN_MATCH, check(Phase.BUILD, Actor.arenaEditor(), ActionType.BREAK, ENEMY));
    }

    @Test
    void duzenekRakipAlanaUzanamaz() {
        Actor red = Actor.machine(TeamColor.RED);
        Actor strip = Actor.machine(null);
        assertEquals(Reason.ALLOWED, check(Phase.BUILD, red, ActionType.CHANGE, OWN));
        assertEquals(Reason.ONLY_OWN_AREA, check(Phase.BUILD, red, ActionType.CHANGE, OWN_BUFFER));
        assertEquals(Reason.ONLY_OWN_AREA, check(Phase.BUILD, red, ActionType.CHANGE, Zone.STRIP));
        assertEquals(Reason.ALLOWED, check(Phase.BATTLE, red, ActionType.CHANGE, OWN_BUFFER));
        assertEquals(Reason.ALLOWED, check(Phase.BATTLE, red, ActionType.CHANGE, Zone.STRIP));
        assertEquals(Reason.ENEMY_BUFFER, check(Phase.BATTLE, red, ActionType.CHANGE, ENEMY_BUFFER));
        assertEquals(Reason.ENEMY_AREA, check(Phase.BATTLE, red, ActionType.CHANGE, ENEMY));
        assertEquals(Reason.ALLOWED, check(Phase.BATTLE, strip, ActionType.CHANGE, Zone.STRIP));
        assertEquals(Reason.ENEMY_BUFFER, check(Phase.BATTLE, strip, ActionType.CHANGE, OWN_BUFFER));
        assertEquals(Reason.ENEMY_AREA, check(Phase.BATTLE, strip, ActionType.CHANGE, OWN));
    }

    @Test
    void patlamaVeMermiSavastaRakibeEtkiler() {
        for (Actor actor : List.of(Actor.explosion(TeamColor.RED), Actor.projectile(TeamColor.RED), Actor.explosion(null))) {
            for (Zone zone : List.of(OWN, ENEMY, ENEMY_BUFFER, Zone.STRIP)) {
                assertEquals(Reason.ALLOWED, check(Phase.BATTLE, actor, ActionType.CHANGE, zone));
                assertFalse(check(Phase.OPENING, actor, ActionType.CHANGE, zone).allowed());
                assertFalse(check(Phase.ENDED, actor, ActionType.CHANGE, zone).allowed());
            }
            assertFalse(check(Phase.BUILD, actor, ActionType.CHANGE, ENEMY).allowed());
            assertFalse(check(Phase.BUILD, actor, ActionType.CHANGE, Zone.STRIP).allowed());
        }
        assertEquals(Reason.ALLOWED, check(Phase.BUILD, Actor.explosion(TeamColor.RED), ActionType.CHANGE, OWN));
        assertFalse(check(Phase.BUILD, Actor.explosion(null), ActionType.CHANGE, OWN).allowed());
    }

    @Test
    void eskiEklentininBolgeKurallari() {
        for (ActionType action : CHANGES) {
            assertEquals(Reason.ALLOWED, RuleEngine.checkRegion(RED, action, OWN));
            assertEquals(Reason.ALLOWED, RuleEngine.checkRegion(RED, action, OWN_BUFFER));
            assertEquals(Reason.ALLOWED, RuleEngine.checkRegion(RED, action, Zone.NONE));
            assertEquals(Reason.ENEMY_AREA, RuleEngine.checkRegion(RED, action, ENEMY));
            assertEquals(Reason.ENEMY_BUFFER, RuleEngine.checkRegion(RED, action, ENEMY_BUFFER));
            assertEquals(Reason.ENEMY_BUFFER, RuleEngine.checkRegion(RED, action, Zone.CONTESTED_BUFFER));
            assertEquals(Reason.NOT_IN_TEAM, RuleEngine.checkRegion(Actor.player(null, true), action, OWN));
        }
        assertEquals(Reason.ALLOWED, RuleEngine.checkRegion(RED, ActionType.INTERACT, ENEMY));
        assertEquals(Reason.ALLOWED, RuleEngine.checkRegion(Actor.explosion(TeamColor.RED), ActionType.CHANGE, ENEMY));
        assertEquals(Reason.ENEMY_AREA, RuleEngine.checkRegion(Actor.machine(null), ActionType.CHANGE, ENEMY));
    }

    @Test
    void oyuncununDurabilecegiYer() {
        ArenaLayout layout = new ArenaLayout(ArenaSettings.defaults(2), 0, 0, List.of(TeamColor.RED, TeamColor.BLUE));
        assertTrue(RuleEngine.mayStand(Phase.BUILD, layout, TeamColor.RED, 32, 41, 0));
        assertTrue(RuleEngine.mayStand(Phase.BUILD, layout, TeamColor.RED, 32, -60, 0));
        assertTrue(RuleEngine.mayStand(Phase.BUILD, layout, TeamColor.RED, 40, 130, 40));
        assertFalse(RuleEngine.mayStand(Phase.BUILD, layout, TeamColor.RED, 40, 131, 40));
        assertFalse(RuleEngine.mayStand(Phase.BUILD, layout, TeamColor.RED, -40, 41, 0)); // enemy BLUE area blocked in BUILD
        assertFalse(RuleEngine.mayStand(Phase.BUILD, layout, null, 40, 41, 0));
        assertTrue(RuleEngine.mayStand(Phase.BUILD, layout, TeamColor.RED, 15, 41, 0));   // #7 outside/strip walkable
        assertTrue(RuleEngine.mayStand(Phase.BATTLE, layout, TeamColor.RED, -40, 41, 0));
        assertTrue(RuleEngine.mayStand(Phase.BATTLE, layout, TeamColor.RED, 0, 41, 0));
        assertTrue(RuleEngine.mayStand(Phase.BATTLE, layout, TeamColor.RED, 120, 41, -10)); // #7 outside arena walkable
        assertFalse(RuleEngine.mayStand(Phase.BATTLE, layout, TeamColor.RED, 0, -62, 0));   // void blocked
    }
}
