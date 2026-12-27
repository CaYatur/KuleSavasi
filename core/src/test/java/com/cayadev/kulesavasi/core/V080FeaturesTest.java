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
        assertTrue(RuleEngine.isGameModeLocked(Phase.BUILD, true));
        assertTrue(RuleEngine.isGameModeLocked(Phase.BATTLE, true));
        assertFalse(RuleEngine.isGameModeLocked(Phase.LOBBY, true));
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
        assertTrue(cloud.densityAt(10, 64, 10) > 0.7F);
        assertEquals(0.0F, cloud.densityAt(30, 64, 10));
    }

    @Test
    void resimPanosuUrlGuvenligiVeBoyutlama() {
        assertTrue(ImageFrameSpec.isAllowedUrl("https://example.com/banner.png"));
        assertFalse(ImageFrameSpec.isAllowedUrl("http://127.0.0.1/secret.png"));
        assertFalse(ImageFrameSpec.isAllowedUrl("http://localhost:8080/x.png"));
        assertFalse(ImageFrameSpec.isAllowedUrl("http://192.168.1.5/a.png"));
        assertFalse(ImageFrameSpec.isAllowedUrl("file:///etc/passwd"));
        assertEquals(1, ImageFrameSpec.clampBlocks(0));
        assertEquals(8, ImageFrameSpec.clampBlocks(99));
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
}
