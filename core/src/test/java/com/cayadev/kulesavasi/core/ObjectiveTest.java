package com.cayadev.kulesavasi.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Hedef Karakolu ve Gözetleme Kulesi, kısaltılmamış varsayılan sürelerle. */
class ObjectiveTest {
    private static final TeamColor RED = TeamColor.RED;
    private static final TeamColor BLUE = TeamColor.BLUE;
    private static final UUID R1 = new UUID(0, 1);
    private static final UUID R2 = new UUID(0, 2);
    private static final UUID B1 = new UUID(0, 3);
    private static final UUID B2 = new UUID(0, 4);

    private static Match build() {
        Roster roster = Roster.withDefaults();
        roster.join(R1, "k1", roster.byColor(RED));
        roster.join(R2, "k2", roster.byColor(RED));
        roster.join(B1, "m1", roster.byColor(BLUE));
        roster.join(B2, "m2", roster.byColor(BLUE));
        Match match = new Match(ArenaSettings.defaults(2), 0, 0, MatchOptions.defaults());
        match.setArenaReady(true);
        assertEquals(Match.StartProblem.NONE, match.startBuild(roster, List.of(R1, R2, B1, B2), false));
        return match;
    }

    /** Hazır denince savaşa kadar; yolda karakol hiç açık görünmez. */
    private static void toBattle(Match match) {
        match.players().forEach(player -> match.setReady(player.id(), true));
        for (int i = 0; i < 5000 && match.phase() != Phase.BATTLE; i++) {
            assertFalse(match.idleOpen(), "savaştan önce kapalı: " + match.phase());
            match.setWallDown(match.phase() == Phase.OPENING);
            match.tick();
        }
        assertEquals(Phase.BATTLE, match.phase());
        match.drainEvents();
    }

    private static int hold(Match match, TeamColor team, int ticks) {
        int earned = 0;
        for (int i = 0; i < ticks; i++) {
            earned += match.holdIdle(Set.of(team));
        }
        return earned;
    }

    @Test
    void savasinIlkAnindanAciktir() {
        Match match = build();
        assertFalse(match.idleOpen());
        assertEquals(0, hold(match, RED, 700));
        assertNull(match.objectiveOwner(), "yapımda alınmaz");
        toBattle(match);
        assertTrue(match.idleOpen());
        assertEquals(0, hold(match, RED, 599));
        assertNull(match.objectiveOwner());
        assertEquals(15, hold(match, RED, 1));
        assertEquals(RED, match.objectiveOwner());
        assertEquals(15, match.team(RED).points());
        assertEquals(1, match.player(R1).takeBonusClips());
        assertTrue(match.idleOpen(), "alındıktan sonra da açık kalır");
    }

    @Test
    void herAlistaHakVerirVeGerideOlanFazlaPuanAlir() {
        Match match = build();
        toBattle(match);
        for (UUID id : List.of(R1, B1)) {
            for (int i = 0; i < 2; i++) {
                match.fall(id, null, null, false);
                assertTrue(match.giveUp(id), "bir hak harcar, hemen canlanır");
            }
        }
        assertEquals(2, match.team(RED).lives());
        assertEquals(15, hold(match, RED, 600));
        assertEquals(4, match.team(RED).lives());
        assertEquals(23, hold(match, BLUE, 600), "hakkı az olan takım 1,5 kat alır, mesaj da bunu söyler");
        assertEquals(4, match.team(BLUE).lives());
        assertEquals(BLUE, match.objectiveOwner());
    }

    @Test
    void durdurmadaVeAyarKapaliykenIlerlemez() {
        Match match = build();
        toBattle(match);
        assertTrue(match.pause());
        hold(match, RED, 700);
        assertEquals(0, match.idleTicks());
        match = build();
        match.rules().objective = false;
        toBattle(match);
        assertFalse(match.idleOpen());
        hold(match, RED, 700);
        assertNull(match.objectiveOwner());
    }

    @Test
    void yeniRauntTemizBaslar() {
        Match match = build();
        toBattle(match);
        hold(match, RED, 600);
        hold(match, BLUE, 300);
        for (int i = 0; i < 1200; i++) {
            match.holdWatch(Set.of(RED));
        }
        for (int i = 0; i < 1190; i++) {
            match.holdWatch(Set.of(BLUE));
        }
        match.holdWatch(Set.of(RED, BLUE));
        match.holdIdle(Set.of(RED, BLUE));
        assertEquals(RED, match.watchOwner());
        assertEquals(1190, match.watchWork());
        assertTrue(match.stop());
        assertTrue(match.nextRound());
        clean(match);
        toBattle(match);
        clean(match);
        assertTrue(match.idleOpen(), "ikinci rauntta da baştan açık");
        for (int i = 0; i < 1199; i++) {
            match.holdWatch(Set.of(BLUE));
        }
        assertNull(match.watchOwner(), "önceki raundun ilerlemesi sayılmaz");
        match.holdWatch(Set.of(BLUE));
        assertEquals(BLUE, match.watchOwner());
    }

    private static void clean(Match match) {
        assertNull(match.objectiveOwner());
        assertNull(match.idleHolder());
        assertEquals(0, match.idleTicks());
        assertFalse(match.idleContested());
        assertNull(match.watchOwner());
        assertNull(match.watchWorker());
        assertEquals(0, match.watchWork());
        assertFalse(match.watchContested());
    }

    /** Eski sürümde savaş ortasında, karakol kilitliyken kaydedilen maç. */
    @Test
    void eskiKayittaDaAcilir() throws IOException {
        String json = Files.readString(Path.of("src/test/resources/eski/durum-0.4.0-savas.json"), StandardCharsets.UTF_8);
        assertTrue(json.contains("\"idleOpen\": false"));
        Match match = StateFile.fromJson(json).match();
        assertEquals(Phase.BATTLE, match.phase());
        assertTrue(match.idleOpen());
        hold(match, BLUE, 600);
        assertEquals(BLUE, match.objectiveOwner());
        assertEquals(BLUE, StateFile.fromJson(StateFile.toJson(stateOf(match))).match().objectiveOwner());
    }

    private static GameState stateOf(Match match) {
        GameState state = new GameState();
        state.setMatch(match);
        return state;
    }
}
