package com.cayadev.kulesavasi.core.gun;

import java.util.Locale;

/**
 * Silahların sayıları.
 *
 * <p>Kalkan hasarı 12 bloğa kadar yakın, 32 bloktan sonra uzak değerdir. Kalkan kırıldıktan sonra
 * {@link #healthDamage(double, boolean)} ile dengeli öldürücü can hasarı uygulanır (~4-6 sn TTK).
 */
public enum Gun {
    PISTOL(13, 8, 3.6, 2.4, 12, 7, 24, 52, 1.4, 0.35),
    RIFLE(19, 13, 4.6, 3.4, 24, 8, 52, 104, 2.2, 0.25),
    SHOTGUN(52, 14, 11.0, 3.0, 6, 34, 64, 44, 5.2, 0.65),
    SNIPER(48, 62, 11.0, 14.0, 5, 40, 66, 176, 3.4, 0.08);

    public static final int NEAR = 12;
    public static final int FAR = 32;

    private final double near;
    private final double far;
    private final double hpNear;
    private final double hpFar;
    private final int clip;
    private final int interval;
    private final int reload;
    private final int range;
    private final double spread;
    private final double adsSpreadFactor;

    Gun(double near, double far, double hpNear, double hpFar, int clip, int interval, int reload, int range, double spread, double adsSpreadFactor) {
        this.near = near;
        this.far = far;
        this.hpNear = hpNear;
        this.hpFar = hpFar;
        this.clip = clip;
        this.interval = interval;
        this.reload = reload;
        this.range = range;
        this.spread = spread;
        this.adsSpreadFactor = adsSpreadFactor;
    }

    /** Kalkan hasarı (mesafeye göre). */
    public double damage(double distance) {
        double at = Math.clamp((distance - NEAR) / (FAR - NEAR), 0, 1);
        return near + (far - near) * at;
    }

    /** Kalkan kırıkken doğrudan cana uygulanan öldürücü hasar. */
    public float healthDamage(double distance, boolean headshot) {
        double at = Math.clamp((distance - NEAR) / (FAR - NEAR), 0, 1);
        double base = hpNear + (hpFar - hpNear) * at;
        if (headshot) {
            base *= BulletShield.HEADSHOT_MULTIPLIER;
        }
        return (float) base;
    }

    public int clip() {
        return clip;
    }

    /** İki atış arası, tick. */
    public int interval() {
        return interval;
    }

    /** Eksik mermiyi doldurma süresi. Pompalı fişek fişek dolar. */
    public int reload(int left) {
        return this == SHOTGUN ? Math.max(12, (clip - left) * 11) : reload;
    }

    public int range() {
        return range;
    }

    /** Nişan almadan atışın sapması, derece. */
    public double spread() {
        return spread;
    }

    /** Nişan alırken (ADS) sapma çarpanı. */
    public double adsSpread() {
        return spread * adsSpreadFactor;
    }

    /** Oyuncunun seçtiği uzun silahlardan mı. */
    public boolean primary() {
        return this != PISTOL;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Gun parse(String text) {
        for (Gun gun : values()) {
            if (gun.key().equals(text)) {
                return gun;
            }
        }
        return null;
    }
}
