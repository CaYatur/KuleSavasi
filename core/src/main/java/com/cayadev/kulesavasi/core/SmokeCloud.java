package com.cayadev.kulesavasi.core;

/**
 * CS2 tarzı hacimsel beyaz sis bulutu. Körlük (Blindness) vermez; içine giren oyuncuda
 * yoğun beyaz-gri sis oluşturur.
 */
public record SmokeCloud(double x, double y, double z, double radius, int ageTicks, int maxTicks) {
    /** Varsayılan sis yarıçapı (blok). */
    public static final double DEFAULT_RADIUS = 10.0;
    /** Varsayılan sis süresi (20 saniye = 400 tick). */
    public static final int DEFAULT_DURATION = 400;

    public boolean expired() {
        return ageTicks >= maxTicks;
    }

    /** Bulutun şu anki etkili yarıçapı: ilk 1.2 saniyede şişer, son 2.5 saniyede dağılır. */
    public double currentRadius() {
        if (maxTicks <= 0 || ageTicks >= maxTicks) {
            return 0;
        }
        double expand = Math.min(1.0, (ageTicks + 1) / 24.0);
        int left = maxTicks - ageTicks;
        double fade = Math.min(1.0, left / 50.0);
        return radius * (0.25 + 0.75 * expand) * Math.sqrt(fade);
    }

    /** Verilen kamera konumu için 0..1 arası sis yoğunluğu (merkeze yaklaştıkça 1'e çıkar). */
    public float densityAt(double px, double py, double pz) {
        double r = currentRadius();
        if (r <= 0.1) {
            return 0F;
        }
        double dx = px - x;
        double dy = (py - (y + r * 0.25)) * 1.15;
        double dz = pz - z;
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (dist >= r) {
            return 0F;
        }
        double t = 1.0 - dist / r;
        int left = maxTicks - ageTicks;
        double fade = Math.min(1.0, left / 50.0);
        // İçeride hızla yoğunlaşan yumuşak eğri (CS2 sis hissi).
        return (float) Math.clamp(Math.pow(t, 0.55) * fade, 0.0, 1.0);
    }

    public SmokeCloud ticked() {
        return new SmokeCloud(x, y, z, radius, ageTicks + 1, maxTicks);
    }
}
