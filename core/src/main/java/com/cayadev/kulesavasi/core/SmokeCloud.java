package com.cayadev.kulesavasi.core;

/**
 * Beyaz sis bulutunun yeri ve yaşı. Körlük vermez; görüşü {@link SmokePuffs} yumakları kapatır, içeriden ve dışarıdan aynı ölçüde.
 */
public record SmokeCloud(double x, double y, double z, double radius, int ageTicks, int maxTicks) {
    /** Varsayılan sis yarıçapı (14 blokluk geniş kubbe). */
    public static final double DEFAULT_RADIUS = 14.0;
    /** Varsayılan sis süresi (23 saniye = 460 tick). */
    public static final int DEFAULT_DURATION = 460;

    public boolean expired() {
        return ageTicks >= maxTicks;
    }

    public SmokeCloud ticked() {
        return new SmokeCloud(x, y, z, radius, ageTicks + 1, maxTicks);
    }
}
