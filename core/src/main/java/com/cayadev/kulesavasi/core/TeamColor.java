package com.cayadev.kulesavasi.core;

import java.util.Locale;
import java.util.Optional;

/** Eski eklentideki sekiz takım rengi. */
public enum TeamColor {
    RED("kirmizi", 0xD8322B),
    BLUE("mavi", 0x2F5BD8),
    GREEN("yesil", 0x3FA535),
    YELLOW("sari", 0xF2C81E),
    PURPLE("mor", 0x8B3FC4),
    AQUA("turkuaz", 0x2BB8C9),
    GOLD("turuncu", 0xEE7A1B),
    GRAY("gri", 0x8A9096);

    private final String key;
    private final int rgb;

    TeamColor(String key, int rgb) {
        this.key = key;
        this.rgb = rgb;
    }

    /** Komutlarda ve dil dosyasında kullanılan ad. */
    public String key() {
        return key;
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
