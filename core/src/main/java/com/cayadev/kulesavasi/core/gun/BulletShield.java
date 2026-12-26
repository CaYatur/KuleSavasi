package com.cayadev.kulesavasi.core.gun;

/** Yalnız mermiyi durduran 100 puanlık kalkan. Mermi önce bunu kırar, kırınca en çok iki kalp götürür. */
public final class BulletShield {
    public static final double FULL = 100;
    /** Dolu kalkan ilk isabetten bu süre geçmeden kırılmaz. */
    public static final int LASTS = 80;
    /** Kırıldıktan sonra yavaş ve altın elmasız kalınan süre. */
    public static final int STUNNED = 80;
    /** Kırıldıktan sonra yeniden dolana kadar geçen süre; bu arada mermi zarar vermez. */
    public static final int DOWN = 400;
    /** Vurulmadan bu süre geçince dolmaya başlar. */
    public static final int COVER = 160;
    public static final int REFILL = 200;
    public static final float DAMAGE = 4;
    /** Mermi canı bunun altına indiremez. */
    public static final float FLOOR = 6;

    public enum Hit {
        /** Kalkan kırık: mermi yalnız iter. */
        BLUNT, SHIELD, BROKEN
    }

    private double points = FULL;
    private long firstHit;
    private long lastHit = Long.MIN_VALUE / 2;
    private long brokenAt = Long.MIN_VALUE / 2;

    public Hit hit(long clock, double damage) {
        tick(clock);
        if (down(clock)) {
            return Hit.BLUNT;
        }
        if (points >= FULL) {
            firstHit = clock;
        }
        lastHit = clock;
        points -= damage;
        // Kesirli hasarlar toplanınca kalan toz bir isabet daha istemesin.
        if (points > 0.001) {
            return Hit.SHIELD;
        }
        if (clock - firstHit < LASTS) {
            points = 1;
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

    private boolean down(long clock) {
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

    /** Kırılan kalkanın candan götüreceği. */
    public static float wound(float health) {
        return Math.max(0, Math.min(DAMAGE, health - FLOOR));
    }
}
