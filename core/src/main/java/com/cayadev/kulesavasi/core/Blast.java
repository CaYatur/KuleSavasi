package com.cayadev.kulesavasi.core;

import java.util.Locale;

/** Yeni patlayıcı türleri. */
public enum Blast {
    /** Güçlü, ama yalnız zemin ve zayıf blok kırar. */
    BIG,
    /** Oyuncuyu savurur, blok kırmaz. */
    PUSH,
    SMOKE,
    FIRE,
    /** Tek bir sağlam bloğu kırar; kapalı gelir. */
    BREACH;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
