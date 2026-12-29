package com.cayadev.kulesavasi.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cayadev.kulesavasi.core.gun.BallisticsMath.HitZone;
import com.cayadev.kulesavasi.core.gun.ArmorWear;
import com.cayadev.kulesavasi.core.gun.BallisticsMath;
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

    /** Takım setinin parçaları: miğfer, göğüslük, pantolon, bot (elmasla aynı). */
    private static final int[] SET = {363, 528, 495, 429};

    /**
     * 5 dakikalık dövüş: planın varsayımıyla 200 gövde isabeti eşit aralıkla gelir (yavaş silahlarda atabildiği kadar).
     *
     * @return {kırılma sayısı, bir setin dayandığı dövüş}
     */
    private static double[] fight(Gun gun, boolean old) {
        int length = 5 * 60 * 20;
        int hits = (int) Math.min(200, length / Math.max(gun.ticksPerShot(), 1) / 2);
        double full = old ? 100 : BulletShield.FULL;
        BulletShield shield = new BulletShield();
        int breaks = 0;
        int toHealth = 0;
        for (int i = 0; i < hits; i++) {
            // Eski kalkan 100 puandı; aynı hesap için hasar orana çevrilir.
            switch (shield.hit((long) i * length / hits, DamageTable.shield(gun, 8, BallisticsMath.HitZone.BODY) * gun.pellets() * BulletShield.FULL / full)) {
                case BROKEN -> breaks++;
                case HEALTH -> toHealth++;
                default -> {
                }
            }
        }
        double fights = Double.MAX_VALUE;
        for (int max : SET) {
            // Eskiden cana değen her mermi parçanın 120'de birini, oyunun kendisi de 1 puan daha götürüyordu.
            double wear = old ? (breaks + toHealth) * (Math.max(1, max / 120) + 1.0) : breaks * (double) ArmorWear.points(max, ArmorWear.PER_BREAK);
            fights = Math.min(fights, max / wear);
        }
        return new double[] {breaks, fights};
    }

    @Test
    void zirhBesDakikalikDovusleriCikarir() {
        for (Gun gun : Gun.values()) {
            if (gun.isLauncher()) {
                continue;
            }
            double[] before = fight(gun, true);
            double[] after = fight(gun, false);
            System.out.printf("ölçüm zırh %s: 0.10.0'da bir set %.1f dövüş (%.0f kırılma), şimdi %.1f dövüş (%.0f kırılma)%n", gun, before[1], before[0], after[1], after[0]);
            assertTrue(after[1] >= 4, gun + " " + after[1]);
        }
        double[] rifle = fight(Gun.RIFLE, true);
        assertTrue(rifle[1] < 1, "eskiden bir set bir dövüşü çıkaramıyordu: " + rifle[1]);
    }

    @Test
    void silahYipranmasiYuzdeBirdirVeZirhiYokEtmez() {
        for (int max : SET) {
            assertEquals(max / 100.0, ArmorWear.points(max, ArmorWear.PER_BREAK), 0.51);
            assertEquals(max - 1, ArmorWear.afterBreak(max, max - 2));
            assertEquals(max - 1, ArmorWear.afterBreak(max, max - 1));
            assertTrue(ArmorWear.blast(max, 40) <= ArmorWear.points(max, 0.01));
            assertEquals(1, ArmorWear.blast(max, 1));
        }
    }
}
