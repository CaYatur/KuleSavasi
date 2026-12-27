package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.gun.Attachment.Mag;
import com.cayadev.kulesavasi.core.gun.Attachment.Muzzle;
import com.cayadev.kulesavasi.core.gun.Attachment.Optic;
import com.cayadev.kulesavasi.core.gun.Attachment.Underbarrel;
import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.core.gun.GunState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerSkin;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

/**
 * TaCZ / CoD Seviyesi Çok Parçalı Eklemli 3B FPS Viewmodel Çizicisi (NeoForge 26.3, %100 Iris Shader Uyumlu).
 *
 * <p>Her biri ikonik, birbirinden anında ayırt edilebilen 11 silah silüeti (AK-47 muz şarjör & ahşap kundak,
 * M4A1 quad-rail & crane dipçik, AWP zeytin gövde & katlı bipod & 4 aşamalı sürgü kolu, Vector Super-V gövde,
 * Deagle krom havalandırmalı namlu, M870 oluklu pompa & alt tüp, M249 kutu şarjör & pirinç mermi şeridi,
 * MK14 EBR iskelet şasi, MP5 halkalı arpacık & eğik şarjör, G19 trityum sürgü, RPG-7 huni kuyruk & PG-7V başlık).
 */
public final class GunViewmodelRenderer {
    private static final Identifier TEX_METAL = KuleSavasi.id("textures/block/gun_metal.png");
    private static final Identifier TEX_DARK = KuleSavasi.id("textures/block/gun_dark.png");
    private static final Identifier TEX_WOOD = KuleSavasi.id("textures/block/gun_wood.png");
    private static final Identifier TEX_OLIVE = KuleSavasi.id("textures/block/gun_olive.png");
    private static final Identifier TEX_TAN = KuleSavasi.id("textures/block/gun_tan.png");
    private static final Identifier TEX_CHROME = KuleSavasi.id("textures/block/gun_chrome.png");
    private static final Identifier TEX_BRASS = KuleSavasi.id("textures/block/gun_brass.png");
    private static final Identifier TEX_GLOVE = KuleSavasi.id("textures/block/gun_glove.png");
    private static final Identifier TEX_RETICLE = KuleSavasi.id("textures/block/gun_reticle.png");
    private static final Identifier TEX_FLASH = KuleSavasi.id("textures/block/gun_muzzle_flash.png");

    private record Spec(
            float recW, float recH, float recLen,
            float barrelR, float barrelLen,
            float railY, float opticZ,
            float magX, float magY, float magZ, float magW, float magH, float magLen, float magTilt,
            float underY, float underZ,
            float hipX, float hipY, float hipZ,
            Identifier bodyTex, Identifier accentTex,
            boolean hasStock, boolean pistolGripOnly, boolean topRail
    ) {
    }

    private GunViewmodelRenderer() {
    }

    private static Spec specOf(Gun gun) {
        return switch (gun) {
            case PISTOL -> new Spec(0.054F, 0.062F, 0.24F, 0.014F, 0.03F, 0.035F, -0.02F,
                    0F, -0.082F, 0.055F, 0.034F, 0.112F, 0.050F, 14F,
                    -0.034F, -0.08F, 0.22F, -0.20F, -0.42F, TEX_DARK, TEX_METAL, false, true, false);
            case DEAGLE -> new Spec(0.068F, 0.078F, 0.31F, 0.020F, 0.07F, 0.044F, -0.04F,
                    0F, -0.095F, 0.068F, 0.042F, 0.125F, 0.058F, 13F,
                    -0.042F, -0.10F, 0.23F, -0.20F, -0.44F, TEX_CHROME, TEX_DARK, false, true, true);
            case MP5 -> new Spec(0.062F, 0.082F, 0.38F, 0.017F, 0.17F, 0.046F, -0.04F,
                    0F, -0.105F, -0.072F, 0.034F, 0.178F, 0.046F, -14F,
                    -0.046F, -0.14F, 0.24F, -0.21F, -0.46F, TEX_DARK, TEX_METAL, true, false, true);
            case VECTOR -> new Spec(0.070F, 0.106F, 0.33F, 0.016F, 0.11F, 0.056F, -0.04F,
                    0F, -0.132F, -0.078F, 0.036F, 0.195F, 0.048F, -18F,
                    -0.060F, -0.13F, 0.24F, -0.21F, -0.45F, TEX_TAN, TEX_DARK, true, false, true);
            case RIFLE -> new Spec(0.066F, 0.088F, 0.46F, 0.017F, 0.27F, 0.048F, -0.05F,
                    0F, -0.115F, -0.065F, 0.040F, 0.185F, 0.064F, -8F,
                    -0.048F, -0.18F, 0.25F, -0.21F, -0.48F, TEX_DARK, TEX_METAL, true, false, true);
            case AK47 -> new Spec(0.066F, 0.086F, 0.48F, 0.018F, 0.28F, 0.048F, -0.04F,
                    0F, -0.112F, -0.075F, 0.042F, 0.155F, 0.064F, -16F,
                    -0.048F, -0.19F, 0.25F, -0.21F, -0.49F, TEX_METAL, TEX_WOOD, true, false, true);
            case SHOTGUN -> new Spec(0.070F, 0.082F, 0.44F, 0.022F, 0.36F, 0.046F, -0.04F,
                    0F, -0.038F, -0.20F, 0.034F, 0.034F, 0.32F, 0F,
                    -0.056F, -0.20F, 0.25F, -0.22F, -0.48F, TEX_DARK, TEX_WOOD, true, false, true);
            case MK14 -> new Spec(0.064F, 0.084F, 0.52F, 0.018F, 0.36F, 0.048F, -0.06F,
                    0F, -0.105F, -0.070F, 0.042F, 0.160F, 0.072F, -4F,
                    -0.046F, -0.22F, 0.25F, -0.21F, -0.50F, TEX_METAL, TEX_TAN, true, false, true);
            case SNIPER -> new Spec(0.074F, 0.092F, 0.54F, 0.020F, 0.44F, 0.050F, -0.05F,
                    0F, -0.095F, -0.065F, 0.044F, 0.140F, 0.074F, 0F,
                    -0.050F, -0.24F, 0.26F, -0.22F, -0.52F, TEX_OLIVE, TEX_DARK, true, false, true);
            case M249 -> new Spec(0.094F, 0.106F, 0.52F, 0.022F, 0.34F, 0.058F, -0.05F,
                    0F, -0.115F, -0.075F, 0.138F, 0.155F, 0.112F, 0F,
                    -0.058F, -0.22F, 0.27F, -0.23F, -0.50F, TEX_DARK, TEX_OLIVE, true, false, true);
            case RPG7 -> new Spec(0.084F, 0.084F, 0.72F, 0.046F, 0.24F, 0.052F, -0.10F,
                    0F, -0.090F, -0.05F, 0.036F, 0.110F, 0.048F, 10F,
                    -0.050F, -0.18F, 0.29F, -0.19F, -0.44F, TEX_OLIVE, TEX_WOOD, false, false, false);
        };
    }

    private static float opticCenterY(Spec s, Optic optic) {
        return switch (optic) {
            case IRON -> s.railY + 0.026F;
            case RED_DOT -> s.railY + 0.042F;
            case HOLO -> s.railY + 0.048F;
            case ACOG_2X -> s.railY + 0.052F;
            case SCOPE_4X, SCOPE_8X -> s.railY + 0.058F;
        };
    }

    public static void render(
            Gun gun,
            GunState state,
            PoseStack pose,
            SubmitNodeCollector collector,
            int packedLight,
            float ads,
            float kick,
            float rollKick,
            float sprint,
            float draw,
            float inspect,
            float reloadProgress,
            boolean reloading,
            float swayX,
            float swayY,
            float bobX,
            float bobY,
            float landDip,
            float muzzleFlashAlpha,
            float boltCycle,
            float time,
            boolean leftHanded,
            @Nullable AbstractClientPlayer player
    ) {
        Spec s = specOf(gun);
        Optic optic = state.optic();
        boolean emptyLock = state.totalRounds() <= 0 && !gun.shellByShell() && !gun.isLauncher();
        float handSign = leftHanded ? -1.0F : 1.0F;

        pose.pushPose();

        // 1. Matematiksel Sıfır Sapmalı ADS
        float optY = opticCenterY(s, optic);
        float adsX = 0.0F;
        float adsY = -optY;
        float adsZ = -optic.eyeRelief() - s.opticZ;

        float smoothAds = ads * ads * (3.0F - 2.0F * ads);
        float curX = Mth.lerp(smoothAds, s.hipX * handSign, adsX);
        float curY = Mth.lerp(smoothAds, s.hipY, adsY);
        float curZ = Mth.lerp(smoothAds, s.hipZ, adsZ);

        float motionDamp = 1.0F - smoothAds * 0.85F;
        float breathY = Mth.sin(time * 0.085F) * 0.0045F * motionDamp;
        float breathX = Mth.cos(time * 0.042F) * 0.0028F * motionDamp;

        float drawY = -draw * 0.34F;
        float drawPitch = -draw * 32.0F;

        float kickZ = kick * (0.065F * (1.0F - smoothAds * 0.35F));
        float kickY = kick * 0.014F * (1.0F - smoothAds * 0.45F);
        float kickPitch = kick * (gun.isLauncher() ? 14F : gun.weaponClass() == Gun.WeaponClass.SNIPER ? 11F : 6.2F) * (1.0F - smoothAds * 0.42F);

        float sprintX = -sprint * 0.09F * handSign * (1.0F - smoothAds);
        float sprintY = -sprint * 0.05F * (1.0F - smoothAds);
        float sprintYaw = sprint * 34.0F * handSign * (1.0F - smoothAds);
        float sprintPitch = sprint * (gun.sidearm() ? 16.0F : -18.0F) * (1.0F - smoothAds);
        float sprintRoll = sprint * 14.0F * handSign * (1.0F - smoothAds);

        float inspectWave = Mth.sin(inspect * (float) Math.PI);
        float inspectYaw = inspectWave * 48.0F * handSign;
        float inspectRoll = Mth.sin(inspect * (float) Math.PI * 2.0F) * 28.0F * handSign;
        float inspectX = -inspectWave * 0.14F * handSign;
        float inspectY = inspectWave * 0.04F;

        float reloadWave = reloading ? Mth.sin(reloadProgress * (float) Math.PI) : 0F;
        float reloadRoll = reloadWave * 24.0F * handSign;
        float reloadPitch = reloadWave * 16.0F;
        float reloadY = -reloadWave * 0.055F;

        pose.translate(
                curX + breathX + bobX * motionDamp + swayX * motionDamp + sprintX + inspectX,
                curY + breathY + bobY * motionDamp + swayY * motionDamp - landDip * motionDamp + drawY + kickY + sprintY + reloadY + inspectY,
                curZ + kickZ
        );

        rotY(pose, sprintYaw + inspectYaw + swayX * 26.0F * motionDamp);
        rotX(pose, kickPitch + drawPitch + sprintPitch + reloadPitch - swayY * 22.0F * motionDamp);
        rotZ(pose, rollKick + sprintRoll + reloadRoll + inspectRoll - swayX * 18.0F * motionDamp);

        float halfLen = s.recLen * 0.5F;
        float muzzleZ = -halfLen - s.barrelLen;

        // === 1. ANA GÖVDE + SİLAHA ÖZGÜ İKONİK DETAYLAR ===
        submitBox(pose, collector, s.bodyTex, packedLight,
                -s.recW * 0.5F, -s.recH * 0.5F, -halfLen,
                s.recW * 0.5F, s.recH * 0.5F, halfLen);

        renderIconicDetails(gun, state, s, pose, collector, packedLight, halfLen, muzzleZ, reloading, reloadProgress);

        if (s.topRail) {
            submitBox(pose, collector, TEX_METAL, packedLight,
                    -s.recW * 0.34F, s.recH * 0.5F, -halfLen * 0.92F,
                    s.recW * 0.34F, s.railY, halfLen * 0.72F);
        }

        // Dipçik (silaha göre özelleştirilmiş)
        if (s.hasStock) {
            renderStock(gun, s, pose, collector, packedLight, halfLen);
        }

        // Kabza (Pistol Grip) + tetik korkuluğu
        pose.pushPose();
        pose.translate(0F, -s.recH * 0.45F, halfLen * 0.52F);
        rotX(pose, 16F);
        submitBox(pose, collector, gun == Gun.DEAGLE ? TEX_DARK : s.pistolGripOnly ? s.bodyTex : TEX_DARK, packedLight,
                -0.022F, -0.115F, -0.028F, 0.022F, 0.01F, 0.028F);
        pose.popPose();
        submitBox(pose, collector, TEX_DARK, packedLight, -0.012F, -s.recH * 0.5F - 0.032F, halfLen * 0.16F, 0.012F, -s.recH * 0.5F - 0.024F, halfLen * 0.48F);

        // === 2. NAMLU + EL KUNDAĞI ===
        if (gun != Gun.RPG7) {
            if (!s.pistolGripOnly) {
                submitBox(pose, collector, s.accentTex, packedLight,
                        -s.recW * 0.46F, -s.recH * 0.42F, -halfLen - s.barrelLen * 0.58F,
                        s.recW * 0.46F, s.recH * 0.38F, -halfLen + 0.02F);
            }
            submitBox(pose, collector, gun == Gun.DEAGLE ? TEX_CHROME : TEX_METAL, packedLight,
                    -s.barrelR, -s.barrelR + 0.008F, muzzleZ,
                    s.barrelR, s.barrelR + 0.008F, -halfLen + 0.02F);
        }

        // === 3. HAREKETLİ SÜRGÜ / 4 AŞAMALI BOLT / POMPA ===
        float slideBack = emptyLock ? 0.068F : Math.min(0.075F, kick * 0.058F + boltCycle * 0.068F);
        if (gun.isPumpAction()) {
            // M870 oluklu ahşap pompa kundağı (geri-ileri kayar!)
            float pumpBack = boltCycle * 0.095F;
            submitBox(pose, collector, TEX_WOOD, packedLight,
                    -0.038F, -0.064F, -halfLen - 0.21F + pumpBack,
                    0.038F, -0.006F, -halfLen - 0.04F + pumpBack);
            // Pompa bağlantı çubuğu
            submitBox(pose, collector, TEX_METAL, packedLight,
                    -0.032F, -0.040F, -halfLen - 0.04F + pumpBack,
                    -0.024F, -0.030F, -halfLen + 0.04F);
        } else if (!gun.isLauncher()) {
            // Sürgü / Bolt bloğu (boşta geride kilitlenir!)
            submitBox(pose, collector, TEX_CHROME, packedLight,
                    s.recW * 0.34F, 0.002F, -0.04F + slideBack,
                    s.recW * 0.56F, 0.028F, 0.06F + slideBack);
            if (gun.isBoltAction()) {
                // AWP 4 aşamalı sürgü kolu (yukarı kaldır -> geri çek -> ileri it -> kilitle)
                float lift = boltCycle > 0.05F ? Math.min(1.0F, boltCycle * 2.2F) : 0F;
                pose.pushPose();
                pose.translate(s.recW * 0.52F, 0.015F, 0.03F + slideBack);
                rotZ(pose, -lift * 58F);
                submitBox(pose, collector, TEX_METAL, packedLight, 0F, -0.009F, -0.009F, 0.056F, 0.009F, 0.009F);
                submitBox(pose, collector, TEX_DARK, packedLight, 0.048F, -0.016F, -0.016F, 0.068F, 0.016F, 0.016F);
                pose.popPose();
            }
        }

        // === 4. HAREKETLİ ŞARJÖR (AK-47 sallayarak takma, M249 kutu & pirinç şerit) ===
        if (!gun.isLauncher()) {
            float magDrop = 0F;
            float magRock = 0F;
            if (reloading && !gun.shellByShell()) {
                magDrop = reloadProgress < 0.45F
                        ? (reloadProgress / 0.45F) * 0.25F
                        : reloadProgress < 0.85F ? (1.0F - (reloadProgress - 0.45F) / 0.40F) * 0.25F : 0F;
                if (gun == Gun.AK47) {
                    magRock = Mth.sin(reloadProgress * (float) Math.PI) * 26F;
                }
            }
            float magHeight = state.mag() == Mag.EXTENDED ? s.magH * 1.38F : s.magH;
            pose.pushPose();
            pose.translate(s.magX, s.magY - magDrop, s.magZ);
            rotX(pose, s.magTilt + magRock);
            Identifier magTex = gun == Gun.M249 ? TEX_OLIVE : state.mag() == Mag.QUICK_DRAW ? TEX_TAN : gun == Gun.AK47 ? TEX_WOOD : TEX_DARK;
            submitBox(pose, collector, magTex, packedLight,
                    -s.magW * 0.5F, -magHeight * 0.5F, -s.magLen * 0.5F,
                    s.magW * 0.5F, magHeight * 0.5F, s.magLen * 0.5F);
            // AK-47 & MP5 kavisli alt muz şarjör parçası!
            if (gun == Gun.AK47 || gun == Gun.MP5) {
                pose.pushPose();
                pose.translate(0F, -magHeight * 0.46F, -0.012F);
                rotX(pose, -18F);
                submitBox(pose, collector, magTex, packedLight,
                        -s.magW * 0.48F, -magHeight * 0.45F, -s.magLen * 0.48F,
                        s.magW * 0.48F, 0.01F, s.magLen * 0.48F);
                pose.popPose();
            }
            if (state.mag() == Mag.QUICK_DRAW) {
                submitBox(pose, collector, TEX_BRASS, packedLight,
                        -s.magW * 0.42F, -magHeight * 0.5F - 0.022F, -s.magLen * 0.35F,
                        s.magW * 0.42F, -magHeight * 0.5F, s.magLen * 0.35F);
            }
            pose.popPose();
        }

        // === 5. FİZİKSEL 3B OPTİK ===
        renderOptic(pose, collector, s, optic, packedLight);

        // === 6. FİZİKSEL 3B NAMLU EKLENTİSİ ===
        float finalMuzzleZ = muzzleZ;
        if (state.muzzle() == Muzzle.SUPPRESSOR && gun.supportsSuppressor()) {
            float supLen = gun.sidearm() ? 0.14F : 0.21F;
            submitBox(pose, collector, TEX_DARK, packedLight,
                    -0.026F, -0.026F + 0.008F, muzzleZ - supLen,
                    0.026F, 0.026F + 0.008F, muzzleZ + 0.01F);
            finalMuzzleZ = muzzleZ - supLen;
        } else if (state.muzzle() == Muzzle.COMPENSATOR && !gun.isLauncher()) {
            submitBox(pose, collector, TEX_CHROME, packedLight,
                    -0.024F, -0.020F + 0.008F, muzzleZ - 0.068F,
                    0.024F, 0.020F + 0.008F, muzzleZ + 0.005F);
            finalMuzzleZ = muzzleZ - 0.068F;
        }

        // === 7. NAMLU ALTI EKLENTİ + 3B KIRMIZI LAZER ===
        if (gun.supportsUnderbarrel()) {
            if (state.underbarrel() == Underbarrel.VERTICAL_GRIP) {
                submitBox(pose, collector, TEX_DARK, packedLight,
                        -0.019F, s.underY - 0.105F, s.underZ - 0.022F,
                        0.019F, s.underY, s.underZ + 0.022F);
            } else if (state.underbarrel() == Underbarrel.LASER_SIGHT) {
                submitBox(pose, collector, TEX_DARK, packedLight,
                        s.recW * 0.42F, -0.018F, s.underZ - 0.045F,
                        s.recW * 0.42F + 0.032F, 0.018F, s.underZ + 0.035F);
                float lx = s.recW * 0.42F + 0.016F;
                submitColoredBox(pose, collector, TEX_RETICLE, LightCoordsUtil.FULL_BRIGHT,
                        lx - 0.0022F, -0.0022F, s.underZ - 3.8F,
                        lx + 0.0022F, 0.0022F, s.underZ - 0.045F,
                        255, 32, 32, 165, true);
            }
        }

        // === 8. 3B NAMLU ALEVİ ===
        if (muzzleFlashAlpha > 0.02F && !state.hidesMuzzleFlash()) {
            float sz = (gun.weaponClass() == Gun.WeaponClass.SHOTGUN || gun.weaponClass() == Gun.WeaponClass.SNIPER ? 0.19F : 0.13F) * muzzleFlashAlpha;
            pose.pushPose();
            pose.translate(0F, 0.008F, finalMuzzleZ - 0.02F);
            rotZ(pose, (time * 73.0F) % 360F);
            submitBillboardQuad(pose, collector, TEX_FLASH, LightCoordsUtil.FULL_BRIGHT, sz, (int) (muzzleFlashAlpha * 240));
            pose.popPose();
        }

        // === 9. OYUNCUNUN KENDİ MINECRAFT SKİN KOLLARI (geniş Steve / ince Alex + dış kol katmanı) ===
        float leftDrop = reloading && !gun.shellByShell() ? reloadWave * 0.16F : 0F;
        float pumpFollow = gun.isPumpAction() ? boltCycle * 0.095F : 0F;

        // Tetik eli (ana el): kabzanın arkasından aşağı/geriye uzanır
        pose.pushPose();
        pose.translate(0.026F * handSign, -s.recH * 0.55F - 0.035F, halfLen * 0.55F + 0.02F);
        rotX(pose, 72F);
        rotY(pose, 180F);
        renderSkinArm(pose, collector, packedLight, player, !leftHanded);
        pose.popPose();

        // Destek eli: el kundağının altından
        pose.pushPose();
        pose.translate(-0.040F * handSign, s.underY - 0.030F - leftDrop, s.underZ + 0.02F + pumpFollow);
        rotY(pose, -24F * handSign);
        rotX(pose, 64F);
        rotY(pose, 180F);
        renderSkinArm(pose, collector, packedLight, player, leftHanded);
        pose.popPose();

        pose.popPose();
    }


    /**
     * Oyuncunun gerçek skin kolunu çizer: taban kol + dış kıyafet katmanı (sleeve), skinin geniş/ince (Alex)
     * modeline göre doğru AvatarRenderer üzerinden. Skin yoksa eski eldiven dokusuna düşer.
     */
    private static void renderSkinArm(PoseStack pose, SubmitNodeCollector collector, int light,
                                      @Nullable AbstractClientPlayer player, boolean rightArm) {
        if (player == null) {
            submitBox(pose, collector, TEX_GLOVE, light, -0.042F, -0.048F, -0.042F, 0.042F, 0.042F, 0.22F);
            return;
        }
        PlayerSkin skin = player.getSkin();
        Identifier skinTexture = skin.body().texturePath();
        EntityRenderer<? extends net.minecraft.world.entity.Avatar, ?> renderer =
                Minecraft.getInstance().getEntityRenderDispatcher().getPlayerRenderers().get(skin.model());
        if (!(renderer instanceof AvatarRenderer<?> avatar)) {
            submitBox(pose, collector, TEX_GLOVE, light, -0.042F, -0.048F, -0.042F, 0.042F, 0.042F, 0.22F);
            return;
        }
        pose.pushPose();
        // Model birimi piksel; kol 4(3)x12x4 px. Biraz küçültüp viewmodel ölçeğine getir.
        pose.scale(0.86F, 0.86F, 0.86F);
        pose.scale(1F / 16F, 1F / 16F, 1F / 16F);
        // Kolun el ucu (y ~= 10 px) tutuş noktasına gelsin, omuz aşağı/geriye uzansın.
        pose.translate(rightArm ? -1.0F : 1.0F, -8.0F, 0.0F);
        if (rightArm) {
            avatar.renderRightHand(pose, collector, light, skinTexture, player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE));
        } else {
            avatar.renderLeftHand(pose, collector, light, skinTexture, player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE));
        }
        pose.popPose();
    }

    /** Her silahın uzaktan bile tanınmasını sağlayan ikonik 3B silüet parçaları. */
    private static void renderIconicDetails(Gun gun, GunState state, Spec s, PoseStack pose, SubmitNodeCollector collector,
                                            int light, float halfLen, float muzzleZ, boolean reloading, float reloadProgress) {
        switch (gun) {
            case AK47 -> {
                // Üst gaz borusu + ön arpacık direği + eğik namlu freni
                submitBox(pose, collector, TEX_WOOD, light, -0.022F, 0.018F, -halfLen - 0.16F, 0.022F, 0.044F, -halfLen + 0.01F);
                submitBox(pose, collector, TEX_DARK, light, -0.008F, 0.010F, muzzleZ + 0.03F, 0.008F, 0.068F, muzzleZ + 0.055F);
                submitBox(pose, collector, TEX_DARK, light, -0.022F, -0.014F, muzzleZ - 0.035F, 0.022F, 0.024F, muzzleZ + 0.01F);
            }
            case RIFLE -> {
                // M4A1 quad-rail yan ray kaburgaları + ön üçgen nişangâh
                submitBox(pose, collector, TEX_METAL, light, -0.039F, -0.010F, -halfLen - 0.15F, 0.039F, 0.010F, -halfLen);
                submitBox(pose, collector, TEX_DARK, light, -0.008F, 0.012F, muzzleZ + 0.06F, 0.008F, 0.064F, muzzleZ + 0.095F);
            }
            case SNIPER -> {
                // AWP dikdörtgen namlu freni + katlanmış bipod ayakları
                submitBox(pose, collector, TEX_DARK, light, -0.028F, -0.018F, muzzleZ - 0.065F, 0.028F, 0.026F, muzzleZ + 0.01F);
                submitBox(pose, collector, TEX_METAL, light, -0.046F, -0.056F, -halfLen - 0.22F, -0.030F, -0.038F, -halfLen - 0.02F);
                submitBox(pose, collector, TEX_METAL, light, 0.030F, -0.056F, -halfLen - 0.22F, 0.046F, -0.038F, -halfLen - 0.02F);
            }
            case VECTOR -> {
                // Super-V dikey geri tepme kutusu (Vector'un imza şekli!)
                submitBox(pose, collector, TEX_TAN, light, -0.034F, -0.115F, -halfLen - 0.02F, 0.034F, -0.020F, -0.01F);
            }
            case DEAGLE -> {
                // Havalandırmalı üst namlu şeridi + arka horoz
                submitBox(pose, collector, TEX_CHROME, light, -0.026F, 0.032F, muzzleZ + 0.01F, 0.026F, 0.046F, halfLen * 0.85F);
                submitBox(pose, collector, TEX_DARK, light, -0.012F, 0.012F, halfLen - 0.01F, 0.012F, 0.042F, halfLen + 0.028F);
            }
            case M249 -> {
                // Üst taşıma kolu + kutudan üst kapağa giren parlayan pirinç mermi şeridi!
                submitBox(pose, collector, TEX_METAL, light, -0.012F, s.railY + 0.01F, -halfLen - 0.06F, 0.012F, s.railY + 0.052F, -halfLen + 0.08F);
                for (int i = 0; i < 4; i++) {
                    float by = -0.055F + i * 0.019F;
                    submitBox(pose, collector, TEX_BRASS, light, -0.064F, by, -0.095F, -0.038F, by + 0.011F, -0.055F);
                }
            }
            case MP5 -> {
                // Üst kurma borusu + dairesel ön arpacık başlığı
                submitBox(pose, collector, TEX_DARK, light, -0.015F, 0.028F, -halfLen - 0.14F, 0.015F, 0.048F, -halfLen + 0.02F);
                submitBox(pose, collector, TEX_DARK, light, -0.018F, 0.012F, muzzleZ + 0.02F, 0.018F, 0.064F, muzzleZ + 0.042F);
            }
            case MK14 -> {
                // MK14 EBR yanak desteği + uzun alev gizleyen
                submitBox(pose, collector, TEX_DARK, light, -0.022F, 0.024F, halfLen + 0.04F, 0.022F, 0.052F, halfLen + 0.18F);
                submitBox(pose, collector, TEX_DARK, light, -0.022F, -0.014F, muzzleZ - 0.055F, 0.022F, 0.026F, muzzleZ + 0.005F);
            }
            case RPG7 -> {
                // Ahşap ısı kalkanı + huni arka egzoz konisi + kayarak giren PG-7V roket başlığı!
                submitBox(pose, collector, TEX_WOOD, light, -0.050F, -0.050F, -0.18F, 0.050F, 0.050F, 0.16F);
                submitBox(pose, collector, TEX_DARK, light, -0.038F, -0.038F, muzzleZ, 0.038F, 0.038F, -halfLen);
                submitBox(pose, collector, TEX_METAL, light, -0.058F, -0.058F, halfLen, 0.058F, 0.058F, halfLen + 0.14F);
                // İkinci destek kabzası
                submitBox(pose, collector, TEX_DARK, light, -0.018F, -0.12F, -0.10F, 0.018F, -0.04F, -0.05F);
                if (state.totalRounds() > 0 || (reloading && reloadProgress > 0.35F)) {
                    float slideIn = (reloading && state.totalRounds() == 0) ? (1.0F - Math.min(1.0F, (reloadProgress - 0.35F) / 0.55F)) * 0.28F : 0F;
                    submitBox(pose, collector, TEX_OLIVE, light, -0.060F, -0.060F, muzzleZ - 0.19F - slideIn, 0.060F, 0.060F, muzzleZ - 0.02F - slideIn);
                    submitBox(pose, collector, TEX_METAL, light, -0.026F, -0.026F, muzzleZ - 0.27F - slideIn, 0.026F, 0.026F, muzzleZ - 0.19F - slideIn);
                }
            }
            default -> {
            }
        }
    }

    private static void renderStock(Gun gun, Spec s, PoseStack pose, SubmitNodeCollector collector, int light, float halfLen) {
        if (gun == Gun.VECTOR || gun == Gun.MP5) {
            // İskelet katlanır dipçik (üst + alt ince çubuk + omuz pedi)
            submitBox(pose, collector, TEX_DARK, light, -0.014F, 0.014F, halfLen, 0.014F, 0.032F, halfLen + 0.21F);
            submitBox(pose, collector, TEX_DARK, light, -0.014F, -0.036F, halfLen, 0.014F, -0.018F, halfLen + 0.21F);
            submitBox(pose, collector, TEX_DARK, light, -0.026F, -0.056F, halfLen + 0.20F, 0.026F, 0.036F, halfLen + 0.24F);
        } else {
            submitBox(pose, collector, s.accentTex, light,
                    -s.recW * 0.38F, -s.recH * 0.42F, halfLen,
                    s.recW * 0.38F, s.recH * 0.34F, halfLen + 0.24F);
            submitBox(pose, collector, TEX_DARK, light,
                    -s.recW * 0.42F, -s.recH * 0.65F, halfLen + 0.20F,
                    s.recW * 0.42F, s.recH * 0.36F, halfLen + 0.26F);
        }
    }

    private static void renderOptic(PoseStack pose, SubmitNodeCollector collector, Spec s, Optic optic, int light) {
        float y0 = s.railY;
        float z0 = s.opticZ;
        float cy = opticCenterY(s, optic);
        switch (optic) {
            case IRON -> {
                submitBox(pose, collector, TEX_DARK, light, -0.018F, y0, z0 + 0.06F, -0.008F, cy + 0.006F, z0 + 0.085F);
                submitBox(pose, collector, TEX_DARK, light, 0.008F, y0, z0 + 0.06F, 0.018F, cy + 0.006F, z0 + 0.085F);
                // İki yeşil trityum arka nokta + ön arpacık trityum nokta
                submitColoredBox(pose, collector, TEX_RETICLE, LightCoordsUtil.FULL_BRIGHT,
                        -0.015F, cy - 0.002F, z0 + 0.084F, -0.011F, cy + 0.002F, z0 + 0.087F, 80, 255, 110, 255, false);
                submitColoredBox(pose, collector, TEX_RETICLE, LightCoordsUtil.FULL_BRIGHT,
                        0.011F, cy - 0.002F, z0 + 0.084F, 0.015F, cy + 0.002F, z0 + 0.087F, 80, 255, 110, 255, false);
                float frontZ = -s.recLen * 0.45F - s.barrelLen * 0.35F;
                submitBox(pose, collector, TEX_DARK, light, -0.004F, y0, frontZ - 0.01F, 0.004F, cy + 0.002F, frontZ + 0.01F);
                submitColoredBox(pose, collector, TEX_RETICLE, LightCoordsUtil.FULL_BRIGHT,
                        -0.0028F, cy - 0.0028F, frontZ - 0.011F, 0.0028F, cy + 0.0028F, frontZ + 0.011F, 80, 255, 110, 255, false);
            }
            case RED_DOT -> {
                submitBox(pose, collector, TEX_DARK, light, -0.022F, y0, z0 - 0.032F, 0.022F, y0 + 0.014F, z0 + 0.032F);
                submitBox(pose, collector, TEX_DARK, light, -0.024F, y0 + 0.014F, z0 - 0.028F, -0.018F, cy + 0.024F, z0 + 0.024F);
                submitBox(pose, collector, TEX_DARK, light, 0.018F, y0 + 0.014F, z0 - 0.028F, 0.024F, cy + 0.024F, z0 + 0.024F);
                submitBox(pose, collector, TEX_DARK, light, -0.024F, cy + 0.020F, z0 - 0.028F, 0.024F, cy + 0.026F, z0 + 0.024F);
                submitColoredBox(pose, collector, TEX_RETICLE, LightCoordsUtil.FULL_BRIGHT,
                        -0.0022F, cy - 0.0022F, z0 - 0.002F, 0.0022F, cy + 0.0022F, z0 + 0.002F, 255, 36, 36, 255, false);
            }
            case HOLO -> {
                submitBox(pose, collector, TEX_DARK, light, -0.028F, y0, z0 - 0.048F, 0.028F, y0 + 0.016F, z0 + 0.048F);
                submitBox(pose, collector, TEX_METAL, light, -0.030F, y0 + 0.016F, z0 - 0.040F, -0.023F, cy + 0.028F, z0 + 0.036F);
                submitBox(pose, collector, TEX_METAL, light, 0.023F, y0 + 0.016F, z0 - 0.040F, 0.030F, cy + 0.028F, z0 + 0.036F);
                submitBox(pose, collector, TEX_METAL, light, -0.030F, cy + 0.024F, z0 - 0.040F, 0.030F, cy + 0.031F, z0 + 0.036F);
                submitColoredBox(pose, collector, TEX_RETICLE, LightCoordsUtil.FULL_BRIGHT,
                        -0.0020F, cy - 0.0020F, z0 - 0.002F, 0.0020F, cy + 0.0020F, z0 + 0.002F, 255, 48, 42, 255, false);
                submitColoredBox(pose, collector, TEX_RETICLE, LightCoordsUtil.FULL_BRIGHT,
                        -0.012F, cy - 0.0012F, z0 - 0.001F, -0.006F, cy + 0.0012F, z0 + 0.001F, 255, 65, 48, 220, false);
                submitColoredBox(pose, collector, TEX_RETICLE, LightCoordsUtil.FULL_BRIGHT,
                        0.006F, cy - 0.0012F, z0 - 0.001F, 0.012F, cy + 0.0012F, z0 + 0.001F, 255, 65, 48, 220, false);
                submitColoredBox(pose, collector, TEX_RETICLE, LightCoordsUtil.FULL_BRIGHT,
                        -0.0012F, cy + 0.006F, z0 - 0.001F, 0.0012F, cy + 0.012F, z0 + 0.001F, 255, 65, 48, 220, false);
                submitColoredBox(pose, collector, TEX_RETICLE, LightCoordsUtil.FULL_BRIGHT,
                        -0.0012F, cy - 0.012F, z0 - 0.001F, 0.0012F, cy - 0.006F, z0 + 0.001F, 255, 65, 48, 220, false);
            }
            case ACOG_2X -> {
                submitBox(pose, collector, TEX_DARK, light, -0.020F, y0, z0 - 0.055F, 0.020F, y0 + 0.018F, z0 + 0.045F);
                submitBox(pose, collector, TEX_DARK, light, -0.028F, cy - 0.026F, z0 - 0.075F, -0.020F, cy + 0.026F, z0 + 0.065F);
                submitBox(pose, collector, TEX_DARK, light, 0.020F, cy - 0.026F, z0 - 0.075F, 0.028F, cy + 0.026F, z0 + 0.065F);
                submitBox(pose, collector, TEX_DARK, light, -0.028F, cy + 0.020F, z0 - 0.075F, 0.028F, cy + 0.028F, z0 + 0.065F);
                submitBox(pose, collector, TEX_DARK, light, -0.028F, cy - 0.028F, z0 - 0.075F, 0.028F, cy - 0.020F, z0 + 0.065F);
                submitColoredBox(pose, collector, TEX_RETICLE, LightCoordsUtil.FULL_BRIGHT,
                        -0.0024F, cy - 0.0024F, z0 - 0.002F, 0.0024F, cy + 0.0024F, z0 + 0.002F, 60, 255, 110, 255, false);
                submitColoredBox(pose, collector, TEX_RETICLE, LightCoordsUtil.FULL_BRIGHT,
                        -0.0010F, cy - 0.016F, z0 - 0.001F, 0.0010F, cy - 0.003F, z0 + 0.001F, 60, 255, 110, 200, false);
            }
            case SCOPE_4X, SCOPE_8X -> {
                float len = optic == Optic.SCOPE_8X ? 0.135F : 0.105F;
                submitBox(pose, collector, TEX_DARK, light, -0.018F, y0, z0 - 0.06F, 0.018F, y0 + 0.022F, z0 + 0.05F);
                submitBox(pose, collector, TEX_DARK, light, -0.026F, cy - 0.026F, z0 - len, 0.026F, cy + 0.026F, z0 + len * 0.72F);
                submitBox(pose, collector, TEX_METAL, light, -0.032F, cy - 0.032F, z0 - len - 0.035F, 0.032F, cy + 0.032F, z0 - len);
            }
        }
    }

    private static void rotX(PoseStack pose, float deg) {
        if (Math.abs(deg) > 0.001F) {
            pose.mulPose(new Matrix4f().rotate(Axis.XP.rotationDegrees(deg)));
        }
    }

    private static void rotY(PoseStack pose, float deg) {
        if (Math.abs(deg) > 0.001F) {
            pose.mulPose(new Matrix4f().rotate(Axis.YP.rotationDegrees(deg)));
        }
    }

    private static void rotZ(PoseStack pose, float deg) {
        if (Math.abs(deg) > 0.001F) {
            pose.mulPose(new Matrix4f().rotate(Axis.ZP.rotationDegrees(deg)));
        }
    }

    private static void submitBox(PoseStack pose, SubmitNodeCollector collector, Identifier tex, int light,
                                  float x0, float y0, float z0, float x1, float y1, float z1) {
        submitColoredBox(pose, collector, tex, light, x0, y0, z0, x1, y1, z1, 255, 255, 255, 255, false);
    }

    private static void submitColoredBox(PoseStack pose, SubmitNodeCollector collector, Identifier tex, int light,
                                         float x0, float y0, float z0, float x1, float y1, float z1,
                                         int r, int g, int b, int a, boolean translucent) {
        var rt = translucent ? RenderTypes.entityTranslucent(tex) : RenderTypes.entityCutout(tex);
        collector.submitCustomGeometry(pose, rt, (p, vc) -> {
            Matrix4f m = p.pose();
            quad(p, m, vc, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, 0, 0, -1, r, g, b, a, light);
            quad(p, m, vc, x1, y0, z1, x1, y1, z1, x0, y1, z1, x0, y0, z1, 0, 0, 1, r, g, b, a, light);
            quad(p, m, vc, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0, 1, 0, r, g, b, a, light);
            quad(p, m, vc, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, 0, -1, 0, r, g, b, a, light);
            quad(p, m, vc, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, 1, 0, 0, r, g, b, a, light);
            quad(p, m, vc, x0, y0, z1, x0, y1, z1, x0, y1, z0, x0, y0, z0, -1, 0, 0, r, g, b, a, light);
        });
    }

    private static void submitBillboardQuad(PoseStack pose, SubmitNodeCollector collector, Identifier tex, int light, float sz, int alpha) {
        collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(tex), (p, vc) -> {
            Matrix4f m = p.pose();
            quad(p, m, vc, -sz, -sz, 0, -sz, sz, 0, sz, sz, 0, sz, -sz, 0, 0, 0, 1, 255, 220, 140, alpha, light);
            quad(p, m, vc, sz, -sz, 0, sz, sz, 0, -sz, sz, 0, -sz, -sz, 0, 0, 0, -1, 255, 220, 140, alpha, light);
        });
    }

    private static void quad(PoseStack.Pose p, Matrix4f m, VertexConsumer vc,
                             float x0, float y0, float z0,
                             float x1, float y1, float z1,
                             float x2, float y2, float z2,
                             float x3, float y3, float z3,
                             float nx, float ny, float nz,
                             int r, int g, int b, int a, int light) {
        vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a).setUv(0F, 1F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
        vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a).setUv(0F, 0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
        vc.addVertex(m, x2, y2, z2).setColor(r, g, b, a).setUv(1F, 0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
        vc.addVertex(m, x3, y3, z3).setColor(r, g, b, a).setUv(1F, 1F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
    }
}
