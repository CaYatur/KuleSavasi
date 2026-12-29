package com.cayadev.kulesavasi.core.gun;

/**
 * Doldurmanın anları, toplam sürenin payı olarak. Sesler (sunucu) ve el hareketi (istemci) aynı anları kullanır.
 *
 * @param out     eski şarjörün çıktığı an
 * @param in      yeni şarjörün oturduğu an
 * @param chamber sürgü veya kurma kolunun bırakıldığı an, yoksa 2
 */
public record ReloadTimeline(double out, double in, double chamber) {
    public static final double NONE = 2;

    public static ReloadTimeline of(Gun gun, boolean tactical) {
        return switch (gun) {
            case PISTOL, DEAGLE -> tactical ? new ReloadTimeline(0.20, 0.66, NONE) : new ReloadTimeline(0.16, 0.54, 0.80);
            case SNIPER -> tactical ? new ReloadTimeline(0.24, 0.66, NONE) : new ReloadTimeline(0.20, 0.52, 0.82);
            case M249 -> new ReloadTimeline(0.30, 0.58, 0.88);
            case RPG7 -> new ReloadTimeline(NONE, 0.72, NONE);
            default -> tactical ? new ReloadTimeline(0.24, 0.66, NONE) : new ReloadTimeline(0.18, 0.52, 0.80);
        };
    }

    public boolean chambers() {
        return chamber <= 1;
    }
}
