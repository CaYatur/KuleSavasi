package com.cayadev.kulesavasi.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cayadev.kulesavasi.core.gun.BulletShield;
import com.cayadev.kulesavasi.core.gun.BulletShield.Hit;
import com.cayadev.kulesavasi.core.gun.Gun;
import org.junit.jupiter.api.Test;

final class GunTest {
    private static int shots(Gun gun, double distance) {
        BulletShield shield = new BulletShield();
        for (int n = 1; n <= 40; n++) {
            if (shield.hit(n * 20, gun.damage(distance)) == Hit.BROKEN) {
                return n;
            }
        }
        return -1;
    }

    @Test
    void silahlarKalkaniDengeliIsabetleKirar() {
        assertTrue(shots(Gun.PISTOL, 5) > 0 && shots(Gun.PISTOL, 5) < shots(Gun.PISTOL, 40));
        assertTrue(shots(Gun.RIFLE, 5) > 0 && shots(Gun.RIFLE, 5) < shots(Gun.RIFLE, 40));
        assertTrue(shots(Gun.SHOTGUN, 5) <= 4 && shots(Gun.SHOTGUN, 5) < shots(Gun.SHOTGUN, 40));
        assertTrue(shots(Gun.SNIPER, 40) <= 4);
    }

    @Test
    void kalkanKirilincaOlumculCanHasariVerir() {
        BulletShield shield = new BulletShield();
        assertEquals(Hit.SHIELD, shield.hit(0, 60));
        assertEquals(Hit.BROKEN, shield.hit(10, BulletShield.FULL - 60));
        assertTrue(shield.stunned(30));
        // Kalkan kırıkken gelen mermiler doğrudan ölümcül can hasarı (Hit.HEALTH) vurur (#9).
        assertEquals(Hit.HEALTH, shield.hit(100, 30));
        shield.tick(10 + BulletShield.DOWN);
        assertEquals(BulletShield.FULL, shield.points());
        assertEquals(Hit.SHIELD, shield.hit(10 + BulletShield.DOWN + 1, 34));
    }

    @Test
    void siperdeDolar() {
        BulletShield shield = new BulletShield();
        shield.hit(0, 60);
        for (int tick = 1; tick < BulletShield.COVER; tick++) {
            shield.tick(tick);
        }
        assertEquals(BulletShield.FULL - 60, shield.points());
        for (int tick = BulletShield.COVER; tick < BulletShield.COVER + BulletShield.REFILL + 5; tick++) {
            shield.tick(tick);
        }
        assertEquals(BulletShield.FULL, shield.points());
    }

    @Test
    void kafaVurusuVeAdsDagilimi() {
        double body = Gun.RIFLE.healthDamage(15, false);
        double head = Gun.RIFLE.healthDamage(15, true);
        assertTrue(body > 0);
        assertTrue(head > body * 1.4);
        assertTrue(Gun.RIFLE.adsSpread() < Gun.RIFLE.spread());
        assertTrue(Gun.SNIPER.adsSpread() < Gun.SNIPER.spread());
    }

    @Test
    void rafTakimaMermiUretir() {
        PlayerState player = new PlayerState(java.util.UUID.randomUUID(), "a", TeamColor.RED);
        Rules rules = new Rules();
        for (int i = 0; i < 5; i++) {
            player.supply(rules.clipMax);
        }
        assertEquals(3, player.takeRack());
        assertEquals(0, player.takeRack());
        assertEquals(Gun.RIFLE, player.gun());
    }
}
