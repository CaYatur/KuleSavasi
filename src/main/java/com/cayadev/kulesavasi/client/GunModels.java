package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.core.gun.Gun;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Birinci şahıs silah modelleri. Dosyalar tools/silah/uret.py ile üretilir; elde, envanterde ve başka oyuncunun
 * elinde görünen model aynı tanımdan çıkar. Birim: 2,5 cm, kaynak tetiğin üstünde namlu ekseninde, namlu -z yönünde.
 */
final class GunModels {
    /** Dörtgen başına sayı: 4 köşe (12), normal (3), doku dikdörtgeni (4). */
    static final int STRIDE = 19;

    record Part(String name, boolean glow, float[] quads, float minY, float maxY) {
    }

    static final class Model {
        final Map<String, float[]> anchors = new HashMap<>();
        final List<Part> parts = new ArrayList<>();

        float[] anchor(String name) {
            return anchors.getOrDefault(name, new float[3]);
        }

        boolean has(String part) {
            return parts.stream().anyMatch(p -> p.name().equals(part));
        }

        float top(String part) {
            float top = -99;
            for (Part p : parts) {
                if (p.name().equals(part)) {
                    top = Math.max(top, p.maxY());
                }
            }
            return top;
        }
    }

    private static final Map<Gun, Model> GUNS = new EnumMap<>(Gun.class);
    private static Model attachments;
    private static Model dummy;

    private GunModels() {
    }

    static Model of(Gun gun) {
        return GUNS.computeIfAbsent(gun, key -> load(key.key()));
    }

    static Model attachments() {
        if (attachments == null) {
            attachments = load("eklenti");
        }
        return attachments;
    }

    /** Hedef kuklası; ayağı yerde, ön yüzü -z. */
    static Model dummy() {
        if (dummy == null) {
            dummy = load("kukla");
        }
        return dummy;
    }

    private static Model load(String name) {
        Model model = new Model();
        Map<String, List<float[]>> quads = new LinkedHashMap<>();
        try (InputStream in = GunModels.class.getResourceAsStream("/assets/kulesavasi/gunmodel/" + name + ".txt")) {
            if (in == null) {
                throw new IOException("silah modeli yok: " + name);
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String part = "body";
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                if (line.startsWith("q ")) {
                    quads.computeIfAbsent(part, key -> new ArrayList<>()).add(numbers(line.substring(2), STRIDE));
                } else if (line.startsWith("p ")) {
                    part = line.substring(2).trim();
                } else if (line.startsWith("a ")) {
                    int space = line.indexOf(' ', 2);
                    model.anchors.put(line.substring(2, space), numbers(line.substring(space + 1), 3));
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        quads.forEach((key, list) -> {
            float[] all = new float[list.size() * STRIDE];
            float min = 99;
            float max = -99;
            for (int i = 0; i < list.size(); i++) {
                float[] quad = list.get(i);
                System.arraycopy(quad, 0, all, i * STRIDE, STRIDE);
                for (int v = 0; v < 4; v++) {
                    min = Math.min(min, quad[v * 3 + 1]);
                    max = Math.max(max, quad[v * 3 + 1]);
                }
            }
            boolean glow = key.endsWith(" glow");
            model.parts.add(new Part(glow ? key.substring(0, key.length() - 5) : key, glow, all, min, max));
        });
        return model;
    }

    private static float[] numbers(String text, int count) {
        String[] words = text.trim().split(" ");
        float[] out = new float[count];
        for (int i = 0; i < count; i++) {
            out[i] = Float.parseFloat(words[i]);
        }
        return out;
    }
}
