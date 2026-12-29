package com.cayadev.kulesavasi.core.gun;

/**
 * Merminin gerçek sapması. Sunucu atışı, istemci nişangâhı aynı hesapla çizer; ekranda görülen neyse odur.
 */
public final class SpreadModel {
    /** Koşu dışı yürüme hızı, blok/tick. */
    private static final double WALK = 0.216;
    public static final double CROUCH = 0.72;

    private SpreadModel() {
    }

    /**
     * @param ads   nişana geçiş, 0 kalça .. 1 tam nişan
     * @param speed yatay hız, blok/tick
     * @param bloom taramayla açılma, 0..1
     * @return sapmanın yarıçapı, derece
     */
    public static double degrees(Gun gun, GunState state, double ads, double speed, boolean onGround,
                                 boolean crouching, boolean sprinting, double bloom) {
        double move = Math.min(1.0, Math.max(0, speed) / WALK);
        double hip = state.effectiveHipSpread(gun) * (1 + 0.45 * move) * (crouching ? CROUCH : 1) * (sprinting ? 1.35 : 1) * (onGround ? 1 : 1.5);
        hip += state.effectiveHipSpread(gun) * 0.45 * bloom;
        double aim = state.effectiveAdsSpread(gun) * (1 + 0.40 * move) * (crouching ? 0.85 : 1) * (onGround ? 1 : 2.2);
        aim += state.effectiveAdsSpread(gun) * 0.7 * bloom;
        double at = Math.clamp(ads, 0, 1);
        return hip + (aim - hip) * at * at * (3 - 2 * at);
    }

    public static double afterShot(Gun gun, double bloom) {
        return Math.min(1.0, bloom + switch (gun.weaponClass()) {
            case SMG -> 0.10;
            case RIFLE, LMG -> 0.15;
            case PISTOL, DMR -> 0.28;
            default -> 0.5;
        });
    }

    /** Bir tick sonra kalan açılma. */
    public static double decay(double bloom) {
        return decay(bloom, 1);
    }

    public static double decay(double bloom, double ticks) {
        double left = bloom * Math.pow(0.86, ticks) - 0.012 * ticks;
        return left < 0.001 ? 0 : left;
    }
}
