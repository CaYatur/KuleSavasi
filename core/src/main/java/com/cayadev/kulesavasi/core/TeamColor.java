package com.cayadev.kulesavasi.core;

import java.util.Locale;
import java.util.Optional;

/** Sekiz takım rengi. */
public enum TeamColor {
    RED("kirmizi", "Kırmızı", 0xD8322B),
    BLUE("mavi", "Mavi", 0x2F5BD8),
    GREEN("yesil", "Yeşil", 0x3FA535),
    YELLOW("sari", "Sarı", 0xF2C81E),
    PURPLE("mor", "Mor", 0x8B3FC4),
    AQUA("turkuaz", "Turkuaz", 0x2BB8C9),
    GOLD("turuncu", "Turuncu", 0xEE7A1B),
    GRAY("gri", "Gri", 0x8A9096);

    private final String key;
    private final String defaultName;
    private final int rgb;

    TeamColor(String key, String defaultName, int rgb) {
        this.key = key;
        this.defaultName = defaultName;
        this.rgb = rgb;
    }

    /** Komutlarda ve dil dosyasında kullanılan ad. */
    public String key() {
        return key;
    }

    /** Yeni takım açılırken kullanılan varsayılan ad. */
    public String defaultName() {
        return defaultName;
    }

    public int rgb() {
        return rgb;
    }

    /** Hem Türkçe anahtarı hem eski eklentideki İngilizce adı kabul eder. */
    public static Optional<TeamColor> parse(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        for (TeamColor color : values()) {
            if (color.key.equals(lower) || color.name().toLowerCase(Locale.ROOT).equals(lower)) {
                return Optional.of(color);
            }
        }
        return Optional.empty();
    }
}
