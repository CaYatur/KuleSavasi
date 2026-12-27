package com.cayadev.kulesavasi.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** 3. adım: havuz, yere düşme, esir, künye, sancak, durdurma, rauntlar. */
class LongBattleTest {
    private static final TeamColor RED = TeamColor.RED;
    private static final TeamColor BLUE = TeamColor.BLUE;

    private static UUID red(int i) {
        return new UUID(1, i);
    }

    private static UUID blue(int i) {
        return new UUID(2, i);
    }

    private static Match battle(int reds, int blues) {
        Roster roster = Roster.withDefaults();
        List<UUID> all = new ArrayList<>();
        for (int i = 1; i <= reds; i++) {
            roster.join(red(i), "k" + i, roster.byColor(RED));
            all.add(red(i));
        }
        for (int i = 1; i <= blues; i++) {
            roster.join(blue(i), "m" + i, roster.byColor(BLUE));
            all.add(blue(i));
        }
        Match match = new Match(ArenaSettings.defaults(2), 0, 0, new MatchOptions(200, 100, 3, 100, 60, 1200, false));
        match.setArenaReady(true);
        match.startBuild(roster, all, false);
        match.team(RED).setPost(PostKind.DUNGEON, new int[] {30, 41, 30});
        match.team(BLUE).setPost(PostKind.DUNGEON, new int[] {-30, 41, 30});
        start(match);
        return match;
    }

    private static void start(Match match) {
        match.players().forEach(player -> match.setReady(player.id(), true));
        match.setWallDown(true);
        run(match, 400);
        assertEquals(Phase.BATTLE, match.phase());
        match.drainEvents();
    }

    private static void run(Match match, int ticks) {
        for (int i = 0; i < ticks; i++) {
            match.tick();
        }
    }

    private static void attend(Match match, UUID id, UUID friend, UUID enemy, boolean capture, int ticks) {
        for (int i = 0; i < ticks; i++) {
            match.attend(id, friend, match.rules().reviveTime, enemy, capture);
        }
    }

    private static PlayerState.Status status(Match match, UUID id) {
        return match.player(id).status();
    }

    @Test
    void ikiTakimAyniHavuzlaBaslarVeTavaniAsmaz() {
        Match match = battle(3, 2);
        assertEquals(9, match.team(RED).lives());
        assertEquals(9, match.team(BLUE).lives());
        match.fall(blue(1), red(1), null, false);
        run(match, 600);
        assertEquals(PlayerState.Status.DEAD, status(match, blue(1)));
        assertEquals(9, match.team(RED).lives(), "tavan");
    }

    @Test
    void gerideOlanIkiHakAlirVeTekrarOldurmeSayilmaz() {
        Match match = battle(2, 2);
        // Kırmızı üç hak harcar
        for (int i = 0; i < 3; i++) {
            match.fall(red(1), null, null, false);
            match.giveUp(red(1));
            run(match, 200);
        }
        assertEquals(3, match.team(RED).lives());
        assertTrue(match.behind(RED));
        match.fall(blue(1), red(2), null, false);
        run(match, 600);
        assertEquals(5, match.team(RED).lives(), "gerideki takım iki hak alır");
        match.respawn(blue(1));
        run(match, 200);
        match.fall(blue(1), red(2), null, false);
        run(match, 600);
        assertEquals(PlayerState.Status.DEAD, status(match, blue(1)));
        assertEquals(5, match.team(RED).lives(), "2 dakika içinde aynı kişi");
        match.respawn(blue(1));
        run(match, 2400);
        match.fall(blue(1), red(2), null, false);
        run(match, 600);
        assertTrue(match.team(RED).lives() > 5);
    }

    @Test
    void kaldirilincaHakHarcanmazIkinciDususOlumdur() {
        Match match = battle(2, 2);
        match.fall(blue(1), red(1), null, false);
        assertEquals(PlayerState.Status.DOWNED, status(match, blue(1)));
        assertFalse(match.damageAllowed(blue(1), null), "yerde hasar almaz");
        assertFalse(match.damageAllowed(red(1), blue(1)), "yerdeki vuramaz");
        attend(match, blue(1), blue(2), null, false, 99);
        assertEquals(PlayerState.Status.DOWNED, status(match, blue(1)));
        attend(match, blue(1), blue(2), null, false, 1);
        assertEquals(PlayerState.Status.ALIVE, status(match, blue(1)));
        assertTrue(match.player(blue(1)).fireProof());
        assertEquals(6, match.team(BLUE).lives());
        assertEquals(6, match.team(RED).lives());
        match.fall(blue(1), red(1), null, false);
        assertEquals(PlayerState.Status.DEAD, status(match, blue(1)));
        assertEquals(1, match.player(blue(2)).stat(Stat.REVIVES));
    }

    @Test
    void yanindakiGidinceIlerlemeSifirlanirVeArkadasBitirmeyiOnler() {
        Match match = battle(2, 2);
        match.fall(blue(1), red(1), null, false);
        attend(match, blue(1), blue(2), null, false, 60);
        attend(match, blue(1), null, null, false, 1);
        assertEquals(0, match.player(blue(1)).helpTicks());
        attend(match, blue(1), null, red(1), false, 99);
        assertEquals(PlayerState.Status.DOWNED, status(match, blue(1)));
        attend(match, blue(1), blue(2), red(1), false, 1);
        assertEquals(0, match.player(blue(1)).enemyTicks());
        attend(match, blue(1), null, red(1), false, 100);
        assertEquals(PlayerState.Status.DEAD, status(match, blue(1)));
        assertEquals(1, match.player(red(1)).kills());
    }

    @Test
    void tuzaktaUcDakikaKalirVeOdulAlanSahibineGider() {
        Match match = battle(2, 2);
        match.fall(red(1), blue(1), null, false);
        match.giveUp(red(1));
        match.fall(blue(1), null, RED, true);
        assertTrue(match.player(blue(1)).trapped());
        run(match, 3599);
        assertEquals(PlayerState.Status.DOWNED, status(match, blue(1)));
        int lives = match.team(RED).lives();
        run(match, 1);
        assertEquals(PlayerState.Status.DEAD, status(match, blue(1)));
        assertTrue(match.team(RED).lives() > lives);
        // Kendi tuzağında ölmek kimseye hak vermez
        lives = match.team(BLUE).lives();
        match.fall(red(2), null, RED, true);
        assertFalse(match.player(red(2)).trapped());
        run(match, 600);
        assertEquals(PlayerState.Status.DEAD, status(match, red(2)));
        assertEquals(lives, match.team(BLUE).lives());
    }

    @Test
    void tekKisilikTakimYereDusmez() {
        Match match = battle(2, 1);
        match.fall(blue(1), red(1), null, true);
        assertEquals(PlayerState.Status.DEAD, status(match, blue(1)));
    }

    @Test
    void cevrimdisiykenSureDurur() {
        Match match = battle(2, 2);
        match.fall(blue(1), red(1), null, false);
        run(match, 100);
        match.setOnline(blue(1), false);
        run(match, 5000);
        assertEquals(500, match.player(blue(1)).left());
        match.setOnline(blue(1), true);
        run(match, 499);
        assertEquals(PlayerState.Status.DOWNED, status(match, blue(1)));
        run(match, 1);
        assertEquals(PlayerState.Status.DEAD, status(match, blue(1)));
    }

    @Test
    void esirTasinirKurtarilirVeyaOlur() {
        Match match = battle(2, 2);
        match.fall(blue(1), red(1), null, false);
        run(match, 100);
        attend(match, blue(1), null, red(1), true, 100);
        assertEquals(PlayerState.Status.CARRIED, status(match, blue(1)));
        assertEquals(match.player(blue(1)), match.carriedBy(red(1)));
        run(match, 1000);
        assertEquals(500, match.player(blue(1)).left(), "taşınırken süre durur");
        match.setOnline(red(1), false);
        assertEquals(PlayerState.Status.DOWNED, status(match, blue(1)), "taşıyan çıkınca bırakılır");
        match.setOnline(red(1), true);
        attend(match, blue(1), null, red(1), true, 100);
        assertTrue(match.imprison(blue(1)));
        assertEquals(PlayerState.Status.CAPTIVE, status(match, blue(1)));
        attend(match, blue(1), blue(2), null, false, 100);
        assertEquals(PlayerState.Status.ALIVE, status(match, blue(1)));
        assertEquals(6, match.team(BLUE).lives(), "kurtarılınca hak harcanmaz");
        // İkinci esirlik süre dolunca ölümdür, hak zindanın sahibine gider
        match.fall(blue(2), red(2), null, false);
        attend(match, blue(2), null, red(2), true, 100);
        match.imprison(blue(2));
        match.fall(red(1), null, null, false);
        match.giveUp(red(1));
        int lives = match.team(RED).lives();
        run(match, 6000);
        assertEquals(PlayerState.Status.DEAD, status(match, blue(2)));
        assertTrue(match.team(RED).lives() > lives);
    }

    @Test
    void esirYasayanSayilmaz() {
        Match match = battle(2, 2);
        while (match.team(BLUE).lives() > 0) {
            match.fall(blue(1), null, null, false);
            if (match.player(blue(1)).dead()) {
                match.respawn(blue(1));
            } else {
                match.giveUp(blue(1));
            }
        }
        match.fall(blue(1), red(1), null, false);
        assertEquals(PlayerState.Status.DOWNED, status(match, blue(1)), "ayakta arkadaşı var");
        attend(match, blue(1), null, red(1), true, 100);
        match.imprison(blue(1));
        assertEquals(Phase.BATTLE, match.phase());
        match.fall(blue(2), red(1), null, false);
        assertEquals(Phase.ENDED, match.phase());
        assertEquals(RED, match.winner());
        assertEquals(1, match.team(RED).wins());
    }

    @Test
    void kimseAyaktaDegilkenBiriKendiligindenCanlanir() {
        Match match = battle(2, 2);
        match.rules().downed = false;
        match.fall(blue(1), red(1), null, false);
        match.fall(blue(2), red(1), null, false);
        run(match, 1199);
        assertEquals(0, match.aliveCount(BLUE));
        run(match, 1);
        assertEquals(1, match.aliveCount(BLUE));
    }

    @Test
    void sonDirenisBirKezCalisir() {
        Match match = battle(2, 2);
        match.rules().downed = false;
        while (match.team(BLUE).lives() > 0) {
            match.fall(blue(1), null, null, false);
            match.respawn(blue(1));
        }
        run(match, 1);
        assertEquals(0, match.player(blue(1)).lastStand());
        match.fall(blue(2), null, null, false);
        run(match, 1);
        assertTrue(match.player(blue(1)).lastStand() > 0);
        match.drainEvents();
        run(match, 1300);
        assertEquals(0, match.player(blue(1)).lastStand());
        assertTrue(match.drainEvents().stream().noneMatch(event -> event instanceof MatchEvent.LastStand));
    }

    @Test
    void kunyeUsseGoturulunceBedavaCanlanir() {
        Match match = battle(2, 2);
        match.rules().downed = false;
        match.fall(blue(1), red(1), null, false);
        Relic tag = match.relics().stream().filter(relic -> relic.kind() == Relic.Kind.TAG).findFirst().orElseThrow();
        assertFalse(match.touch(red(1), tag), "rakip künyeyi alamaz");
        assertTrue(match.touch(blue(2), tag));
        match.deliver(blue(2));
        assertEquals(PlayerState.Status.ALIVE, status(match, blue(1)));
        assertEquals(6, match.team(BLUE).lives());
        assertTrue(match.relics().stream().noneMatch(relic -> relic.kind() == Relic.Kind.TAG));
        run(match, 200);
        match.fall(blue(1), red(1), null, false);
        run(match, 2400);
        assertTrue(match.relics().stream().noneMatch(relic -> relic.kind() == Relic.Kind.TAG), "2 dakikada kaybolur");
    }

    @Test
    void sancakHakKazandirirVeDoner() {
        Match match = battle(2, 2);
        match.fall(red(1), null, null, false);
        match.giveUp(red(1));
        match.fall(red(2), null, null, false);
        match.giveUp(red(2));
        assertEquals(4, match.team(RED).lives());
        Relic banner = match.banner(BLUE);
        assertFalse(match.touch(blue(1), banner), "kendi sancağı yerinden alınmaz");
        assertTrue(match.touch(red(1), banner));
        match.dropRelics(red(1), 1, 41, 1);
        assertEquals(Relic.State.DROPPED, banner.state());
        assertTrue(match.touch(blue(1), banner));
        assertEquals(Relic.State.HOME, banner.state(), "sahibi dokununca yerine döner");
        match.touch(red(1), banner);
        match.deliver(red(1));
        assertEquals(6, match.team(RED).lives());
        assertEquals(Relic.State.AWAY, banner.state());
        run(match, 12000);
        assertEquals(Relic.State.HOME, banner.state());
    }

    @Test
    void hareketHedefiTekBasinaTutanaVerir() {
        Match match = battle(2, 2);
        match.fall(red(1), null, null, false);
        match.giveUp(red(1));
        run(match, 12000);
        assertTrue(match.idleOpen());
        for (int i = 0; i < 500; i++) {
            match.holdIdle(Set.of(RED));
        }
        match.holdIdle(Set.of(RED, BLUE));
        assertEquals(500, match.idleTicks());
        for (int i = 0; i <= 600; i++) {
            match.holdIdle(Set.of(RED));
        }
        assertEquals(RED, match.objectiveOwner());
        assertEquals(6, match.team(RED).lives());
        // Sahibi içindeyken yeniden ele geçirme sayacı artmaz; rakip gelip ele geçirebilir.
        match.holdIdle(Set.of(RED));
        assertEquals(0, match.idleTicks());
        match.holdIdle(Set.of(BLUE));
        assertEquals(BLUE, match.idleHolder());
    }

    @Test
    void durdurmadaButunSurelerDonar() {
        Match match = battle(2, 2);
        match.fall(blue(1), red(1), null, false);
        run(match, 100);
        assertTrue(match.pause());
        long clock = match.clock();
        run(match, 5000);
        assertEquals(clock, match.clock());
        assertEquals(500, match.player(blue(1)).left());
        assertFalse(match.damageAllowed(blue(2), red(1)));
        match.setResumeReady(RED, true);
        assertEquals(-1, match.resumeLeft());
        match.setResumeReady(BLUE, true);
        assertTrue(match.resumeLeft() > 0);
        match.setResumeReady(BLUE, false);
        assertEquals(-1, match.resumeLeft());
        match.setResumeReady(BLUE, true);
        run(match, 101);
        assertFalse(match.paused());
        run(match, 500);
        assertEquals(PlayerState.Status.DEAD, status(match, blue(1)));
    }

    @Test
    void ucRauntElleMudahalesizBiter() {
        Match match = battle(2, 2);
        match.rules().rounds = 3;
        for (int round = 1; round <= 3; round++) {
            assertEquals(round, match.round());
            assertEquals(6, match.team(BLUE).lives());
            TeamColor loser = round == 2 ? RED : BLUE;
            UUID victim = loser == RED ? red(1) : blue(1);
            UUID other = loser == RED ? red(2) : blue(2);
            for (int i = 0; i < 100 && match.phase() == Phase.BATTLE; i++) {
                match.fall(victim, null, null, false);
                match.fall(other, null, null, false);
                match.giveUp(victim);
                match.giveUp(other);
                match.respawn(victim);
                match.respawn(other);
            }
            assertEquals(Phase.ENDED, match.phase());
            assertEquals(round == 3, match.finalRound());
            run(match, 500);
            if (round < 3) {
                assertEquals(Phase.BUILD, match.phase());
                match.setWallDown(false);
                start(match);
            }
        }
        assertEquals(Phase.ENDED, match.phase(), "son raunttan sonra beklenir");
        assertEquals(2, match.team(RED).wins());
        assertEquals(1, match.team(BLUE).wins());
    }

    @Test
    void cekilmisSayilanTakimElenir() {
        Match match = battle(2, 2);
        match.setOnline(blue(1), false);
        match.setOnline(blue(2), false);
        assertEquals(Phase.BATTLE, match.phase());
        assertTrue(match.withdraw(BLUE));
        assertEquals(Phase.ENDED, match.phase());
        assertEquals(RED, match.winner());
    }

    @Test
    void eskiKayittakiMacYeniSayilarlaSurer() {
        Match match = battle(2, 2);
        String json = StateFile.toJson(stateWith(match)).replaceAll("(?s)\"rules\": \\{.*?\\},", "").replaceAll("(?s)\"relics\": \\[.*?\\],", "");
        Match old = StateFile.fromJson(json).match();
        assertEquals(600, old.rules().downTime);
        assertTrue(old.relics().isEmpty());
        old.players().forEach(player -> old.setOnline(player.id(), true));
        old.fall(blue(1), red(1), null, false);
        assertEquals(PlayerState.Status.DOWNED, status(old, blue(1)));
        run(old, 10);
        assertNull(old.banner(RED));
    }

    private static GameState stateWith(Match match) {
        GameState state = new GameState();
        state.setMatch(match);
        return state;
    }
}
