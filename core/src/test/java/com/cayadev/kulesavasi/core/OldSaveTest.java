package com.cayadev.kulesavasi.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.core.shop.Deal;
import com.cayadev.kulesavasi.core.shop.Good;
import com.cayadev.kulesavasi.core.shop.Path;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Önceki sürümlerin yarım kalan maç kayıtları yeni sürümde açılır ve sürer. Yeni sürüm çıkınca kaydı da eklenir. */
class OldSaveTest {
    private static final UUID RED1 = new UUID(0, 1);
    private static final UUID RED2 = new UUID(0, 2);
    private static final UUID BLUE1 = new UUID(0, 3);
    private static final UUID BLUE2 = new UUID(0, 4);

    private static Match load(String name) throws IOException {
        java.nio.file.Path file = java.nio.file.Path.of("src/test/resources/eski/" + name + ".json");
        try (InputStream in = java.nio.file.Files.newInputStream(file)) {
            return StateFile.fromJson(new String(in.readAllBytes(), StandardCharsets.UTF_8)).match();
        }
    }

    private static void run(Match match, int ticks) {
        for (int i = 0; i < ticks; i++) {
            match.tick();
        }
    }

    @Test
    void yapimdaKalanMacSurer() throws IOException {
        for (String version : List.of("0.1.0", "0.2.0", "0.3.0", "0.4.0")) {
            Match match = load("durum-" + version + "-yapim");
            assertEquals(Phase.BUILD, match.phase(), version);
            assertTrue(match.chooseGun(RED1, Gun.SNIPER), version);
            assertTrue(match.chooseRole(RED1, Role.ENGINEER), version);
            for (UUID id : List.of(RED1, RED2, BLUE1, BLUE2)) {
                match.setReady(id, true);
            }
            run(match, 350);
            match.setWallDown(true);
            run(match, 200);
            assertEquals(Phase.BATTLE, match.phase(), version);
            fight(match, version);
        }
    }

    @Test
    void savastaKalanMacSurer() throws IOException {
        for (String version : List.of("0.1.0", "0.2.0", "0.3.0", "0.4.0")) {
            Match match = load("durum-" + version + "-savas");
            assertEquals(Phase.BATTLE, match.phase(), version);
            fight(match, version);
        }
    }

    private void fight(Match match, String version) {
        assertNotNull(match.rules(), version);
        assertNotNull(match.player(RED1).gun(), version);
        run(match, 1300);
        for (int i = 0; i < 40; i++) {
            match.award(TeamColor.RED, 5);
        }
        assertEquals(Deal.DONE, match.buy(RED1, Good.CLIP), version);
        assertEquals(Deal.DONE, match.upgrade(RED1, Path.CASTLE), version);
        assertNotNull(match.startTruce(List.of(TeamColor.RED, TeamColor.BLUE)), version);
        run(match, 6200);
        assertTrue(match.truces().isEmpty(), version);
        match.fall(BLUE1, RED1, TeamColor.RED, false);
        run(match, 100);
        String again = StateFile.toJson(state(match));
        assertEquals(match.clock(), StateFile.fromJson(again).match().clock(), version);
        assertTrue(match.phase() == Phase.BATTLE, version);
    }

    /** 0.10.2'de değişen eşya kimlikleri: yasak sürer, artık olmayan silah adı kaydı açılmaz kılmaz. */
    @Test
    void eskiSilahKimlikleriyleKayitAcilir() throws IOException {
        String json = java.nio.file.Files.readString(java.nio.file.Path.of("src/test/resources/eski/durum-0.4.0-yapim.json"));
        Match old = StateFile.fromJson(json).match();
        old.chooseGun(RED1, Gun.KZ47);
        GameState state = state(old);
        state.bans().set("kulesavasi:gun_hm9", true);
        String before = StateFile.toJson(state).replace("\"KZ47\"", "\"AK47\"").replace("kulesavasi:gun_hm9", "kulesavasi:gun_mp5");
        assertTrue(before.contains("\"AK47\"") && before.contains("gun_mp5"));
        GameState now = StateFile.fromJson(before);
        assertTrue(now.bans().banned("kulesavasi:gun_hm9"));
        assertEquals(Gun.RIFLE, now.match().player(RED1).gun());
    }

    private static GameState state(Match match) {
        GameState state = new GameState();
        state.setMatch(match);
        return state;
    }
}
