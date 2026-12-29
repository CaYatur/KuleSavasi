package com.cayadev.kulesavasi.core.gun;

/**
 * Mermiyi ilk karşılayan taktik kalkan. Canı {@link #FULL} sayısından değişir, her yer onu okur.
 *
 * <p>0.8.0: Kalkan ilk isabetleri emer; kırılınca hasar verir ve kalkan kapalıyken gelen mermiler
 * doğrudan cana dengeli ve öldürücü hasar uygular.
 * <p>0.9.0: Warzone tarzı Zırh Plakası desteği ({@link #addPoints(double, long)}).
 */
public final class BulletShield {
    /** Dolu kalkanın puanı. 0.10.1'de denge için 100'den 125'e çıktı: çoğu silahta kırmak bir, iki isabet daha ister. */
    public static final double FULL = 125;
    /** Kırıldıktan sonra kısa yavaşlama süresi. */
    public static final int STUNNED = 50;
    /** Kırıldıktan sonra yeniden dolana kadar geçen süre; bu arada mermiler doğrudan cana vurur. */
    public static final int DOWN = 240;
    /** Vurulmadan bu süre geçince dolmaya başlar. */
    public static final int COVER = 120;
    public static final int REFILL = 180;
    /** Kalkan kırıldığı anda candan giden sabit darbe hasarı. */
    public static final float BREAK_DAMAGE = 3.0F;
    /** Kafa vuruşu hasar çarpanı (geriye dönük sabit). */
    public static final double HEADSHOT_MULTIPLIER = 1.45;
    public static final double LIMB_MULTIPLIER = 0.85;
    /** Tek Zırh Plakasının yenilediği kalkan puanı. */
    public static final double ARMOR_PLATE_RESTORE = 50.0;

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

    /** Atölyeden tam dolum: kırık kalkan da hemen dolar. */
    public void refill() {
        points = FULL;
        brokenAt = Long.MIN_VALUE / 2;
    }

    /** Warzone Zırh Plakası: kalkanı hızla doldurur ve kırıksa tekrar devreye alır. */
    public boolean addPoints(double amount, long clock) {
        tick(clock);
        if (points >= FULL - 0.01 && !down(clock)) {
            return false;
        }
        points = Math.min(FULL, points + amount);
        if (points > 0.01) {
            brokenAt = Long.MIN_VALUE / 2;
        }
        return true;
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
