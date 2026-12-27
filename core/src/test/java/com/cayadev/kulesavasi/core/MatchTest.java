package com.cayadev.kulesavasi.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MatchTest {
    private final UUID red1 = new UUID(0, 1);
    private final UUID red2 = new UUID(0, 2);
    private final UUID blue1 = new UUID(0, 3);
    private final UUID blue2 = new UUID(0, 4);

    private Match build(int livesPerPlayer) {
        Roster roster = Roster.withDefaults();
        roster.join(red1, "k1", roster.byColor(TeamColor.RED));
        roster.join(red2, "k2", roster.byColor(TeamColor.RED));
        roster.join(blue1, "m1", roster.byColor(TeamColor.BLUE));
        roster.join(blue2, "m2", roster.byColor(TeamColor.BLUE));
        Match match = new Match(ArenaSettings.defaults(2), 0, 0, new MatchOptions(200, 100, livesPerPlayer, 100, 60, 1200, false));
        assertEquals(Match.StartProblem.ARENA_NOT_READY, match.startBuild(roster, List.of(), false));
        match.rules().downed = false;
        match.rules().dogTags = false;
        match.rules().killReward = 0;
        match.rules().killRewardBehind = 0;
        match.setArenaReady(true);
        assertEquals(Match.StartProblem.NONE, match.startBuild(roster, List.of(red1, red2, blue1, blue2), false));
        return match;
    }

    private Match battle(int livesPerPlayer) {
        Match match = build(livesPerPlayer);
        for (UUID id : List.of(red1, red2, blue1, blue2)) {
            assertTrue(match.setReady(id, true));
        }
        assertEquals(Phase.COUNTDOWN, match.phase());
        run(match, 200);
        assertEquals(Phase.OPENING, match.phase());
        run(match, 150);
        assertEquals(Phase.OPENING, match.phase(), "duvar inmeden savaş başlamaz");
        match.setWallDown(true);
        run(match, 1);
        assertEquals(Phase.BATTLE, match.phase());
        match.drainEvents();
        return match;
    }

    private static void run(Match match, int ticks) {
        for (int i = 0; i < ticks; i++) {
            match.tick();
        }
    }

    @Test
    void hazirOyuTakiminBututnuIster() {
        Match match = build(3);
        match.setReady(red1, true);
        assertFalse(match.teamReady(TeamColor.RED));
        match.setReady(red2, true);
        assertTrue(match.teamReady(TeamColor.RED));
        match.setReady(blue1, true);
        assertEquals(Phase.BUILD, match.phase());
        // Çevrimdışı oyuncu takımını bekletmez, ama takımın bir çevrimiçi oyu olmalıdır.
        match.setOnline(blue2, false);
        match.setReady(blue1, true);
        assertEquals(Phase.COUNTDOWN, match.phase());
        run(match, 50);
        match.setReady(red2, false);
        assertEquals(Phase.BUILD, match.phase());
        assertTrue(match.teamReady(TeamColor.BLUE));
    }

    @Test
    void geriSayimdaCikanSayimiDurdurur() {
        Match match = build(3);
        for (UUID id : List.of(red1, red2, blue1, blue2)) {
            match.setReady(id, true);
        }
        match.setOnline(red1, false);
        assertEquals(Phase.COUNTDOWN, match.phase(), "takımın kalanı hazır");
        match.setOnline(red2, false);
        assertEquals(Phase.BUILD, match.phase());
    }

    @Test
    void bastanSonaTekCanliMac() {
        Match match = battle(0);
        assertTrue(match.fall(blue1, red1, null, false));
        assertFalse(match.canRespawn(blue1));
        assertFalse(match.fall(blue1, red1, null, false), "ölü yeniden ölmez");
        assertEquals(Phase.BATTLE, match.phase());
        assertTrue(match.fall(blue2, red1, null, false));
        assertEquals(Phase.ENDED, match.phase());
        assertEquals(TeamColor.RED, match.winner());
        assertEquals(2, match.player(red1).kills());
        List<MatchEvent> events = match.drainEvents();
        assertTrue(events.contains(new MatchEvent.TeamEliminated(TeamColor.BLUE)));
        assertEquals(new MatchEvent.Finished(TeamColor.RED), events.get(events.size() - 1));
    }

    @Test
    void haklarHarcaninceElenir() {
        Match match = battle(1);
        assertEquals(2, match.team(TeamColor.BLUE).lives());
        for (int i = 0; i < 2; i++) {
            match.fall(blue1, red1, null, false);
            assertTrue(match.respawn(blue1));
            assertEquals(100, match.player(blue1).protection());
        }
        match.fall(blue1, red1, null, false);
        assertFalse(match.respawn(blue1));
        assertEquals(Phase.BATTLE, match.phase());
        match.fall(blue2, null, null, false);
        assertEquals(Phase.ENDED, match.phase());
    }

    @Test
    void kimseKalmayincaBiriKendiligindenDoner() {
        Match match = battle(1);
        match.fall(blue1, red1, null, false);
        match.fall(blue2, red1, null, false);
        assertEquals(Phase.BATTLE, match.phase());
        run(match, 1199);
        assertEquals(0, match.aliveCount(TeamColor.BLUE));
        run(match, 1);
        assertEquals(1, match.aliveCount(TeamColor.BLUE));
        assertEquals(1, match.team(TeamColor.BLUE).lives());
    }

    @Test
    void cevrimdisiYasayanTakimiAyaktaTutar() {
        Match match = battle(0);
        match.setOnline(blue2, false);
        match.fall(blue1, red1, null, false);
        run(match, 5000);
        assertEquals(Phase.BATTLE, match.phase());
        assertFalse(match.team(TeamColor.BLUE).eliminated());
        match.setOnline(blue2, true);
        assertTrue(match.player(blue2).alive());
    }

    @Test
    void hasarKurallari() {
        Match match = battle(1);
        assertTrue(match.damageAllowed(blue1, red1));
        assertTrue(match.damageAllowed(blue1, null));
        assertTrue(match.damageAllowed(blue1, blue1));
        assertFalse(match.damageAllowed(blue1, blue2), "takım arkadaşı");
        match.fall(blue1, red1, null, false);
        assertFalse(match.damageAllowed(blue1, red1), "ölü");
        match.respawn(blue1);
        assertFalse(match.damageAllowed(blue1, red1), "korumalı");
        assertFalse(match.damageAllowed(red1, blue1), "korumalı vuramaz");
        run(match, 100);
        assertTrue(match.damageAllowed(blue1, red1));
        assertFalse(build(1).damageAllowed(blue1, red1), "yapım");
    }

    @Test
    void ayniAndaElenmeBerabere() {
        Match match = battle(0);
        match.stop();
        assertNull(match.winner());
        assertEquals(Phase.ENDED, match.phase());
    }

    @Test
    void yeniRauntAyniTakimlarla() {
        Match match = battle(0);
        match.fall(blue1, red1, null, false);
        match.fall(blue2, red1, null, false);
        assertTrue(match.nextRound());
        assertEquals(Phase.BUILD, match.phase());
        assertTrue(match.phase().wallStanding());
        assertEquals(2, match.round());
        assertEquals(2, match.aliveCount(TeamColor.BLUE));
        assertFalse(match.team(TeamColor.BLUE).eliminated());
        assertFalse(match.teamReady(TeamColor.RED));
    }

    @Test
    void takimSayisiDenetimi() {
        Roster roster = Roster.withDefaults();
        roster.join(red1, "k1", roster.byColor(TeamColor.RED));
        Match match = new Match(ArenaSettings.defaults(2), 0, 0, MatchOptions.defaults());
        match.setArenaReady(true);
        assertEquals(Match.StartProblem.NOT_ENOUGH_TEAMS, match.startBuild(roster, List.of(red1), false));
        assertEquals(Match.StartProblem.NONE, match.startBuild(roster, List.of(red1), true));
        assertTrue(match.practice());
    }

    @Test
    void kayitMaciAynenGeriGetirir() {
        Match match = battle(2);
        match.fall(blue1, red1, null, false);
        match.player(red1).setKitChest(20, 41, 30);
        match.setOnline(red2, false);
        GameState state = new GameState();
        state.setMatch(match);
        state.regions().add(new Region("eski", "minecraft:overworld", new Box(0, 0, 0, 5, 5, 5), TeamColor.RED));
        String json = StateFile.toJson(state);
        Match loaded = StateFile.fromJson(json).match();
        assertEquals(json, StateFile.toJson(StateFile.fromJson(json)));
        assertEquals(Phase.BATTLE, loaded.phase());
        assertFalse(loaded.player(blue1).alive());
        assertEquals(20, loaded.player(red1).kitChest()[0]);
        assertEquals(Zone.area(TeamColor.RED), loaded.zoneAt(32, 41, 0));
        loaded.tick();
        assertTrue(loaded.drainEvents().isEmpty());
        assertTrue(loaded.respawn(blue1));
        assertEquals(1, loaded.drainEvents().size());
    }

    @Test
    void oylamadaHerTakiminBirOyuVar() {
        Match match = build(3);
        match.drainEvents();
        Vote vote = match.openVote(Vote.Kind.ITEM, TeamColor.RED, "minecraft:mace", 100, List.of(TeamColor.RED, TeamColor.BLUE));
        assertNull(match.openVote(Vote.Kind.ITEM, TeamColor.BLUE, "minecraft:mace", 100, List.of(TeamColor.RED)), "aynı soru iki kez açılmaz");
        assertFalse(match.answerVote(vote.id(), TeamColor.RED, true), "soran takımın oyu sorulmaz");
        assertTrue(match.answerVote(vote.id(), TeamColor.BLUE, true));
        assertTrue(match.drainEvents().contains(new MatchEvent.VoteClosed(vote, true)));
        assertTrue(match.votes().isEmpty());
        Vote silent = match.openVote(Vote.Kind.RESTORE, TeamColor.RED, "x", 100, List.of(TeamColor.RED, TeamColor.BLUE));
        run(match, 100);
        assertTrue(match.drainEvents().contains(new MatchEvent.VoteClosed(silent, false)), "cevap gelmezse geçmez");
        Vote alone = match.openVote(Vote.Kind.RESTORE, TeamColor.RED, "y", 100, List.of(TeamColor.RED));
        assertTrue(match.drainEvents().contains(new MatchEvent.VoteClosed(alone, true)), "soracak takım yoksa hemen geçer");
    }

    @Test
    void kontroldeKalanTakimYapimaDonerOtekininOyuDurur() {
        Match match = build(3);
        for (UUID id : List.of(red1, red2, blue1, blue2)) {
            match.setReady(id, true);
        }
        match.clearReady(TeamColor.RED);
        assertEquals(Phase.BUILD, match.phase());
        assertTrue(match.teamReady(TeamColor.BLUE));
        assertFalse(match.teamReady(TeamColor.RED));
    }
}
