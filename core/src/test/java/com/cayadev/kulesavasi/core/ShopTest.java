package com.cayadev.kulesavasi.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cayadev.kulesavasi.core.shop.Deal;
import com.cayadev.kulesavasi.core.shop.Good;
import com.cayadev.kulesavasi.core.shop.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** 6. adım: atölye puanı, roller, gözetleme, ateşkes. */
class ShopTest {
    private static final List<TeamColor> COLORS = List.of(TeamColor.RED, TeamColor.BLUE, TeamColor.GREEN);

    private static UUID id(int team, int i) {
        return new UUID(team + 1, i);
    }

    private static Match battle(int teams, int size) {
        Roster roster = Roster.withDefaults();
        List<UUID> all = new ArrayList<>();
        for (int team = 0; team < teams; team++) {
            if (roster.byColor(COLORS.get(team)) == null) {
                roster.create("t" + team, COLORS.get(team));
            }
            for (int i = 1; i <= size; i++) {
                roster.join(id(team, i), "o" + team + i, roster.byColor(COLORS.get(team)));
                all.add(id(team, i));
            }
        }
        Match match = new Match(ArenaSettings.defaults(teams), 0, 0, MatchOptions.defaults());
        match.setArenaReady(true);
        match.startBuild(roster, all, false);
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

    private static int points(Match match, int team) {
        return match.team(COLORS.get(team)).points();
    }

    private static void give(Match match, int team, int points) {
        while (points(match, team) < points) {
            match.award(COLORS.get(team), 1);
        }
    }

    private static void kill(Match match, UUID victim, UUID by, boolean trap) {
        match.rules().downed = false;
        match.fall(victim, by, TeamColor.RED, trap);
    }

    @Test
    void puanTablosuVeGerideOlanaYarimKatFazla() {
        Match match = battle(2, 2);
        int before = points(match, 0);
        kill(match, id(1, 1), id(0, 1), false);
        assertEquals(10, points(match, 0) - before);
        // Mavi bir hak harcar ve geride kalır.
        match.respawn(id(1, 1));
        assertTrue(match.behind(TeamColor.BLUE));
        assertEquals(15, match.award(TeamColor.BLUE, 10));
        // Aynı kişiyi iki dakika içinde yeniden öldürmek puan vermez.
        run(match, 400);
        before = points(match, 0);
        kill(match, id(1, 1), id(0, 1), false);
        assertEquals(before, points(match, 0));
    }

    @Test
    void tuzaklaDusurmeSekizOlunceOnaTamamlanir() {
        Match match = battle(2, 3);
        int before = points(match, 0);
        match.fall(id(1, 1), null, TeamColor.RED, true);
        assertEquals(8, points(match, 0) - before);
        match.giveUp(id(1, 1));
        assertEquals(10, points(match, 0) - before);
    }

    @Test
    void pazarlikKurallari() {
        Match match = battle(2, 2);
        UUID buyer = id(0, 1);
        assertEquals(Deal.POOR, match.buy(buyer, Good.LIFE).equals(Deal.NOT_YET) ? Deal.POOR : match.offer(buyer, Good.LIFE));
        give(match, 0, 200);
        assertEquals(Deal.NOT_YET, match.offer(buyer, Good.LIFE));
        assertEquals(Deal.DONE, match.buy(buyer, Good.CANNON));
        assertEquals(Deal.SOLD_OUT, match.buy(buyer, Good.CANNON));
        assertEquals(Deal.DONE, match.buy(buyer, Good.SHELL));
        int before = points(match, 0);
        assertEquals(Deal.DONE, match.buy(buyer, Good.CLIP));
        assertEquals(3, before - points(match, 0));
        assertEquals(Deal.DONE, match.upgrade(buyer, Path.ATTACK));
        assertEquals(Deal.OTHER_PATH, match.upgrade(buyer, Path.CASTLE));
        assertEquals(2, match.price(TeamColor.RED, Good.CLIP));
        // Havuz yarının altına inince bir kez hak alınır.
        while (match.team(TeamColor.RED).lives() * 2 >= match.team(TeamColor.RED).cap()) {
            match.team(TeamColor.RED).lives--;
        }
        give(match, 0, 200);
        int lives = match.team(TeamColor.RED).lives();
        assertEquals(Deal.DONE, match.buy(buyer, Good.LIFE));
        assertEquals(lives + 1, match.team(TeamColor.RED).lives());
        assertEquals(Deal.SOLD_OUT, match.offer(buyer, Good.LIFE));
        match.stop();
        assertTrue(match.nextRound());
        assertEquals(30, points(match, 0));
        assertFalse(match.team(TeamColor.RED).bought(Good.LIFE));
    }

    @Test
    void rollerSureleriKisaltir() {
        Match match = battle(2, 2);
        assertEquals(100, match.helpTime(id(0, 1), false));
        match.stop();
        match.nextRound();
        assertTrue(match.chooseRole(id(0, 1), Role.RESCUER));
        assertFalse(match.chooseRole(id(0, 2), Role.RESCUER));
        assertTrue(match.chooseRole(id(0, 2), Role.ENGINEER));
        assertEquals(60, match.helpTime(id(0, 1), true));
        assertEquals(200, match.fixTime(id(0, 2)));
        match.player(id(0, 2)).addQuickRevive();
        assertEquals(40, match.helpTime(id(0, 2), false));
        assertEquals(100, match.helpTime(id(0, 2), true));
    }

    @Test
    void gozetlemeNoktasiTutulur() {
        Match match = battle(2, 1);
        for (int i = 0; i < 1199; i++) {
            match.holdWatch(Set.of(TeamColor.BLUE));
        }
        match.holdWatch(Set.of(TeamColor.BLUE, TeamColor.RED));
        assertEquals(1199, match.watchWork());
        for (int i = 0; i < 1201; i++) {
            match.holdWatch(Set.of(TeamColor.BLUE));
        }
        assertEquals(TeamColor.BLUE, match.watchOwner());
        match.drainEvents();
        run(match, 6000);
        assertTrue(match.drainEvents().contains(new MatchEvent.WatchReveal(TeamColor.BLUE)));
    }

    @Test
    void ateskesHasariVeSureleriDurdurur() {
        Match match = battle(3, 2);
        run(match, 400);
        List<TeamColor> pair = List.of(TeamColor.RED, TeamColor.BLUE);
        assertTrue(match.damageAllowed(id(1, 1), id(0, 1)));
        match.fall(id(1, 2), id(0, 1), TeamColor.RED, false);
        int left = match.player(id(1, 2)).left();
        assertTrue(match.startTruce(pair));
        assertFalse(match.damageAllowed(id(1, 1), id(0, 1)));
        assertTrue(match.damageAllowed(id(1, 1), id(2, 1)));
        assertFalse(match.allAtPeace());
        run(match, 200);
        assertEquals(left, match.player(id(1, 2)).left());
        match.attend(id(1, 2), null, 100, id(0, 1), false);
        assertEquals(0, match.player(id(1, 2)).enemyTicks());
        assertTrue(match.endTruce(TeamColor.RED));
        run(match, 600);
        assertTrue(match.damageAllowed(id(1, 1), id(0, 1)));
        // İkili ateşkes raunt başına bir kez, herkesinki sınırsız.
        assertFalse(match.startTruce(pair));
        assertTrue(match.startTruce(COLORS));
        assertTrue(match.allAtPeace());
    }
}
