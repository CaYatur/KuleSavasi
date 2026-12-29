package com.cayadev.kulesavasi.core;

import static org.junit.jupiter.api.Assertions.*;

import com.cayadev.kulesavasi.core.gun.Attachment.Mag;
import com.cayadev.kulesavasi.core.gun.Attachment.Muzzle;
import com.cayadev.kulesavasi.core.gun.Attachment.Optic;
import com.cayadev.kulesavasi.core.gun.Attachment.Underbarrel;
import com.cayadev.kulesavasi.core.gun.BallisticsMath;
import com.cayadev.kulesavasi.core.gun.BallisticsMath.HitZone;
import com.cayadev.kulesavasi.core.gun.BulletShield;
import com.cayadev.kulesavasi.core.gun.FireMode;
import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.core.gun.GunState;
import com.cayadev.kulesavasi.core.shop.Good;
import org.junit.jupiter.api.Test;

final class V090GunSystemTest {
    @Test
    void allElevenWeaponsExistAndParseAliases() {
        assertEquals(11, Gun.values().length);
        assertEquals(Gun.PISTOL, Gun.parse("pistol_g19"));
        assertEquals(Gun.DEAGLE, Gun.parse("pistol_deagle"));
        assertEquals(Gun.MP5, Gun.parse("smg_mp5"));
        assertEquals(Gun.VECTOR, Gun.parse("smg_vector"));
        assertEquals(Gun.RIFLE, Gun.parse("rifle_m4a1"));
        assertEquals(Gun.AK47, Gun.parse("rifle_ak47"));
        assertEquals(Gun.SHOTGUN, Gun.parse("shotgun_m870"));
        assertEquals(Gun.MK14, Gun.parse("dmr_mk14"));
        assertEquals(Gun.SNIPER, Gun.parse("sniper_awp"));
        assertEquals(Gun.M249, Gun.parse("lmg_m249"));
        assertEquals(Gun.RPG7, Gun.parse("rpg7"));
        assertTrue(Gun.VECTOR.ticksPerShot() < 1.5);
        assertTrue(Gun.SHOTGUN.shellByShell());
        assertEquals(8, Gun.SHOTGUN.pellets());
        assertTrue(Gun.RPG7.isLauncher());
    }

    @Test
    void tacticalVsEmptyReloadAndChamberRound() {
        GunState m4 = GunState.defaultFor(Gun.RIFLE);
        assertEquals(30, m4.loaded());
        assertTrue(m4.chambered());
        assertEquals(31, m4.totalRounds());

        // Fire 5 rounds: still chambered, 25 in mag
        GunState after5 = m4;
        for (int i = 0; i < 5; i++) {
            after5 = after5.consumeRound(Gun.RIFLE);
        }
        assertEquals(25, after5.loaded());
        assertTrue(after5.chambered());

        // Tactical reload keeps +1 in chamber and is faster than empty reload
        assertTrue(after5.effectiveReloadTicks(Gun.RIFLE, true) < after5.effectiveReloadTicks(Gun.RIFLE, false));
        GunState tacReloaded = after5.reloaded(Gun.RIFLE, true);
        assertEquals(30, tacReloaded.loaded());
        assertTrue(tacReloaded.chambered());
        assertEquals(31, tacReloaded.totalRounds());

        // Empty reload puts 1 round from new mag into chamber (total = clip, not clip+1)
        GunState empty = m4.withAmmo(0, false);
        GunState emptyReloaded = empty.reloaded(Gun.RIFLE, false);
        assertEquals(30, emptyReloaded.totalRounds());
        assertTrue(emptyReloaded.chambered());
    }

    @Test
    void attachmentStatModifiersWorkAccurately() {
        GunState base = GunState.defaultFor(Gun.AK47);
        GunState modded = base
                .withOptic(Optic.ACOG_2X)
                .withMuzzle(Muzzle.COMPENSATOR)
                .withMag(Gun.AK47, Mag.EXTENDED)
                .withUnderbarrel(Underbarrel.VERTICAL_GRIP);

        assertTrue(modded.effectiveClip(Gun.AK47) > base.effectiveClip(Gun.AK47));
        assertTrue(modded.effectiveReloadTicks(Gun.AK47, true) > base.effectiveReloadTicks(Gun.AK47, true));
        assertTrue(modded.effectiveRecoilPitch(Gun.AK47) < base.effectiveRecoilPitch(Gun.AK47) * 0.65F);

        GunState quickLaser = base
                .withMuzzle(Muzzle.SUPPRESSOR)
                .withMag(Gun.AK47, Mag.QUICK_DRAW)
                .withUnderbarrel(Underbarrel.LASER_SIGHT);

        assertTrue(quickLaser.hidesMuzzleFlash());
        assertEquals(0.30F, quickLaser.soundRangeFactor(), 0.001F);
        assertTrue(quickLaser.hasLaser());
        assertTrue(quickLaser.effectiveHipSpread(Gun.AK47) < base.effectiveHipSpread(Gun.AK47) * 0.65);
        assertTrue(quickLaser.effectiveReloadTicks(Gun.AK47, false) < base.effectiveReloadTicks(Gun.AK47, false));
    }

    @Test
    void fireModeCycling() {
        FireMode mode = Gun.MP5.defaultFireMode();
        assertEquals(FireMode.AUTO, mode);
        mode = mode.next(Gun.MP5.fireModes());
        assertEquals(FireMode.BURST, mode);
        mode = mode.next(Gun.MP5.fireModes());
        assertEquals(FireMode.SEMI, mode);
        mode = mode.next(Gun.MP5.fireModes());
        assertEquals(FireMode.AUTO, mode);
    }

    @Test
    void ballisticsHitZonesPenetrationAndFlashbang() {
        assertEquals(HitZone.HEAD, BallisticsMath.classifyHitZone(0.0, 1.8, 1.55));
        assertEquals(HitZone.BODY, BallisticsMath.classifyHitZone(0.0, 1.8, 1.0));
        assertEquals(HitZone.LIMB, BallisticsMath.classifyHitZone(0.0, 1.8, 0.4));

        assertTrue(Gun.SNIPER.healthDamage(50, HitZone.HEAD) > Gun.SNIPER.healthDamage(50, HitZone.BODY) * 2.0);
        assertTrue(Gun.RIFLE.healthDamage(20, HitZone.LIMB) < Gun.RIFLE.healthDamage(20, HitZone.BODY));
        assertEquals(0.65, BallisticsMath.penetrationMultiplier(1), 0.001);
        assertTrue(BallisticsMath.gravityDropAtDistance(Gun.SNIPER, 150) > 0.0);

        // Flashbang: looking directly vs looking away vs occluded
        float direct = BallisticsMath.flashIntensity(4.0, 16.0, 0.95, false);
        float away = BallisticsMath.flashIntensity(4.0, 16.0, -0.8, false);
        float occluded = BallisticsMath.flashIntensity(4.0, 16.0, 1.0, true);
        assertTrue(direct > 0.7F);
        assertTrue(away < 0.2F);
        assertEquals(0.0F, occluded);
    }

    @Test
    void armorPlateRefillsBrokenAndDamagedShield() {
        BulletShield shield = new BulletShield();
        assertFalse(shield.addPoints(BulletShield.ARMOR_PLATE_RESTORE, 10));
        shield.hit(10, BulletShield.FULL + 20); // breaks shield
        assertTrue(shield.down(20));
        assertTrue(shield.addPoints(BulletShield.ARMOR_PLATE_RESTORE, 20));
        assertFalse(shield.down(20));
        assertEquals(50.0, shield.points(), 0.01);
        assertTrue(shield.addPoints(BulletShield.ARMOR_PLATE_RESTORE, 40));
        assertEquals(100.0, shield.points(), 0.01);
    }

    @Test
    void newShopGoodsRegistered() {
        assertNotNull(Good.parse("frag_grenade"));
        assertNotNull(Good.parse("smoke_grenade"));
        assertNotNull(Good.parse("flashbang"));
        assertNotNull(Good.parse("molotov"));
        assertNotNull(Good.parse("armor_plate"));
        assertNotNull(Good.parse("gun_rpg7"));
        assertNotNull(Good.parse("rpg_rocket"));
        assertNotNull(Good.parse("target_dummy"));
    }
}
