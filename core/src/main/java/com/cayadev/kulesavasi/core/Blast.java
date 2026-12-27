package com.cayadev.kulesavasi.core;

import java.util.Locale;

/** Yeni patlayıcı türleri. */
public enum Blast {
    /** Güçlü, ama yalnız zemin ve zayıf blok kırar. */
    BIG,
    /** Oyuncuyu ve TNT'leri savurur, blok kırmaz. */
    PUSH,
    SMOKE,
    FIRE,
    /** Tek bir sağlam bloğu kırar; kapalı gelir. */
    BREACH;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * Patlama merkezinden (dx, dy, dz) uzaklıktaki bir TNT veya varlığa verilecek itki vektörü.
     * Yarıçap dışındaysa sıfır döner.
     */
    public static double[] knockback(double dx, double dy, double dz, double radius, double power) {
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (radius <= 0 || dist >= radius) {
            return new double[] {0, 0, 0};
        }
        double scale = (1.0 - dist / radius) * power;
        if (dist < 1.0e-6) {
            return new double[] {0, scale, 0};
        }
        return new double[] {(dx / dist) * scale, (dy / dist) * scale, (dz / dist) * scale};
    }
}
