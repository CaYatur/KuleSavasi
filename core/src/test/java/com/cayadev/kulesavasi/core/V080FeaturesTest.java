package com.cayadev.kulesavasi.core;

import static org.junit.jupiter.api.Assertions.*;

import com.cayadev.kulesavasi.core.shop.Good;
import com.cayadev.kulesavasi.core.trap.Part;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

final class V080FeaturesTest {
    @Test
    void ucIlaSekizTakimOtomatikOlusur() {
        Roster roster = Roster.withDefaults();
        roster.ensureTeams(6);
        assertEquals(6, roster.teams().size());
        assertNotNull(roster.byColor(TeamColor.RED));
        assertNotNull(roster.byColor(TeamColor.BLUE));
        assertNotNull(roster.byColor(TeamColor.GREEN));
        assertNotNull(roster.byColor(TeamColor.YELLOW));
        assertNotNull(roster.byColor(TeamColor.PURPLE));
        assertNotNull(roster.byColor(TeamColor.AQUA));
        roster.ensureTeams(8);
        assertEquals(8, roster.teams().size());
        assertNotNull(roster.byColor(TeamColor.GOLD));
        assertNotNull(roster.byColor(TeamColor.GRAY));
    }

    @Test
    void iksirlerVarsayilanYasakVeAcilabilir() {
        BanList bans = new BanList();
        assertTrue(bans.banned(BanGroup.POTIONS));
        assertTrue(bans.banned("minecraft:potion"));
        assertTrue(bans.banned("minecraft:splash_potion"));
        assertTrue(bans.banned("minecraft:lingering_potion"));
        bans.set(BanGroup.POTIONS, false);
        assertFalse(bans.banned("minecraft:potion"));
    }

    @Test
    void ortaSerit31VeZeminMerkezCizgisiVeYanKanatlar() {
        ArenaSettings settings = ArenaSettings.defaults(2);
        assertEquals(31, settings.strip());
        ArenaLayout layout = new ArenaLayout(settings, 0, 0, List.of(TeamColor.RED, TeamColor.BLUE));
        int midX = (layout.totalBounds().minX() + layout.totalBounds().maxX()) / 2;
        int midZ = (layout.totalBounds().minZ() + layout.totalBounds().maxZ()) / 2;
        assertEquals(ZoneType.CENTER_LINE, layout.zoneAt(midX, layout.groundY(), midZ, false).type());
        assertNotEquals(ZoneType.CENTER_LINE, layout.zoneAt(midX, layout.groundY() + 1, midZ, false).type());
        Box objWing = layout.objectiveWing();
        Box watchWing = layout.watchWing();
        assertTrue(objWing.sizeX() >= 11 && objWing.sizeZ() >= 11);
        assertTrue(watchWing.sizeX() >= 11 && watchWing.sizeZ() >= 11);
        assertEquals(ZoneType.STRIP, layout.zoneAt((objWing.minX() + objWing.maxX()) / 2, layout.groundY() + 1, (objWing.minZ() + objWing.maxZ()) / 2, false).type());
        assertEquals(ZoneType.STRIP, layout.zoneAt((watchWing.minX() + watchWing.maxX()) / 2, layout.groundY() + 1, (watchWing.minZ() + watchWing.maxZ()) / 2, false).type());
    }

    @Test
    void arenaDisindaYurunebilirAmaOyunModuKilitlidir() {
        ArenaLayout layout = new ArenaLayout(ArenaSettings.defaults(2), 0, 0, List.of(TeamColor.RED, TeamColor.BLUE));
        Box out = layout.totalBounds();
        assertTrue(RuleEngine.mayStand(Phase.BUILD, layout, TeamColor.RED, out.maxX() + 10, layout.groundY() + 2, out.minZ()));
        assertTrue(RuleEngine.mayStand(Phase.BATTLE, layout, TeamColor.RED, out.maxX() + 20, layout.groundY() + 2, out.maxZ() + 20));
        assertFalse(RuleEngine.isGameModeLocked(Phase.BUILD, true));
        assertFalse(RuleEngine.isGameModeLocked(Phase.COUNTDOWN, true));
        assertTrue(RuleEngine.isGameModeLocked(Phase.OPENING, true));
        assertTrue(RuleEngine.isGameModeLocked(Phase.BATTLE, true));
        assertFalse(RuleEngine.isGameModeLocked(Phase.LOBBY, true));
        assertFalse(RuleEngine.isGameModeLocked(Phase.ENDED, true));
        assertFalse(RuleEngine.isGameModeLocked(Phase.BATTLE, false));
    }

    @Test
    void tugOfWarVeCekismeliEleGecirme() {
        CaptureProgress cap = new CaptureProgress();
        int goal = 100;
        for (int i = 0; i < 40; i++) {
            assertNull(cap.step(Set.of(TeamColor.RED), goal, null));
        }
        assertEquals(TeamColor.RED, cap.holder());
        assertEquals(40, cap.percent(goal));
        // Kimse tutmayınca sıfırlanmaz (#13).
        assertNull(cap.step(Set.of(), goal, null));
        assertEquals(40, cap.percent(goal));
        // İki takım aynı anda girerse çekişmeli durur (#13, #14).
        assertNull(cap.step(Set.of(TeamColor.RED, TeamColor.BLUE), goal, null));
        assertTrue(cap.contested());
        assertEquals(40, cap.percent(goal));
        // Mavi tek kalınca Kırmızı'yı 0'a çekip kendi lehine doldurur.
        for (int i = 0; i < 40; i++) {
            cap.step(Set.of(TeamColor.BLUE), goal, null);
        }
        assertEquals(0, cap.percent(goal));
        TeamColor winner = null;
        for (int i = 0; i < 100; i++) {
            winner = cap.step(Set.of(TeamColor.BLUE), goal, null);
        }
        assertEquals(TeamColor.BLUE, winner);
    }

    @Test
    void ozelTntSinirsizVeKuleDeliciSatinAlinabilir() {
        TeamState team = new TeamState(TeamColor.RED, "Kırmızı", 0);
        for (int i = 0; i < 50; i++) {
            assertTrue(team.useBlast(Blast.BIG, new Rules()));
        }
        assertEquals(Good.Shelf.AMMO, Good.BREACH_TNT.shelf());
        assertEquals(150, Good.BREACH_TNT.price());
        assertTrue(new Rules().breacher);
        assertTrue(Blast.PUSH.knockback(3, 0, 0, 11, 2.0)[0] > Blast.BIG.knockback(3, 0, 0, 8.5, 1.0)[0]);
    }

    @Test
    void sisBulutuYogunlukVeKapsama() {
        SmokeCloud cloud = new SmokeCloud(10, 64, 10, 10.0, 0, 400);
        for (int i = 0; i < 30; i++) {
            cloud = cloud.ticked();
        }
        assertFalse(cloud.expired());
        assertTrue(SmokePuffs.clarity(cloud, cloud.ageTicks(), 2, 65.6, 10, 18, 65.6, 10) < 0.05);
        assertEquals(1.0, SmokePuffs.clarity(cloud, cloud.ageTicks(), 30, 65.6, 10, 40, 65.6, 10), 1e-9);
    }

    @Test
    void resimPanosuUrlGuvenligiVeBoyutlama() {
        assertTrue(ImageFrameSpec.isAllowedUrl("https://example.com/banner.png"));
        assertFalse(ImageFrameSpec.isAllowedUrl("http://127.0.0.1/secret.png"));
        assertFalse(ImageFrameSpec.isAllowedUrl("http://localhost:8080/x.png"));
        assertFalse(ImageFrameSpec.isAllowedUrl("http://192.168.1.5/a.png"));
        assertFalse(ImageFrameSpec.isAllowedUrl("file:///etc/passwd"));
        assertEquals(1, ImageFrameSpec.clampBlocks(0));
        assertEquals(32, ImageFrameSpec.clampBlocks(99));
        int[] scaled = ImageFrameSpec.scaledDimensions(2048, 1024);
        assertEquals(1024, scaled[0]);
        assertEquals(512, scaled[1]);
        float[] fit = ImageFrameSpec.layout(2, 2, 200, 100, ImageFrameSpec.FitMode.FIT);
        assertTrue(fit[1] > 0F && fit[3] < 1F);
    }

    @Test
    void oylamaylaEsyaYasaklamaVeListedenKaldirma() {
        Roster roster = Roster.withDefaults();
        UUID p1 = new UUID(0, 11);
        UUID p2 = new UUID(0, 12);
        roster.join(p1, "Ali", roster.byColor(TeamColor.RED));
        roster.join(p2, "Veli", roster.byColor(TeamColor.BLUE));
        Match match = new Match(ArenaSettings.defaults(2), 0, 0, new MatchOptions(200, 100, 2, 100, 60, 1200, false));
        match.setArenaReady(true);
        assertEquals(Match.StartProblem.NONE, match.startBuild(roster, List.of(p1, p2), false));
        match.banVotedItem("minecraft:ender_pearl");
        assertTrue(match.voteBannedItems().contains("minecraft:ender_pearl"));
        BanList bans = new BanList();
        assertTrue(match.voteBannedItems().contains("minecraft:ender_pearl"));
        assertTrue(match.removeVotedItem("minecraft:ender_pearl"));
        assertFalse(match.voteBannedItems().contains("minecraft:ender_pearl"));
    }

    @Test
    void onarimKiti10x10x10Hacim() {
        Box cube = RepairArea.cube(10, 64, -5);
        assertEquals(10, cube.sizeX());
        assertEquals(10, cube.sizeY());
        assertEquals(10, cube.sizeZ());
        assertEquals(1000, cube.sizeX() * cube.sizeY() * cube.sizeZ());
        assertTrue(cube.contains(10, 64, -5));
        assertEquals(50, RepairArea.percent(50, 100));
        assertEquals(100, RepairArea.percent(120, 100));
    }

    @Test
    void klonCihaziAktifkenSilinmezYonlendirirVePovAcar() {
        assertEquals(CloneDeviceLogic.Action.SPAWN, CloneDeviceLogic.decideClick(false, 0, false));
        assertFalse(CloneDeviceLogic.consumeOnSpawn());
        assertEquals(CloneDeviceLogic.Action.DIRECT, CloneDeviceLogic.decideClick(false, 1, false));
        assertEquals(CloneDeviceLogic.Action.CONTROL, CloneDeviceLogic.decideClick(false, 1, true));
        assertEquals(CloneDeviceLogic.Action.DISMISS, CloneDeviceLogic.decideClick(true, 1, false));
        assertEquals(0, CloneDeviceLogic.devicesAfterCloneEnded(1));
        assertEquals(2, CloneDeviceLogic.devicesAfterCloneEnded(3));
        assertEquals(0, CloneDeviceLogic.devicesAfterCloneEnded(0));
    }
    @Test
    void tuzakYuvalariVeKaplamaParcalariDolu() {
        for (Part.Kind kind : Part.Kind.values()) {
            assertFalse(Part.of(kind).isEmpty(), "Parça türü boş olmamalı: " + kind);
        }
        assertFalse(Part.of(Part.Kind.COVER).isEmpty());
    }

    @Test
    void tamirAsamasindaOrtaSeritDuzenlenebilirAmaOrtaCizgiKorunur() {
        Actor red = Actor.player(TeamColor.RED, true);
        // 1. raunt yapımda orta şerit hâlâ kilitlidir.
        assertEquals(Reason.ONLY_OWN_AREA, RuleEngine.checkArena(Phase.BUILD, 1, red, ActionType.BREAK, Zone.STRIP));
        assertEquals(Reason.ONLY_OWN_AREA, RuleEngine.checkArena(Phase.BUILD, 1, red, ActionType.PLACE, Zone.STRIP));
        // Tamir aşamasında (raunt > 1) orta şeritteki boşluklar kırılıp doldurulabilir.
        assertEquals(Reason.ALLOWED, RuleEngine.checkArena(Phase.BUILD, 2, red, ActionType.BREAK, Zone.STRIP));
        assertEquals(Reason.ALLOWED, RuleEngine.checkArena(Phase.BUILD, 2, red, ActionType.PLACE, Zone.STRIP));
        assertEquals(Reason.ALLOWED, RuleEngine.checkArena(Phase.BUILD, 2, red, ActionType.BREAK, Zone.STRIP_UNDERGROUND));
        // Kırılmaz orta çizgi ve orta duvar her zaman korunur.
        assertEquals(Reason.ARENA_FLOOR, RuleEngine.checkArena(Phase.BUILD, 2, red, ActionType.BREAK, Zone.CENTER_LINE));
        assertEquals(Reason.MIDDLE_WALL, RuleEngine.checkArena(Phase.BUILD, 2, red, ActionType.BREAK, Zone.MIDDLE_WALL));
    }

    @Test
    void ortaDuvarSutunVeFenerleriTamSimetrik() {
        for (int span = 12; span <= 220; span++) {
            for (int i = 0; i < span; i++) {
                assertEquals(
                        ArenaLayout.isSymmetricPillar(i, span),
                        ArenaLayout.isSymmetricPillar(span - 1 - i, span),
                        "Sütun simetrisi bozuk: span=" + span + " i=" + i);
                assertEquals(
                        ArenaLayout.isSymmetricLantern(i, span),
                        ArenaLayout.isSymmetricLantern(span - 1 - i, span),
                        "Fener simetrisi bozuk: span=" + span + " i=" + i);
            }
            assertTrue(ArenaLayout.isSymmetricPillar(0, span));
            assertTrue(ArenaLayout.isSymmetricPillar(span - 1, span));
        }
    }

    @Test
    void yanKanatlarOrtaCizgiyeTamOrtalanir() {
        for (int teams : new int[] {2, 4}) {
            ArenaLayout layout = new ArenaLayout(ArenaSettings.defaults(teams), 0, 0,
                    List.of(TeamColor.RED, TeamColor.BLUE, TeamColor.GREEN, TeamColor.YELLOW).subList(0, teams));
            Box obj = layout.objectiveWing();
            Box watch = layout.watchWing();
            // 2-blok katman kayası çizgisi (-1, 0) etrafında tam eşit sol ve sağ mesafe!
            assertEquals(-1 - obj.minX(), obj.maxX() - 0, "Hedef kanadı orta çizgiye tam ortalanmalı (" + teams + " takım)");
            assertEquals(-1 - watch.minX(), watch.maxX() - 0, "Gözetleme kanadı orta çizgiye tam ortalanmalı (" + teams + " takım)");
            assertEquals(0.0, layout.objectiveExactCenter()[0], 0.001);
            assertEquals(0.0, layout.watchExactCenter()[0], 0.001);
        }
    }

    @Test
    void yanKanatIcindekiOyuncuKuzeyVeGuneyEleGecirmeyiIlerletir() {
        Roster roster = Roster.withDefaults();
        UUID r1 = UUID.randomUUID();
        UUID b1 = UUID.randomUUID();
        roster.join(r1, "k1", roster.byColor(TeamColor.RED));
        roster.join(b1, "m1", roster.byColor(TeamColor.BLUE));
        Match match = new Match(ArenaSettings.defaults(2), 0, 0, new MatchOptions(10, 10, 3, 10, 10, 100, false));
        match.rules().watchHold = 20;
        match.rules().idleAfter = 1;
        match.rules().idleHold = 20;
        match.setArenaReady(true);
        assertEquals(Match.StartProblem.NONE, match.startBuild(roster, List.of(r1, b1), false));
        assertTrue(match.setReady(r1, true));
        assertTrue(match.setReady(b1, true));
        for (int i = 0; i < 20; i++) {
            match.tick();
        }
        match.setWallDown(true);
        match.tick();
        assertEquals(Phase.BATTLE, match.phase());
        // Güney Gözetleme Kulesi ilerlemesi ve çekişme
        match.holdWatch(Set.of(TeamColor.RED));
        match.holdWatch(Set.of(TeamColor.RED));
        assertEquals(TeamColor.RED, match.watchWorker());
        assertEquals(2, match.watchWork());
        match.holdWatch(Set.of(TeamColor.RED, TeamColor.BLUE));
        assertTrue(match.watchContested());
        // Kuzey Hedef Karakolu açılınca ilerleme ve çekişme
        match.tick();
        match.tick();
        assertTrue(match.idleOpen());
        match.holdIdle(Set.of(TeamColor.BLUE));
        assertEquals(TeamColor.BLUE, match.idleHolder());
        assertEquals(1, match.idleTicks());
    }

    @Test
    void tumOzelTntlerVeKuleDeliciSinirsizKullanilir() {
        TeamState team = new TeamState(TeamColor.RED, "Kırmızı", 0);
        Rules rules = new Rules();
        for (Blast kind : Blast.values()) {
            for (int i = 0; i < 30; i++) {
                assertTrue(team.useBlast(kind, rules), "Özel TNT sınırı olmamalı: " + kind);
            }
        }
        assertEquals(14.0, SmokeCloud.DEFAULT_RADIUS, 0.01);
        SmokeCloud wide = new SmokeCloud(0, 64, 0, SmokeCloud.DEFAULT_RADIUS, 40, SmokeCloud.DEFAULT_DURATION);
        assertTrue(SmokePuffs.clarity(wide, 40, 10, 65.6, 0, 4, 65.6, 0) < 0.2);
    }

    @Test
    void jeneratorSabotajMiniOyunuZamanlamaVeAsamaMantigi() {
        assertEquals(3, SabotageLogic.STAGES);
        assertTrue(SabotageLogic.targetWidth(0) > SabotageLogic.targetWidth(1));
        assertTrue(SabotageLogic.targetWidth(1) > SabotageLogic.targetWidth(2));
        assertTrue(SabotageLogic.speed(2) > SabotageLogic.speed(0));
        for (int s = 0; s < SabotageLogic.STAGES; s++) {
            assertTrue(SabotageLogic.isHit(SabotageLogic.targetCenter(s), s));
            assertFalse(SabotageLogic.isHit(0.01, s));
            assertFalse(SabotageLogic.isHit(0.99, s));
        }
        // Savasta rakip alandaki TNT ile etkileşim (INTERACT) serbesttir.
        Actor red = Actor.player(TeamColor.RED, true);
        assertEquals(Reason.ALLOWED, RuleEngine.checkArena(Phase.BATTLE, 1, red, ActionType.INTERACT, Zone.area(TeamColor.BLUE)));
    }

    @Test
    void arenaBoyutlariKucukOrtaBuyukFarkliVeGecerlidir() {
        for (int teams : new int[] {2, 4, 6, 8}) {
            ArenaSettings s = ArenaSettings.small(teams);
            ArenaSettings m = ArenaSettings.defaults(teams).sized(1);
            ArenaSettings l = ArenaSettings.large(teams);
            assertEquals("", s.problem());
            assertEquals("", m.problem());
            assertEquals("", l.problem());
            ArenaLayout ls = new ArenaLayout(s, 0, 0, List.of(TeamColor.RED, TeamColor.BLUE));
            ArenaLayout lm = new ArenaLayout(m, 0, 0, List.of(TeamColor.RED, TeamColor.BLUE));
            ArenaLayout ll = new ArenaLayout(l, 0, 0, List.of(TeamColor.RED, TeamColor.BLUE));
            assertTrue(ls.inner().sizeX() < lm.inner().sizeX() && lm.inner().sizeX() < ll.inner().sizeX(), "sizeX artmalı: " + teams);
            assertTrue(ls.inner().sizeZ() < lm.inner().sizeZ() && lm.inner().sizeZ() < ll.inner().sizeZ(), "sizeZ artmalı: " + teams);
        }
    }

    @Test
    void yapimdaOzelTntDepolamaVarsayilanYasakSavastaSerbestVeAcilabilir() {
        Rules rules = new Rules();
        assertFalse(rules.specialTntInBuild);
        assertTrue(RuleEngine.isSpecialTntBlocked(Phase.BUILD, rules.specialTntInBuild));
        assertFalse(RuleEngine.isSpecialTntBlocked(Phase.BATTLE, rules.specialTntInBuild));
        assertFalse(RuleEngine.isSpecialTntBlocked(Phase.LOBBY, rules.specialTntInBuild));
        // Kurucu ayarı açınca yapımda da izin verilir.
        assertFalse(RuleEngine.isSpecialTntBlocked(Phase.BUILD, true));
    }

    @Test
    void v082OnarimKitiTamirFazindaAnindaVeDisariCikincaYerdeHasarsizDonus() {
        assertFalse(RuleEngine.isInstantRepairPhase(Phase.BUILD, 1));
        assertTrue(RuleEngine.isInstantRepairPhase(Phase.BUILD, 2));
        assertFalse(RuleEngine.isInstantRepairPhase(Phase.BATTLE, 2));

        ArenaLayout layout = new ArenaLayout(ArenaSettings.defaults(2), 0, 0, List.of(TeamColor.RED, TeamColor.BLUE));
        int outX = layout.inner().maxX() + 12;
        int outZ = layout.inner().centerZ();
        int groundY = layout.groundY();

        assertTrue(RuleEngine.isOutsideMap(layout, outX, groundY + 10, outZ));
        // Havadayken (onGround=false, groundY üstü) geri çekilmez.
        assertFalse(RuleEngine.shouldReturnOutsidePlayer(Phase.BATTLE, layout, outX, groundY + 8.0, outZ, false));
        // Yere değince (onGround=true) hasarsız doğma noktasına döner.
        assertTrue(RuleEngine.shouldReturnOutsidePlayer(Phase.BATTLE, layout, outX, groundY + 1.0, outZ, true));
        // Zemin altına düşünce havada olsa bile geri döner.
        // 0.8.3: yapım ve tamirde harita dışında deneme serbest, geri gönderilmez.
        assertFalse(RuleEngine.shouldReturnOutsidePlayer(Phase.BUILD, layout, outX, groundY - 2.0, outZ, false));
        assertFalse(RuleEngine.shouldReturnOutsidePlayer(Phase.BUILD, layout, outX, groundY + 1.0, outZ, true));
        assertTrue(RuleEngine.shouldReturnOutsidePlayer(Phase.OPENING, layout, outX, groundY + 1.0, outZ, true));
        // Arena içinde geri çekilmez.
        assertFalse(RuleEngine.shouldReturnOutsidePlayer(Phase.BATTLE, layout, layout.inner().centerX(), groundY + 1.0, layout.inner().centerZ(), true));
    }

    @Test
    void v082KuleEleGecirmePuanlariKuleDeliciFiyatiCanHakkiVePuanIstemeOylamasi() {
        // Varsayılan kişi başı can hakkı = 2
        assertEquals(2, MatchOptions.defaults().livesPerPlayer());
        // Resim Panosu üst sınırı = 32x32
        assertEquals(32, ImageFrameSpec.MAX_BLOCKS);
        assertEquals(32, ImageFrameSpec.clampBlocks(32));
        assertEquals(32, ImageFrameSpec.clampBlocks(64));

        Roster roster = new Roster();
        roster.create("Kırmızı", TeamColor.RED);
        roster.create("Mavi", TeamColor.BLUE);
        UUID r1 = UUID.randomUUID();
        UUID b1 = UUID.randomUUID();
        roster.join(r1, "r1", roster.byColor(TeamColor.RED));
        roster.join(b1, "b1", roster.byColor(TeamColor.BLUE));

        Match match = new Match(ArenaSettings.defaults(2), 0, 0, new MatchOptions(2, 2, 2, 0, 0, 200, false));
        match.rules().watchHold = 2;
        match.rules().idleAfter = 2;
        match.rules().idleHold = 2;
        match.rules().pointsCapture = 15;
        match.rules().pointsHold = 2;
        match.rules().pointsHoldEvery = 5;
        match.setArenaReady(true);
        assertEquals(Match.StartProblem.NONE, match.startBuild(roster, List.of(r1, b1), false));

        // Kule Delici TNT fiyatı kurallardan ayarlanabilir (varsayılan 150, özel 9)
        assertEquals(150, match.price(TeamColor.RED, Good.BREACH_TNT));
        match.rules().breachTntPrice = 9;
        assertEquals(9, match.price(TeamColor.RED, Good.BREACH_TNT));

        assertTrue(match.setReady(r1, true));
        assertTrue(match.setReady(b1, true));
        for (int i = 0; i < 10; i++) {
            match.tick();
        }
        match.setWallDown(true);
        match.tick();
        assertEquals(Phase.BATTLE, match.phase());
        assertEquals(2, match.team(TeamColor.RED).lives());

        // Gözetleme Kulesi ele geçirme (+15 puan) + elde tutma pasif puanı (+2)
        int beforeWatch = match.team(TeamColor.RED).points();
        match.holdWatch(Set.of(TeamColor.RED));
        match.holdWatch(Set.of(TeamColor.RED));
        assertEquals(TeamColor.RED, match.watchOwner());
        assertEquals(beforeWatch + 15, match.team(TeamColor.RED).points());

        // Hedef Karakolu ele geçirme (+15 puan)
        for (int i = 0; i < 5; i++) {
            match.tick();
        }
        assertTrue(match.idleOpen());
        int beforeObj = match.team(TeamColor.BLUE).points();
        match.holdIdle(Set.of(TeamColor.BLUE));
        match.holdIdle(Set.of(TeamColor.BLUE));
        assertEquals(TeamColor.BLUE, match.objectiveOwner());
        assertTrue(match.team(TeamColor.BLUE).points() >= beforeObj + 15);

        // Elde tuttukça ekstra pasif puan gelir
        int redHoldBefore = match.team(TeamColor.RED).points();
        int blueHoldBefore = match.team(TeamColor.BLUE).points();
        for (int i = 0; i < 6; i++) {
            match.tick();
        }
        assertTrue(match.team(TeamColor.RED).points() >= redHoldBefore + 2);
        assertTrue(match.team(TeamColor.BLUE).points() >= blueHoldBefore + 2);

        // Puan isteme oylaması: rakip varken 1 rakip onayıyla geçer
        Vote v = match.openVote(Vote.Kind.POINTS, TeamColor.RED, "50", 200, List.of(TeamColor.RED, TeamColor.BLUE));
        assertNotNull(v);
        assertEquals(List.of(TeamColor.BLUE), v.asked());
        assertFalse(v.passed());
        assertTrue(match.answerVote(v.id(), TeamColor.BLUE, true));
        int beforeGrant = match.team(TeamColor.RED).points();
        assertEquals(50, match.grantPoints(TeamColor.RED, 50));
        assertEquals(beforeGrant + 50, match.team(TeamColor.RED).points());

        // Rakip takım boşken hemen onaylanır
        Vote solo = match.openVote(Vote.Kind.POINTS, TeamColor.RED, "25", 200, List.of(TeamColor.RED));
        assertNotNull(solo);
        assertTrue(solo.asked().isEmpty());
        assertTrue(solo.passed());
    }

    @Test
    void v082ArsivdenDevamEtBitirilenMaciKaldigiAsamaVePuanlarlaGeriYukler() {
        Roster roster = new Roster();
        roster.create("Kırmızı", TeamColor.RED);
        roster.create("Mavi", TeamColor.BLUE);
        UUID r1 = UUID.randomUUID();
        UUID b1 = UUID.randomUUID();
        roster.join(r1, "r1", roster.byColor(TeamColor.RED));
        roster.join(b1, "b1", roster.byColor(TeamColor.BLUE));

        Match match = new Match(ArenaSettings.defaults(2), 0, 0, new MatchOptions(2, 2, 2, 0, 0, 200, false));
        match.setArenaReady(true);
        assertEquals(Match.StartProblem.NONE, match.startBuild(roster, List.of(r1, b1), false));
        assertTrue(match.setReady(r1, true));
        assertTrue(match.setReady(b1, true));
        for (int i = 0; i < 10; i++) match.tick();
        match.setWallDown(true);
        match.tick();
        assertEquals(Phase.BATTLE, match.phase());
        match.grantPoints(TeamColor.RED, 42);
        match.grantPoints(TeamColor.BLUE, 17);

        // Yanlışlıkla bitirildiğinde önceki aşama kaydedilir.
        assertTrue(match.stop());
        assertEquals(Phase.ENDED, match.phase());
        assertEquals(Phase.BATTLE, match.phaseBeforeStop());

        // JSON serileştirme -> geri okuma -> arşivden devam et.
        GameState gs = new GameState();
        gs.setMatch(match);
        Match restored = StateFile.fromJson(StateFile.toJson(gs)).match();
        assertNotNull(restored);
        restored.resumeFromArchive();
        assertEquals(Phase.BATTLE, restored.phase());
        assertTrue(restored.wallDown());
        assertTrue(restored.idleOpen());
        assertEquals(42, restored.team(TeamColor.RED).points());
        assertEquals(17, restored.team(TeamColor.BLUE).points());
        assertEquals(2, restored.team(TeamColor.RED).lives());
        assertEquals(1, restored.round());
    }
}
