package com.cayadev.kulesavasi.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cayadev.kulesavasi.core.gun.BulletShield;
import com.cayadev.kulesavasi.core.gun.BulletShield.Hit;
import com.cayadev.kulesavasi.core.gun.Gun;
import org.junit.jupiter.api.Test;

class GunTest {
    /** Tek kişinin aralıksız atışında kaçıncı isabette kırılır. */
    private static int shots(Gun gun, double distance) {
        BulletShield shield = new BulletShield();
        for (int i = 1; i < 100; i++) {
            if (shield.hit((long) (i - 1) * gun.interval(), gun.damage(distance)) == Hit.BROKEN) {
                return i;
            }
        }
        return -1;
    }

    @Test
    void tablodakiIsabetSayilari() {
        assertEquals(13, shots(Gun.PISTOL, 5));
        assertEquals(20, shots(Gun.PISTOL, 40));
        assertEquals(9, shots(Gun.RIFLE, 5));
        assertEquals(13, shots(Gun.RIFLE, 40));
        assertEquals(3, shots(Gun.SHOTGUN, 5));
        assertEquals(13, shots(Gun.SHOTGUN, 40));
        assertEquals(4, shots(Gun.SNIPER, 5));
        assertEquals(3, shots(Gun.SNIPER, 40));
    }

    @Test
    void dortSaniyedenOnceKirilmaz() {
        BulletShield shield = new BulletShield();
        for (int tick = 0; tick < 80; tick++) {
            assertEquals(Hit.SHIELD, shield.hit(tick, 34));
        }
        assertEquals(Hit.BROKEN, shield.hit(80, 1));
        assertTrue(shield.stunned(150));
        assertEquals(Hit.BLUNT, shield.hit(479, 100));
        shield.tick(480);
        assertEquals(100, shield.points());
        assertEquals(Hit.SHIELD, shield.hit(481, 34));
    }

    @Test
    void siperdeDolar() {
        BulletShield shield = new BulletShield();
        shield.hit(0, 60);
        for (int tick = 1; tick < 160; tick++) {
            shield.tick(tick);
        }
        assertEquals(40, shield.points());
        for (int tick = 160; tick < 280; tick++) {
            shield.tick(tick);
        }
        assertEquals(100, shield.points());
    }

    @Test
    void mermiUcKalbinAltinaIndirmez() {
        assertEquals(4, BulletShield.wound(20));
        assertEquals(1, BulletShield.wound(7));
        assertEquals(0, BulletShield.wound(5));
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
