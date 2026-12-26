package com.cayadev.kulesavasi.core.gun;

import java.util.Locale;

/** Silahların sayıları. Kalkan hasarı 12 bloğa kadar yakın, 32 bloktan sonra uzak değerdir. */
public enum Gun {
    PISTOL(8, 5, 12, 7, 24, 48, 0),
    RIFLE(11.2, 8, 20, 10, 60, 96, 2),
    SHOTGUN(34, 8, 6, 40, 72, 40, 5),
    SNIPER(25, 34, 4, 44, 70, 160, 3);

    public static final int NEAR = 12;
    public static final int FAR = 32;

    private final double near;
    private final double far;
    private final int clip;
    private final int interval;
    private final int reload;
    private final int range;
    private final double spread;

    Gun(double near, double far, int clip, int interval, int reload, int range, double spread) {
        this.near = near;
        this.far = far;
        this.clip = clip;
        this.interval = interval;
        this.reload = reload;
        this.range = range;
        this.spread = spread;
    }

    public double damage(double distance) {
        double at = Math.clamp((distance - NEAR) / (FAR - NEAR), 0, 1);
        return near + (far - near) * at;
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
        return this == SHOTGUN ? (clip - left) * 12 : reload;
    }

    public int range() {
        return range;
    }

    /** Koşarken veya nişan almadan atışın sapması, derece. Pompalıda saçmanın açıklığı. */
    public double spread() {
        return spread;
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
