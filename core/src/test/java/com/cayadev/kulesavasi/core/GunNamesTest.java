package com.cayadev.kulesavasi.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cayadev.kulesavasi.core.gun.Gun;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Oyuncunun gördüğü yazılarda gerçek silah, üretici veya oyun adı geçmez; silahların uydurma adları iki dilde aynıdır.
 * Kimlikler, dosya adları ve koddaki yazılar da taranır; eski kimlikler yalnız {@link OldIds} içinde durur.
 */
class GunNamesTest {
    private static final List<String> LANGS = List.of("tr_tr", "en_us");

    /** Mermi çapları (.50 AE, .45 ACP, 9mm) ürün adı değildir, serbesttir. */
    private static final Pattern REAL = Pattern.compile("(?iu)(?<![\\p{L}\\p{N}])(?:"
            // silahlar
            + "g-?1[79]|glock|desert\\s*eagle|deagle|mp-?[579]|(?:kriss\\s*)?vector|m-?4(?:a1)?|m-?16|ar-?15|ak(?:-?(?:47|74|m))?|mk\\s?-?14|m-?14|ebr"
            + "|m-?870|m-?249|saw|awp|awm|rpg(?:-?7)?"
            // uydurma sanılan ama gerçek çıkan adlar
            + "|kt-?9|titan|lm-?60"
            // üreticiler ve dürbünler
            + "|kahr|heckler|koch|colt|remington|kalashnikov|kalaşnikof|beretta|barrett|magpul|acog|trijicon|eotech|aimpoint|holosun"
            // oyunlar
            + "|cs\\s?[:-]?\\s?(?:2|go)|counter-?\\s?strike|call\\s+of\\s+duty|warzone|valorant|fortnite|battlefield|pubg"
            + ")(?![\\p{L}\\p{N}])");
    private static final Pattern LITERAL = Pattern.compile("Component\\.literal\\(\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");

    private static Map<Gun, String> names() {
        Map<Gun, String> names = new EnumMap<>(Gun.class);
        names.put(Gun.PISTOL, "NT-9");
        names.put(Gun.BARON, "Baron .50");
        names.put(Gun.HM9, "HM-9");
        names.put(Gun.VX45, "VX-45");
        names.put(Gun.RIFLE, "TK-4");
        names.put(Gun.KZ47, "KZ-47");
        names.put(Gun.SHOTGUN, "PG-12");
        names.put(Gun.DM14, "DM-14");
        names.put(Gun.SNIPER, "KX-338");
        names.put(Gun.LT60, "LT-60");
        names.put(Gun.RK7, "RK-7");
        return names;
    }

    private static Path root() {
        for (Path at = Path.of("").toAbsolutePath(); at != null; at = at.getParent()) {
            if (Files.isDirectory(at.resolve("src/main/resources/assets/kulesavasi/lang"))) {
                return at;
            }
        }
        throw new IllegalStateException("proje klasörü bulunamadı");
    }

    private static Map<String, String> lang(String name) throws Exception {
        return new Gson().fromJson(Files.readString(root().resolve("src/main/resources/assets/kulesavasi/lang/" + name + ".json")),
                new TypeToken<Map<String, String>>() { }.getType());
    }

    private static void check(String where, String text, List<String> bad) {
        Matcher m = REAL.matcher(text);
        while (m.find()) {
            bad.add(where + ": \"" + m.group() + "\" | " + text.strip());
        }
    }

    @Test
    void silahAdlariIkiDildeAyni() throws Exception {
        Map<Gun, String> names = names();
        for (String name : LANGS) {
            Map<String, String> texts = lang(name);
            for (Gun gun : Gun.values()) {
                assertNotNull(names.get(gun), gun + " için ad yazılmamış");
                assertEquals(names.get(gun), texts.get("item.kulesavasi.gun_" + gun.key()), name + " " + gun);
                String shop = texts.get("kulesavasi.shop.good.gun_" + gun.key());
                assertTrue(shop == null || shop.equals(names.get(gun)), name + " atölye " + gun + ": " + shop);
            }
        }
    }

    @Test
    void yazilardaGercekAdYok() throws Exception {
        List<String> bad = new ArrayList<>();
        for (String name : LANGS) {
            Map<String, String> texts = lang(name);
            assertTrue(texts.size() > 1000);
            texts.forEach((key, text) -> check(name + " " + key, text, bad));
        }
        for (String file : List.of("README.md", "README.en.md", "docs/TUZAKLAR.md", "docs/TRAPS.en.md", "docs/KOMUTLAR-VE-AYARLAR.md",
                "docs/COMMANDS-AND-SETTINGS.en.md", "docs/DURUM.md", "gradle.properties")) {
            for (String line : Files.readAllLines(root().resolve(file))) {
                // Belgede `böyle` yazılanlar koddaki kimliklerdir.
                check(file, line.replaceAll("`[^`]*`", ""), bad);
            }
        }
        try (Stream<Path> all = Files.walk(root().resolve("src/main/java"))) {
            for (Path file : all.filter(path -> path.toString().endsWith(".java")).toList()) {
                Matcher m = LITERAL.matcher(Files.readString(file));
                while (m.find()) {
                    check(file.getFileName().toString(), m.group(1), bad);
                }
            }
        }
        assertEquals(List.of(), bad);
    }

    @Test
    void kimliklerdeGercekAdYok() throws Exception {
        List<String> bad = new ArrayList<>();
        lang("tr_tr").keySet().forEach(key -> check("yazı anahtarı", key, bad));
        Path root = root();
        try (Stream<Path> all = Files.walk(root.resolve("src/main/resources"))) {
            for (Path file : all.filter(Files::isRegularFile).toList()) {
                check("dosya adı", root.relativize(file).toString(), bad);
                if (file.toString().endsWith(".json") && !file.toString().contains("lang")) {
                    check(file.getFileName().toString(), Files.readString(file), bad);
                }
            }
        }
        Pattern quoted = Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"");
        for (String source : List.of("src/main/java", "core/src/main/java")) {
            try (Stream<Path> all = Files.walk(root.resolve(source))) {
                for (Path file : all.filter(path -> path.toString().endsWith(".java") && !path.endsWith("OldIds.java")).toList()) {
                    for (String line : Files.readAllLines(file)) {
                        Matcher m = quoted.matcher(line);
                        while (m.find()) {
                            check(file.getFileName().toString(), m.group(1), bad);
                        }
                    }
                }
            }
        }
        for (Gun gun : Gun.values()) {
            check("silah", gun.key(), bad);
        }
        assertEquals(List.of(), bad);
    }

    @Test
    void denetimGercekAdiYakalar() {
        for (String text : List.of("MP5 Taktik", "AK-47", "M4'ün hızı", "Desert Eagle .50", "Vector .45", "RPG-7 Roketi", "RPG Rocket", "yoğun CS2 tipi sis",
                "2x ACOG", "G19 Tactical", "MK14 EBR", "M249 SAW", "AWP Sürgülü", "KT-9", "LM-60", "Titan .50", "kulesavasi:gun_mp5", "acog_2x")) {
            assertTrue(REAL.matcher(text).find(), text);
        }
        for (String text : names().values()) {
            assertFalse(REAL.matcher(text).find(), text);
        }
        for (String text : List.of("Çakmak ve kova", "Takım 4", "7+1 mermili ağır .50 AE tabanca", "Koyu mavi akçaağaç", "K4 M", "MP3, OGG veya WAV")) {
            assertFalse(REAL.matcher(text).find(), text);
        }
    }
}
