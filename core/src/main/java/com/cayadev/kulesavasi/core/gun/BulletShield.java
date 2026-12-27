package com.cayadev.kulesavasi.core.gun;

/**
 * Mermiyi ilk karşılayan 100 puanlık taktik kalkan.
 *
 * <p>0.8.0: Kalkan ilk isabetleri emer; kırılınca hasar verir ve kalkan kapalıyken gelen mermiler
 * doğrudan cana dengeli ve öldürücü hasar uygular (3 kalp alt sınırı kaldırıldı).
 */
public final class BulletShield {
    public static final double FULL = 100;
    /** Kırıldıktan sonra kısa yavaşlama süresi. */
    public static final int STUNNED = 50;
    /** Kırıldıktan sonra yeniden dolana kadar geçen süre; bu arada mermiler doğrudan cana vurur. */
    public static final int DOWN = 240;
    /** Vurulmadan bu süre geçince dolmaya başlar. */
    public static final int COVER = 120;
    public static final int REFILL = 180;
    /** Kalkan kırıldığı anda candan giden sabit darbe hasarı. */
    public static final float BREAK_DAMAGE = 3.0F;
    /** Kafa vuruşu hasar çarpanı. */
    public static final double HEADSHOT_MULTIPLIER = 1.45;

    public enum Hit {
        /** Kalkan kırık: mermi doğrudan cana öldürücü hasar verir. */
        HEALTH,
        /** Kalkan hasarı emdi. */
        SHIELD,
        /** Kalkan bu isabetle kırıldı. */
        BROKEN
    }

    private double points = FULL;
    private long lastHit = Long.MIN_VALUE / 2;
    private long brokenAt = Long.MIN_VALUE / 2;

    public Hit hit(long clock, double shieldDamage) {
        tick(clock);
        if (down(clock)) {
            lastHit = clock;
            return Hit.HEALTH;
        }
        lastHit = clock;
        points -= shieldDamage;
        if (points > 0.001) {
            return Hit.SHIELD;
        }
        points = 0;
        brokenAt = clock;
        return Hit.BROKEN;
    }

    public void tick(long clock) {
        if (points <= 0) {
            if (!down(clock)) {
                points = FULL;
            }
        } else if (points < FULL && clock - lastHit >= COVER) {
            points = Math.min(FULL, points + FULL / REFILL);
        }
    }

    /** Atölyeden dolum: kırık kalkan da hemen dolar. */
    public void refill() {
        points = FULL;
        brokenAt = Long.MIN_VALUE / 2;
    }

    public boolean down(long clock) {
        return clock - brokenAt < DOWN;
    }

    public boolean stunned(long clock) {
        return clock - brokenAt < STUNNED;
    }

    /** Dolu kalkana kalan süre; kırık değilse 0. */
    public int downFor(long clock) {
        return down(clock) ? (int) (DOWN - (clock - brokenAt)) : 0;
    }

    public double points() {
        return points;
    }

    /** Kalkan kırıldığında verilen anlık can hasarı (ölümcül olabilir, alt sınır yok). */
    public static float breakDamage() {
        return BREAK_DAMAGE;
    }
}
