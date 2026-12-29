package com.cayadev.kulesavasi.core.gun;

import com.cayadev.kulesavasi.core.gun.BallisticsMath.HitZone;

/**
 * Bir isabetin ne kadar vurduğu. Sunucu hasarı buradan hesaplar, menü ve eşya açıklaması aynı sayıyı yazar;
 * ekranda görünen sayı ile oyundaki hasar hiçbir zaman ayrılmaz.
 */
public final class DamageTable {
    /** Roket tam merkezde bu kadar can götürür; uzaklaştıkça düzgün azalır ve {@link #ROCKET_REACH} blokta biter. */
    public static final double ROCKET = 20.0;
    public static final double ROCKET_REACH = 9.0;

    private DamageTable() {
    }

    /** Kalkana isabet bölgesi çarpanı. */
    public static double shieldZone(HitZone zone) {
        return switch (zone) {
            case HEAD -> BulletShield.HEADSHOT_MULTIPLIER;
            case BODY -> 1.0;
            case LIMB -> BulletShield.LIMB_MULTIPLIER;
        };
    }

    /** Tek merminin (pompalıda tek saçmanın) kalkandan götürdüğü puan. */
    public static double shield(Gun gun, double distance, HitZone zone) {
        return gun.damage(distance) * shieldZone(zone) / gun.pellets();
    }

    /** Tek merminin (pompalıda tek saçmanın) zırhsız oyuncudan götürdüğü can; 2 can bir kalptir. */
    public static double health(Gun gun, double distance, HitZone zone) {
        return gun.healthDamage(distance, zone) / gun.pellets();
    }

    /** Dolu kalkanı kıran atış sayısı; pompalıda bütün saçmaların değdiği varsayılır. */
    public static int shotsToBreak(Gun gun, double distance, HitZone zone) {
        return (int) Math.ceil(BulletShield.FULL / (shield(gun, distance, zone) * gun.pellets()) - 1e-6);
    }
}
