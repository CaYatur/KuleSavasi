package com.cayadev.kulesavasi.core.shop;

import java.util.Locale;

/** Takımın raunt boyunca izlediği geliştirme yolu. */
public enum Path {
    /** Jeneratör onarımı 10 saniye, sonra onarım kiti iki kat hızlı. */
    CASTLE,
    /** Şarjör 2 puan, sonra kuşatma topu iki kat hızlı dolar. */
    ATTACK,
    /** Zırh tezgâhı iki kat hızlı, sonra kaldırma 3 saniye. */
    ENDURE;

    public static final int FIRST = 25;
    public static final int SECOND = 50;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Path parse(String text) {
        for (Path path : values()) {
            if (path.key().equals(text)) {
                return path;
            }
        }
        return null;
    }
}
