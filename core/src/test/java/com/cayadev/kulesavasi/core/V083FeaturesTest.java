package com.cayadev.kulesavasi.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class V083FeaturesTest {
    private final UUID red1 = new UUID(0, 1);
    private final UUID red2 = new UUID(0, 2);
    private final UUID blue1 = new UUID(0, 3);
    private final UUID blue2 = new UUID(0, 4);

    private static Match lobby(int teams) {
        Match match = new Match(ArenaSettings.defaults(teams), 0, 0, MatchOptions.defaults());
        match.setArenaReady(true);
        return match;
    }

    // --- Çevrimdışı oyuncuyu takımdan çıkarma

    @Test
    void cevrimdisiUyeAdiylaBulunurVeCikarilir() {
        Roster roster = Roster.withDefaults();
        roster.join(red1, "Cagan", roster.byColor(TeamColor.RED));
        roster.join(blue1, "Arkadas", roster.byColor(TeamColor.BLUE));
        assertEquals(red1, roster.memberId("cagan"));
        assertEquals(red1, roster.memberId(" CAGAN "));
        assertEquals(blue1, roster.memberId(blue1.toString()));
        assertNull(roster.memberId("yok"));
        assertEquals(List.of("Cagan", "Arkadas"), roster.memberNames());

        Team left = roster.leave(roster.memberId("arkadas"));
        assertEquals(TeamColor.BLUE, left.color());
        assertNull(roster.teamOf(blue1));
        assertEquals(TeamColor.RED, roster.teamOf(red1).color());
        assertEquals(List.of("Cagan"), roster.memberNames());
    }

    // --- Parçalı yapım

    @Test
    void tekKayitliTakimlaGercekYapimBaslar() {
        Roster roster = Roster.withDefaults();
        roster.join(red1, "k1", roster.byColor(TeamColor.RED));
        Match match = lobby(2);
        assertEquals(Match.StartProblem.NONE, match.startBuild(roster, List.of(red1), false, true));
        assertEquals(Phase.BUILD, match.phase());
        assertFalse(match.practice());
        assertEquals(2, match.teams().size());
        assertNotNull(match.team(TeamColor.BLUE));
        assertNotNull(match.player(red1));
        assertTrue(match.members(TeamColor.BLUE).isEmpty());
    }

    @Test
    void kimseTakimdaDegilkenDeGercekYapimBaslar() {
        Roster roster = Roster.withDefaults();
        Match match = lobby(2);
        assertEquals(Match.StartProblem.NONE, match.startBuild(roster, List.of(red1), false, true));
        assertFalse(match.practice());
        assertEquals(2, match.teams().size());
        // Sonradan gelen oyuncu yapım sürerken takıma katılır.
        PlayerState joined = match.addPlayer(blue1, "m1", TeamColor.BLUE, true);
        assertNotNull(joined);
        assertEquals(TeamColor.BLUE, match.player(blue1).team());
        assertNotNull(match.addPlayer(red1, "k1", TeamColor.RED, true));
    }

    @Test
    void dortTakimliArenadaButunTakimlarHazirOlur() {
        Roster roster = Roster.withDefaults();
        roster.ensureTeams(4);
        roster.join(blue1, "m1", roster.byColor(TeamColor.BLUE));
        Match match = lobby(4);
        assertEquals(Match.StartProblem.NONE, match.startBuild(roster, List.of(), false, true));
        assertEquals(4, match.teams().size());
        assertFalse(match.practice());
        for (TeamState team : match.teams()) {
            assertEquals(team.color(), match.layout().owner(team.slot()));
        }
    }

    @Test
    void ikiKayitliTakimdaCevrimdisiUyelerMacIcindeKalir() {
        Roster roster = Roster.withDefaults();
        roster.join(red1, "k1", roster.byColor(TeamColor.RED));
        roster.join(blue1, "m1", roster.byColor(TeamColor.BLUE));
        roster.join(blue2, "m2", roster.byColor(TeamColor.BLUE));
        Match match = lobby(2);
        // Yalnız k1 çevrimiçi.
        assertEquals(Match.StartProblem.NONE, match.startBuild(roster, List.of(red1), false, true));
        assertFalse(match.practice());
        assertEquals(2, match.teams().size());
        assertTrue(match.player(red1).online());
        assertFalse(match.player(blue1).online());
        assertFalse(match.player(blue2).online());
        match.setOnline(blue1, true);
        assertTrue(match.player(blue1).online());
    }

    @Test
    void tekBasinaDeneHalaDenemeOlur() {
        Roster roster = Roster.withDefaults();
        roster.join(red1, "k1", roster.byColor(TeamColor.RED));
        Match match = lobby(2);
        assertEquals(Match.StartProblem.NONE, match.startBuild(roster, List.of(red1), true, true));
        assertTrue(match.practice());
        assertEquals(1, match.teams().size());
    }

    @Test
    void eskiCagriTekTakimiReddeder() {
        Roster roster = Roster.withDefaults();
        roster.join(red1, "k1", roster.byColor(TeamColor.RED));
        Match match = lobby(2);
        assertEquals(Match.StartProblem.NOT_ENOUGH_TEAMS, match.startBuild(roster, List.of(red1), false));
    }

    @Test
    void rakipGelmedenSavasBaslamazAmaCokmez() {
        Roster roster = Roster.withDefaults();
        roster.join(red1, "k1", roster.byColor(TeamColor.RED));
        Match match = lobby(2);
        assertEquals(Match.StartProblem.NONE, match.startBuild(roster, List.of(red1), false, true));
        assertTrue(match.setReady(red1, true));
        // Mavi takımda kimse yok: geri sayım başlamaz, yapım sürer.
        assertEquals(Phase.BUILD, match.phase());
        for (int i = 0; i < 200; i++) {
            match.tick();
        }
        assertEquals(Phase.BUILD, match.phase());

        // Arkadaş sonradan gelir, katılır ve hazır olur.
        assertNotNull(match.addPlayer(blue1, "m1", TeamColor.BLUE, true));
        assertTrue(match.setReady(blue1, true));
        assertEquals(Phase.COUNTDOWN, match.phase());
        for (int i = 0; i < 20 * 60 * 30 && match.phase() != Phase.BATTLE; i++) {
            match.setWallDown(true);
            match.tick();
        }
        assertEquals(Phase.BATTLE, match.phase());
        assertNull(match.winner());
    }

    @Test
    void yapimdaCikarilanCevrimdisiUye() {
        Roster roster = Roster.withDefaults();
        roster.join(red1, "k1", roster.byColor(TeamColor.RED));
        roster.join(red2, "k2", roster.byColor(TeamColor.RED));
        roster.join(blue1, "m1", roster.byColor(TeamColor.BLUE));
        Match match = lobby(2);
        assertEquals(Match.StartProblem.NONE, match.startBuild(roster, List.of(red1), false, true));
        assertTrue(match.removePlayer(red2));
        roster.leave(red2);
        assertNull(match.player(red2));
        assertNull(roster.teamOf(red2));
    }

    // --- Yapım ve tamirde harita dışında deneme

    @Test
    void yapimVeTamirdeHaritaDisindaDenemeSerbestSavastaYasak() {
        Actor red = Actor.player(TeamColor.RED, true);
        for (ActionType action : List.of(ActionType.PLACE, ActionType.BREAK, ActionType.INTERACT)) {
            assertEquals(Reason.ALLOWED, RuleEngine.checkArena(Phase.BUILD, 1, red, action, Zone.OUTSIDE), action.name());
            assertEquals(Reason.ALLOWED, RuleEngine.checkArena(Phase.BUILD, 2, red, action, Zone.OUTSIDE), action.name());
            assertEquals(Reason.OUTSIDE_ARENA, RuleEngine.checkArena(Phase.BATTLE, 1, red, action, Zone.OUTSIDE), action.name());
            assertEquals(Reason.OUTSIDE_ARENA, RuleEngine.checkArena(Phase.OPENING, 1, red, action, Zone.OUTSIDE), action.name());
            assertEquals(Reason.OUTSIDE_ARENA, RuleEngine.checkArena(Phase.ENDED, 1, red, action, Zone.OUTSIDE), action.name());
        }
        assertEquals(Reason.ALLOWED, RuleEngine.checkArena(Phase.BUILD, 1, Actor.machine(TeamColor.RED), ActionType.CHANGE, Zone.OUTSIDE));
        assertEquals(Reason.ALLOWED, RuleEngine.checkArena(Phase.BUILD, 2, Actor.explosion(TeamColor.RED), ActionType.BREAK, Zone.OUTSIDE));
        assertEquals(Reason.OUTSIDE_ARENA, RuleEngine.checkArena(Phase.BATTLE, 1, Actor.machine(TeamColor.RED), ActionType.CHANGE, Zone.OUTSIDE));
        // Arena duvarı, orta duvar ve rakip alan yapımda korunmaya devam eder.
        assertEquals(Reason.OUTER_WALL, RuleEngine.checkArena(Phase.BUILD, 1, red, ActionType.BREAK, Zone.OUTER_WALL));
        assertEquals(Reason.MIDDLE_WALL, RuleEngine.checkArena(Phase.BUILD, 1, red, ActionType.BREAK, Zone.MIDDLE_WALL));
        assertEquals(Reason.ENEMY_AREA, RuleEngine.checkArena(Phase.BUILD, 1, red, ActionType.PLACE, Zone.area(TeamColor.BLUE)));
        assertEquals(Reason.TOO_HIGH, RuleEngine.checkArena(Phase.BUILD, 1, red, ActionType.PLACE, Zone.ABOVE));
    }

    @Test
    void yapimdaDisariInenGeriGonderilmezSavastaGonderilir() {
        ArenaLayout layout = new ArenaLayout(ArenaSettings.defaults(2), 0, 0, List.of(TeamColor.RED, TeamColor.BLUE));
        int outX = layout.inner().maxX() + 12;
        int outZ = layout.inner().centerZ();
        int groundY = layout.groundY();
        assertTrue(RuleEngine.isOutsideMap(layout, outX, groundY + 1, outZ));
        assertFalse(RuleEngine.shouldReturnOutsidePlayer(Phase.BUILD, layout, outX, groundY + 1.0, outZ, true));
        assertFalse(RuleEngine.shouldReturnOutsidePlayer(Phase.BUILD, layout, outX, groundY - 3.0, outZ, false));
        assertTrue(RuleEngine.shouldReturnOutsidePlayer(Phase.BATTLE, layout, outX, groundY + 1.0, outZ, true));
        assertTrue(RuleEngine.shouldReturnOutsidePlayer(Phase.OPENING, layout, outX, groundY + 1.0, outZ, true));
    }

    // --- Onarım kiti

    @Test
    void onarimKitiYapimdaEldeTutulurSandigaYeniDepolanamaz() {
        assertTrue(RepairKitRules.mayHoldInBuild(Phase.BUILD));
        assertTrue(RepairKitRules.mayHoldInBuild(Phase.COUNTDOWN));
        // Yaratıcıdan/yapımdan alınan işaretsiz kit sandığa yeni konamaz.
        assertTrue(RepairKitRules.blocksContainerInsert(Phase.BUILD, false));
        assertTrue(RepairKitRules.blocksContainerInsert(Phase.COUNTDOWN, false));
        // Sandıkta zaten duran kitler silinmez.
        assertFalse(RepairKitRules.removesStoredContainerKits());
    }

    @Test
    void savastaAlinanOnarimKitiKorunurYapimKitiSavasBasindaAlinir() {
        // Savaşta atölyeden alınan (ks_war_kit) kit sandığa konabilir ve savaş başında alınmaz.
        assertFalse(RepairKitRules.blocksContainerInsert(Phase.BUILD, true));
        assertFalse(RepairKitRules.stripAtBattleStart(true));
        // Yapımda alınan işaretsiz kit savaş başında alınır.
        assertTrue(RepairKitRules.stripAtBattleStart(false));
        // Savaşta sandık kısıtı yok.
        assertFalse(RepairKitRules.blocksContainerInsert(Phase.BATTLE, false));
    }
}
