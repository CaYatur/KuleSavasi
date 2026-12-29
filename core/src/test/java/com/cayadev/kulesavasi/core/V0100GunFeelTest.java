package com.cayadev.kulesavasi.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cayadev.kulesavasi.core.gun.AmmoRules;
import com.cayadev.kulesavasi.core.gun.BulletShield;
import com.cayadev.kulesavasi.core.gun.FireClock;
import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.core.gun.GunState;
import com.cayadev.kulesavasi.core.gun.RecoilPattern;
import com.cayadev.kulesavasi.core.gun.ReloadTimeline;
import com.cayadev.kulesavasi.core.gun.SpreadModel;
import org.junit.jupiter.api.Test;

/** 0.10.0: atış hızı, sapma, öldürme süresi ve pompalı fişek hesabı. */
final class V0100GunFeelTest {
    private static int shotsInMinute(Gun gun) {
        FireClock clock = FireClock.client();
        int shots = 0;
        for (int tick = 0; tick < 1200; tick++) {
            while (clock.ready(tick)) {
                clock.fired(tick, gun.ticksPerShot());
                shots++;
            }
        }
        return shots;
    }

    @Test
    void silahlarYazanHizdaAtar() {
        for (Gun gun : Gun.values()) {
            assertEquals(gun.rpm(), shotsInMinute(gun), 2, gun.name());
        }
    }

    @Test
    void ozelAtisGercektenHizlanir() {
        for (Gun gun : Gun.values()) {
            if (gun.rapidSpecial()) {
                assertTrue(gun.ticksPerShot(true) < gun.ticksPerShot() * 0.7, gun.name());
            } else {
                assertEquals(gun.ticksPerShot(), gun.ticksPerShot(true));
            }
        }
    }

    @Test
    void sunucuGecikenAtislariYutmazHileyeIzinVermez() {
        // İstemci tam hızda atar, paketler 2 tick topluca gecikir.
        FireClock client = FireClock.client();
        FireClock server = FireClock.server();
        double interval = Gun.RIFLE.ticksPerShot();
        int sent = 0;
        int taken = 0;
        for (int tick = 0; tick < 200; tick++) {
            if (client.ready(tick)) {
                client.fired(tick, interval);
                sent++;
                int arrives = tick / 3 * 3 + 2;
                if (server.ready(arrives)) {
                    server.fired(arrives, interval);
                    taken++;
                }
            }
        }
        assertEquals(sent, taken);
        // Her tick ateş isteyen hileli istemci yine silahın hızını aşamaz.
        FireClock cheat = FireClock.server();
        int cheated = 0;
        for (int tick = 0; tick < 1200; tick++) {
            for (int i = 0; i < 5; i++) {
                if (cheat.ready(tick)) {
                    cheat.fired(tick, interval);
                    cheated++;
                }
            }
        }
        // Gecikme payı bir kerelik kazançtır, hıza eklenmez.
        assertTrue(cheated <= Gun.RIFLE.rpm() + 3 + FireClock.SERVER_LATE / interval, "hileli atış " + cheated);
    }

    /** Hareketsiz hedefe bütün mermiler isabet ederse kalkan ve 20 canın bitme süresi, saniye. armor: zırhın geçirdiği pay. */
    private static double timeToKill(Gun gun, double armor) {
        BulletShield shield = new BulletShield();
        FireClock clock = FireClock.client();
        double health = 20;
        int rounds = gun.clip();
        for (int tick = 0; tick < 6000; tick++) {
            while (clock.ready(tick) && rounds > 0) {
                clock.fired(tick, gun.ticksPerShot());
                rounds--;
                switch (shield.hit(tick, gun.damage(8))) {
                    case HEALTH -> health -= gun.healthDamage(8, false) * armor;
                    case BROKEN -> {
                        health -= BulletShield.breakDamage() * armor;
                        rounds = gun.clip();
                    }
                    default -> {
                    }
                }
                if (health <= 0) {
                    return tick / 20.0;
                }
                if (rounds == 0) {
                    clock.delay(tick, gun.reload(0));
                    rounds = gun.clip();
                }
            }
        }
        return 300;
    }

    @Test
    void oldurmeSuresiUzunKalir() {
        for (Gun gun : Gun.values()) {
            if (gun.isLauncher()) {
                continue;
            }
            double bare = timeToKill(gun, 1);
            double armored = timeToKill(gun, 0.30);
            System.out.printf("ölçüm %s zırhsız %.1f sn, sağlam zırhlı %.1f sn%n", gun, bare, armored);
            assertTrue(bare >= 1.4, gun + " zırhsız " + bare);
            assertTrue(armored >= 4, gun + " zırhlı " + armored);
        }
    }

    @Test
    void nisangahGercekSapmayiIzler() {
        GunState m4 = GunState.defaultFor(Gun.RIFLE);
        double hip = SpreadModel.degrees(Gun.RIFLE, m4, 0, 0, true, false, false, 0);
        double crouch = SpreadModel.degrees(Gun.RIFLE, m4, 0, 0, true, true, false, 0);
        double ads = SpreadModel.degrees(Gun.RIFLE, m4, 1, 0, true, false, false, 0);
        double run = SpreadModel.degrees(Gun.RIFLE, m4, 0, 0.28, true, false, true, 0);
        double spray = SpreadModel.degrees(Gun.RIFLE, m4, 0, 0, true, false, false, 1);
        assertTrue(ads < crouch * 0.5, "eğilmek nişan almanın yerini tutmaz");
        assertTrue(crouch < hip && hip < spray && spray < run);
        double bloom = 0;
        for (int i = 0; i < 20; i++) {
            bloom = SpreadModel.afterShot(Gun.RIFLE, bloom);
        }
        assertTrue(bloom <= 1);
        assertEquals(0, SpreadModel.decay(bloom, 40), 1e-9);
    }

    @Test
    void fisekBedavaDegil() {
        int credit = 0;
        int boxes = 0;
        for (int shell = 0; shell < Gun.SHOTGUN.clip() * 2; shell++) {
            if (credit == 0) {
                boxes++;
            }
            credit = AmmoRules.spendShell(Gun.SHOTGUN, credit);
        }
        assertEquals(2, boxes);
        assertEquals(0, credit);
    }

    @Test
    void desenVeDoldurmaAnlariTutarli() {
        for (Gun gun : Gun.values()) {
            for (int i = 0; i < 80; i++) {
                assertTrue(Math.abs(RecoilPattern.yaw(gun, i)) <= 1);
                assertTrue(RecoilPattern.pitch(gun, i) > 0.3 && RecoilPattern.pitch(gun, i) <= 1.2);
            }
            for (boolean tactical : new boolean[] {true, false}) {
                ReloadTimeline line = ReloadTimeline.of(gun, tactical);
                assertTrue(line.in() < 1 && (line.out() < line.in() || line.out() > 1), gun.name());
                assertFalse(line.chambers() && line.chamber() < line.in(), gun.name());
            }
        }
    }
}
