package com.cayadev.kulesavasi.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Yazılardaki %s sayısı ile kodun verdiği değer sayısı. Az değer verilince oyun yazıyı "%s %s" diye ham gösterir
 * (0.10.0'da ikmal sandığının indiği yer böyle görünüyordu).
 */
class LangPlaceholderTest {
    private static final Pattern TOKEN = Pattern.compile("%(?:(\\d+)\\$)?([A-Za-z%]|$)");
    private static final Pattern LANG = Pattern.compile("^\\s*\"((?:[^\"\\\\]|\\\\.)*)\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"", Pattern.MULTILINE);
    private static final Pattern KEY = Pattern.compile("\"((?:kulesavasi|item|block|key|entity|tooltip)\\.[a-z0-9_.]*[a-z0-9_])\"");
    /** Bir anahtar ya da koşula göre seçilen birkaç anahtar; içinde başka yazı yok. */
    private static final Pattern PLAIN = Pattern.compile("(?:[^\"]*\\?\\s*)?\"[^\"]*\"(?:\\s*:\\s*(?:[^\"]*\\?\\s*)?\"[^\"]*\")*", Pattern.DOTALL);
    /** Yazı üreten çağrılar: anahtardan sonra gelen her şey yazının değeridir. */
    private static final Pattern CALL = Pattern.compile("\\b(translatable|tr|fail|log\\.add)\\(");

    private static Path root() {
        for (Path at = Path.of("").toAbsolutePath(); at != null; at = at.getParent()) {
            if (Files.isDirectory(at.resolve("src/main/resources/assets/kulesavasi/lang"))) {
                return at;
            }
        }
        throw new IllegalStateException("proje klasörü bulunamadı");
    }

    private static Map<String, String> lang(String name) throws Exception {
        Map<String, String> out = new TreeMap<>();
        Matcher m = LANG.matcher(Files.readString(root().resolve("src/main/resources/assets/kulesavasi/lang/" + name + ".json")));
        while (m.find()) {
            out.put(m.group(1), m.group(2));
        }
        return out;
    }

    /** Yazının istediği değer sayısı; oyunun çözemeyeceği bir işaret varsa -1. */
    static int needs(String text) {
        int plain = 0;
        int most = 0;
        Matcher m = TOKEN.matcher(text);
        while (m.find()) {
            if (m.group().equals("%%")) {
                continue;
            }
            if (!"s".equals(m.group(2))) {
                return -1;
            }
            most = Math.max(most, m.group(1) == null ? ++plain : Integer.parseInt(m.group(1)));
        }
        return most > 0 && TOKEN.matcher(text).replaceAll("").contains("%") ? -1 : most;
    }

    /** Açılan parantezin en üst düzeydeki değerleri. */
    static List<String> arguments(String code, int open) {
        List<String> out = new ArrayList<>();
        StringBuilder now = new StringBuilder();
        int depth = 0;
        char quote = 0;
        for (int i = open; i < code.length(); i++) {
            char c = code.charAt(i);
            if (quote != 0) {
                now.append(c);
                if (c == '\\') {
                    now.append(code.charAt(++i));
                } else if (c == quote) {
                    quote = 0;
                }
                continue;
            }
            if (c == '"' || c == '\'') {
                quote = c;
            } else if (c == '(' || c == '[' || c == '{') {
                if (depth++ == 0) {
                    continue;
                }
            } else if (c == ')' || c == ']' || c == '}') {
                if (--depth == 0) {
                    break;
                }
            } else if (c == ',' && depth == 1) {
                out.add(now.toString().strip());
                now.setLength(0);
                continue;
            }
            now.append(c);
        }
        if (!now.toString().isBlank()) {
            out.add(now.toString().strip());
        }
        return out;
    }

    /** Koddaki çağrılarla yazıları karşılaştırır, uymayanları döndürür. */
    static List<String> mismatches(String file, String code, Map<String, String> texts) {
        List<String> bad = new ArrayList<>();
        code = code.replaceAll("(?m)^\\s*(\\*|//|/\\*\\*).*$", "");
        Matcher call = CALL.matcher(code);
        while (call.find()) {
            List<String> args = arguments(code, call.end() - 1);
            for (int i = 0; i < args.size(); i++) {
                if (!args.get(i).contains("\"kulesavasi.") || !PLAIN.matcher(args.get(i)).matches()) {
                    continue;
                }
                // Maç kaydında anahtardan sonraki ilk değer yerdir, yazıya girmez.
                int given = args.size() - i - 1 - (call.group(1).equals("log.add") ? 1 : 0);
                Matcher key = KEY.matcher(args.get(i));
                List<String> keys = new ArrayList<>();
                while (key.find()) {
                    keys.add(key.group(1));
                }
                for (String name : keys) {
                    String text = texts.get(name);
                    int needs = text == null ? 0 : needs(text);
                    if (text == null) {
                        bad.add(file + ": " + name + " yazısı yok");
                    } else if (needs < 0 && given > 0 || needs > given || keys.size() == 1 && needs < given) {
                        bad.add(file + ": " + name + " " + needs + " değer istiyor, kod " + given + " veriyor");
                    }
                }
                break;
            }
        }
        return bad;
    }

    @Test
    void ikiDildekiYazilarAyniSayidaDegerIster() throws Exception {
        Map<String, String> tr = lang("tr_tr");
        Map<String, String> en = lang("en_us");
        assertEquals(tr.keySet(), en.keySet());
        assertTrue(tr.size() > 1000);
        List<String> bad = new ArrayList<>();
        tr.forEach((key, text) -> {
            if (needs(text) != needs(en.get(key))) {
                bad.add(key + ": " + text + " | " + en.get(key));
            }
        });
        assertEquals(List.of(), bad);
    }

    @Test
    void kodYazininIstedigiKadarDegerVerir() throws Exception {
        List<String> bad = new ArrayList<>();
        int files = 0;
        try (Stream<Path> all = Files.walk(root().resolve("src/main/java"))) {
            for (Path file : all.filter(path -> path.toString().endsWith(".java")).toList()) {
                files++;
                for (String name : List.of("tr_tr", "en_us")) {
                    bad.addAll(mismatches(name + " " + file.getFileName(), Files.readString(file), lang(name)));
                }
            }
        }
        assertTrue(files > 50);
        assertEquals(List.of(), bad);
    }

    /** Anahtarı çalışırken birleştirilen yazılar; kodun verdiği değer sayısı burada elle yazılıdır. */
    @Test
    void anahtariSonradanKurulanYazilar() throws Exception {
        Map<String, Integer> given = Map.of("kulesavasi.gained.", 3, "kulesavasi.stat.", 1, "kulesavasi.phase.", 0, "kulesavasi.firemode.", 0,
                "kulesavasi.attach.", 0, "kulesavasi.gun.class.", 0, "kulesavasi.sheet.stat.", 0, "kulesavasi.dmg.zone.", 0);
        for (String name : List.of("tr_tr", "en_us")) {
            Map<String, String> texts = lang(name);
            for (Map.Entry<String, Integer> group : given.entrySet()) {
                List<String> keys = texts.keySet().stream().filter(key -> key.startsWith(group.getKey())
                        && (group.getKey().equals("kulesavasi.attach.") || key.indexOf('.', group.getKey().length()) < 0)).toList();
                assertTrue(!keys.isEmpty(), group.getKey());
                for (String key : keys) {
                    int needs = needs(texts.get(key));
                    assertTrue(needs >= 0 && needs <= group.getValue(), key + ": " + texts.get(key));
                }
            }
            for (Reason reason : Reason.values()) {
                int needs = needs(texts.getOrDefault(reason.key(), ""));
                assertTrue(needs == 0 || needs == 1 && (reason == Reason.BANNED || reason == Reason.BANNED_COMMAND), reason.key());
            }
        }
    }

    @Test
    void denetimEksikDegeriYakalar() {
        Map<String, String> texts = Map.of("kulesavasi.a", "indi: %s %s %s", "kulesavasi.b", "bitti", "kulesavasi.c", "%s aldı (%%%s)");
        assertEquals(1, mismatches("x", "Component.translatable(\"kulesavasi.a\", crate.x, f(1, 2))", texts).size());
        assertEquals(0, mismatches("x", "Component.translatable(\"kulesavasi.a\", crate.x, f(1, 2), \"b, c)\")", texts).size());
        assertEquals(0, mismatches("x", "Component.translatable(ok ? \"kulesavasi.b\" : \"kulesavasi.c\", who, n)", texts).size());
        assertEquals(1, mismatches("x", "Component.translatable(\"kulesavasi.b\", who)", texts).size());
        assertEquals(1, mismatches("x", "Component.translatable(\"kulesavasi.yok\")", texts).size());
        assertEquals(-1, needs("%s puan, %d kişi"));
    }
}
