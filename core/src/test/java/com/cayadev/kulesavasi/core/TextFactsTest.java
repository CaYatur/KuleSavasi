package com.cayadev.kulesavasi.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cayadev.kulesavasi.core.gun.Gun;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Oyunda yazan sayılar koddakilerle aynı mı. Kodda bir sayı değişince yazısı unutulmasın. */
class TextFactsTest {
    private static final List<String> LANGS = List.of("tr_tr", "en_us");

    private static Map<String, String> lang(String name) throws Exception {
        for (Path at = Path.of("").toAbsolutePath(); at != null; at = at.getParent()) {
            Path file = at.resolve("src/main/resources/assets/kulesavasi/lang/" + name + ".json");
            if (Files.isRegularFile(file)) {
                return new Gson().fromJson(Files.readString(file), new TypeToken<Map<String, String>>() { }.getType());
            }
        }
        throw new IllegalStateException("dil dosyası bulunamadı");
    }

    private static void says(Map<String, String> texts, String key, Object... parts) {
        String text = texts.get(key);
        assertNotNull(text, key);
        for (Object part : parts) {
            assertTrue(text.contains(String.valueOf(part)), key + " içinde " + part + " yok: " + text);
        }
    }

    @Test
    void sisYazilari() throws Exception {
        int blocks = (int) SmokeCloud.DEFAULT_RADIUS;
        int seconds = SmokeCloud.DEFAULT_DURATION / 20;
        for (String name : LANGS) {
            Map<String, String> texts = lang(name);
            says(texts, "kulesavasi.shop.good.smoke_tnt.hint", blocks, seconds);
            says(texts, "tooltip.kulesavasi.smoke_tnt", blocks);
            says(texts, "tooltip.kulesavasi.smoke_tnt.2", seconds);
        }
    }

    @Test
    void ozelHareketYazilari() throws Exception {
        assertEquals(1.5, Gun.RIFLE.ticksPerShot(false) / Gun.RIFLE.ticksPerShot(true), 0.05);
        says(lang("tr_tr"), "kulesavasi.gun.rifle.special", "1,5 kat");
        says(lang("en_us"), "kulesavasi.gun.rifle.special", "1.5 times");
        assertNull(Gun.BARON.specialKey());
        assertNull(Gun.RK7.specialKey());
        for (String name : LANGS) {
            Map<String, String> texts = lang(name);
            for (Gun gun : Gun.values()) {
                if (gun.specialKey() != null) {
                    says(texts, "kulesavasi.gun." + gun.specialKey() + ".special", "(V)");
                }
            }
        }
    }

    @Test
    void sureVeUzaklikYazilari() throws Exception {
        Rules rules = new Rules();
        for (String name : LANGS) {
            Map<String, String> texts = lang(name);
            says(texts, "kulesavasi.crate.landed", rules.crateOpen / 20);
            says(texts, "kulesavasi.shop.good.fortress.hint", rules.fortressTime / 20);
            says(texts, "kulesavasi.role.engineer.hint", rules.engineerEvery / 1200);
            says(texts, "kulesavasi.role.archer.hint", rules.archerEvery / 1200);
        }
    }
}
