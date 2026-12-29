package com.cayadev.kulesavasi.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cayadev.kulesavasi.core.gun.BallisticsMath.HitZone;
import com.cayadev.kulesavasi.core.gun.BulletShield;
import com.cayadev.kulesavasi.core.gun.DamageTable;
import com.cayadev.kulesavasi.core.gun.FireClock;
import com.cayadev.kulesavasi.core.gun.Gun;
import org.junit.jupiter.api.Test;

/** 0.10.1: arkadaşlarla ilk oyunda çıkan hatalar. */
final class V0101PlaytestTest {
    @Test
    void agTakilincaBirikenAtislarYutulmaz() {
        for (Gun gun : new Gun[] {Gun.RIFLE, Gun.VECTOR, Gun.M249, Gun.PISTOL}) {
            FireClock client = FireClock.client();
            FireClock server = FireClock.server();
            int sent = 0;
            int taken = 0;
            int waiting = 0;
            int held = 0;
            int lost = 0;
            for (int tick = 0; tick < 400; tick++) {
                while (client.ready(tick)) {
                    client.fired(tick, gun.ticksPerShot());
                    sent++;
                    waiting++;
                }
                // Bekletilen atışlar her tick sırası geldikçe çıkar.
                while (server.release(tick)) {
                    server.fired(tick, gun.ticksPerShot());
                    taken++;
                }
                // Her üç saniyede bir ağ yarım saniye susar, sonra hepsi birden gelir.
                if (tick % 60 < 10) {
                    continue;
                }
                for (; waiting > 0; waiting--) {
                    if (server.ready(tick)) {
                        server.fired(tick, gun.ticksPerShot());
                        taken++;
                    } else if (server.hold(tick, gun.ticksPerShot())) {
                        held++;
                    } else {
                        lost++;
                    }
                }
            }
            assertEquals(0, lost, gun.name());
            assertTrue(sent - taken <= 14, gun.name() + " " + sent + " atıldı, " + taken + " sayıldı, " + held + " bekledi");
        }
    }

    /** İçerideki dışarıyı ne kadar seçiyorsa dışarıdaki de içeriyi o kadar seçer. */
    @Test
    void sisIkiTarafaEsittir() {
        for (int seed = 0; seed < 6; seed++) {
            SmokeCloud cloud = new SmokeCloud(100 + seed * 7.3, 64, -40 + seed * 3.1, SmokeCloud.DEFAULT_RADIUS, 0, SmokeCloud.DEFAULT_DURATION);
            double total = 0;
            int pairs = 0;
            for (int age : new int[] {12, 60, 300, 420}) {
                for (int i = 0; i < 40; i++) {
                    double a = i * 0.61;
                    double in = i % 10;
                    double out = 15 + i % 7;
                    double ax = cloud.x() + Math.cos(a) * in;
                    double az = cloud.z() + Math.sin(a) * in;
                    double bx = cloud.x() + Math.cos(a + 0.4) * out;
                    double bz = cloud.z() + Math.sin(a + 0.4) * out;
                    double there = SmokePuffs.clarity(cloud, age, ax, 65.6, az, bx, 65.6, bz);
                    double back = SmokePuffs.clarity(cloud, age, bx, 65.6, bz, ax, 65.6, az);
                    if (age >= 60) {
                        assertEquals(there, back, 0.35, "yaş " + age + " çift " + i);
                    }
                    total += Math.abs(there - back);
                    pairs++;
                }
            }
            assertTrue(total / pairs < 0.03, "ortalama fark " + total / pairs);
        }
    }

    @Test
    void sisOrtadaGorusuKapatirSonundaAcar() {
        SmokeCloud cloud = new SmokeCloud(0, 64, 0, SmokeCloud.DEFAULT_RADIUS, 0, SmokeCloud.DEFAULT_DURATION);
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12;
            assertTrue(SmokePuffs.clarity(cloud, 60, Math.cos(a) * 16, 65.6, Math.sin(a) * 16, -Math.cos(a) * 16, 65.6, -Math.sin(a) * 16) < 0.02, "sisin içinden görünen yön " + i);
        }
        assertEquals(0, SmokePuffs.fill(cloud, SmokeCloud.DEFAULT_DURATION, new float[SmokePuffs.COUNT * SmokePuffs.STRIDE], 0));
    }

    /** Kalkan 125 oldu: kırmak bir iki isabet daha ister, tek silah bile tek atışta kıramaz. */
    @Test
    void kalkanBirazDahaDayanir() {
        assertEquals(125, BulletShield.FULL);
        int[][] near = {{Gun.PISTOL.ordinal(), 9}, {Gun.DEAGLE.ordinal(), 4}, {Gun.MP5.ordinal(), 10}, {Gun.VECTOR.ordinal(), 14}, {Gun.RIFLE.ordinal(), 7},
                {Gun.AK47.ordinal(), 6}, {Gun.SHOTGUN.ordinal(), 2}, {Gun.MK14.ordinal(), 4}, {Gun.SNIPER.ordinal(), 2}, {Gun.M249.ordinal(), 8}};
        for (int[] row : near) {
            Gun gun = Gun.values()[row[0]];
            assertEquals(row[1], DamageTable.shotsToBreak(gun, 5, HitZone.BODY), gun.name());
            BulletShield shield = new BulletShield();
            int shots = 0;
            BulletShield.Hit hit;
            do {
                hit = shield.hit(shots++, DamageTable.shield(gun, 5, HitZone.BODY) * gun.pellets());
            } while (hit == BulletShield.Hit.SHIELD);
            assertEquals(row[1], shots, gun + " yazan sayı oyundakiyle aynı");
        }
    }

    @Test
    void yazanHasarSunucununHesabidir() {
        for (Gun gun : Gun.values()) {
            for (double distance : new double[] {3, 12, 20, 32, 80}) {
                assertEquals(gun.damage(distance), DamageTable.shield(gun, distance, HitZone.BODY) * gun.pellets(), 1e-9);
                assertEquals(gun.damage(distance) * 1.45, DamageTable.shield(gun, distance, HitZone.HEAD) * gun.pellets(), 1e-9);
                assertEquals(gun.healthDamage(distance, HitZone.LIMB), DamageTable.health(gun, distance, HitZone.LIMB) * gun.pellets(), 1e-6);
            }
        }
    }
}
