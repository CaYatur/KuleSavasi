package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.gun.GunItem;
import com.cayadev.kulesavasi.net.ActionPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.joml.Matrix4f;

/**
 * CS / Fortnite / MrCrayfish kalitesinde, sıfır harici bağımlılıklı FPS silah motoru:
 * - Sol tık (basılı tut = tarama) = Ateş (kol sallama / blok kırma yok)
 * - Sağ tık (basılı tut) = Gerçek Nişan Alma (ADS) + FOV yakınlaştırma + dürbün
 * - Yaylı geri tepme + bırakınca pürüzsüz kamera toparlanması + silaha özgü mekanizma/pompa hareketi
 * - Koşma eğimi (sprint tilt), çok aşamalı şarjör değiştirme, çekme animasyonu, dinamik nişangâh sapması.
 */
public final class GunAnimator {
    private static float adsProgress = 0F;
    private static float prevAds = 0F;
    private static boolean adsSent = false;

    private static float sprintProgress = 0F;
    private static float prevSprint = 0F;

    private static float recoil = 0F;
    private static float prevRecoil = 0F;
    private static float recoilVel = 0F;
    private static float rollKick = 0F;
    private static float prevRollKick = 0F;
    private static float sprayBloom = 0F;
    private static float prevSprayBloom = 0F;
    private static float cameraRecoverPitch = 0F;
    private static int shotCycleTicks = 0;

    private static float drawProgress = 0F;
    private static Gun lastGun = null;
    private static boolean attackWasDown = false;
    private static int sprayDir = 1;

    private GunAnimator() {
    }

    public static boolean isAiming() {
        return adsProgress > 0.35F;
    }

    public static float ads(float partialTick) {
        return Mth.lerp(partialTick, prevAds, adsProgress);
    }

    /** Dinamik CS nişangâhı için anlık sapma değeri (0..1+). */
    public static float dynamicSpread(float partialTick) {
        LocalPlayer player = Minecraft.getInstance().player;
        float bloom = Mth.lerp(partialTick, prevSprayBloom, sprayBloom);
        if (player == null) {
            return bloom;
        }
        double move = player.getDeltaMovement().horizontalDistance();
        float moveFactor = (float) Math.min(1.0, move * 4.5);
        float airFactor = player.onGround() ? 0F : 0.65F;
        float crouchTight = player.isCrouching() ? 0.58F : 1.0F;
        return (0.12F + moveFactor * 0.55F + airFactor + bloom * 0.85F) * crouchTight;
    }

    public static void triggerRecoil(Gun gun) {
        LocalPlayer player = Minecraft.getInstance().player;
        float adsDamp = isAiming() ? 0.52F : 1.0F;
        float kick = switch (gun) {
            case PISTOL -> 0.52F;
            case RIFLE -> 0.62F;
            case SHOTGUN -> 1.28F;
            case SNIPER -> 1.38F;
        };
        recoil = Math.min(1.6F, recoil + kick);
        recoilVel = Math.min(0.45F, recoilVel + kick * 0.22F);
        sprayDir = -sprayDir;
        rollKick = sprayDir * (gun == Gun.SHOTGUN || gun == Gun.SNIPER ? 4.2F : 1.8F) * adsDamp;
        sprayBloom = Math.min(1.5F, sprayBloom + (gun == Gun.RIFLE ? 0.34F : gun == Gun.PISTOL ? 0.28F : 0.72F));
        shotCycleTicks = gun == Gun.SHOTGUN ? 12 : gun == Gun.SNIPER ? 16 : 0;

        if (player != null) {
            float pitchKick = adsDamp * switch (gun) {
                case PISTOL -> 0.95F;
                case RIFLE -> 1.05F + sprayBloom * 0.42F;
                case SHOTGUN -> 3.6F;
                case SNIPER -> 4.1F;
            };
            float yawSway = adsDamp * sprayDir * (gun == Gun.RIFLE ? 0.35F : 0.18F);
            player.setXRot(Math.max(-90F, player.getXRot() - pitchKick));
            player.setYRot(player.getYRot() + yawSway);
            cameraRecoverPitch = Math.min(6.0F, cameraRecoverPitch + pitchKick * 0.58F);
        }
    }

    static void clear() {
        adsProgress = 0F;
        prevAds = 0F;
        adsSent = false;
        sprintProgress = 0F;
        prevSprint = 0F;
        recoil = 0F;
        prevRecoil = 0F;
        recoilVel = 0F;
        rollKick = 0F;
        prevRollKick = 0F;
        sprayBloom = 0F;
        prevSprayBloom = 0F;
        cameraRecoverPitch = 0F;
        shotCycleTicks = 0;
        drawProgress = 0F;
        lastGun = null;
        attackWasDown = false;
    }

    /** Sol tık (ateş) ve Sağ tık (ADS) için vanilla kol sallama / blok kırma / eşya kullanımını tamamen keser. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || player.isSpectator() || mc.gui.screen() != null) {
            return;
        }
        Gun held = GunItem.of(player.getMainHandItem());
        if (held == null) {
            return;
        }
        if (event.isAttack() || event.isUseItem()) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getLevel().isClientSide() && GunItem.of(event.getEntity().getMainHandItem()) != null) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAttackEntity(AttackEntityEvent event) {
        if (event.getEntity().level().isClientSide() && GunItem.of(event.getEntity().getMainHandItem()) != null) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        prevAds = adsProgress;
        prevSprint = sprintProgress;
        prevRecoil = recoil;
        prevRollKick = rollKick;
        prevSprayBloom = sprayBloom;

        // Sönümlü yay geri tepme fiziği.
        recoilVel = (recoilVel - recoil * 0.42F) * 0.56F;
        recoil = Math.max(0F, recoil + recoilVel);
        if (recoil < 0.005F && Math.abs(recoilVel) < 0.005F) {
            recoil = 0F;
            recoilVel = 0F;
        }
        rollKick *= 0.65F;
        if (Math.abs(rollKick) < 0.02F) {
            rollKick = 0F;
        }
        sprayBloom *= 0.80F;
        if (sprayBloom < 0.005F) {
            sprayBloom = 0F;
        }
        if (shotCycleTicks > 0) {
            shotCycleTicks--;
        }

        Gun held = player == null ? null : GunItem.of(player.getMainHandItem());
        if (held != lastGun) {
            lastGun = held;
            drawProgress = held == null ? 0F : 1.0F;
            cameraRecoverPitch = 0F;
            attackWasDown = false;
        } else if (drawProgress > 0F) {
            drawProgress = Math.max(0F, drawProgress - 0.16F);
        }

        boolean canControl = held != null && mc.gui.screen() == null && player != null && !player.isSpectator();
        boolean attackDown = canControl && mc.options.keyAttack.isDown();
        boolean reloading = GunHud.isReloading();

        // Sol tık = Ateş! Tüfekte basılı tutunca kesintisiz tam otomatik tarama; diğer silahlarda net tekli/pompalı/sürgülü atış.
        if (attackDown && !reloading && player.connection.hasChannel(ActionPayload.TYPE)) {
            if (!attackWasDown || held == Gun.RIFLE) {
                ClientPacketDistributor.sendToServer(new ActionPayload(ActionPayload.FIRE));
            }
        }
        attackWasDown = attackDown;

        // Tetiği bırakınca yumuşak yaylı kamera toparlanması.
        if (!attackDown && cameraRecoverPitch > 0.01F && player != null) {
            float step = Math.min(cameraRecoverPitch, Math.max(0.12F, cameraRecoverPitch * 0.24F));
            player.setXRot(Math.min(90F, player.getXRot() + step));
            cameraRecoverPitch -= step;
        }

        // Sağ tık basılı tut (veya Z tuşu) = Gerçek ADS nişan alma!
        boolean wantAds = canControl && !reloading && (mc.options.keyUse.isDown() || KuleClient.ADS.isDown());
        float targetAds = wantAds ? 1.0F : 0.0F;
        adsProgress += (targetAds - adsProgress) * 0.36F;
        if (Math.abs(adsProgress - targetAds) < 0.01F) {
            adsProgress = targetAds;
        }
        if (wantAds != adsSent && player != null && player.connection.hasChannel(ActionPayload.TYPE)) {
            adsSent = wantAds;
            ClientPacketDistributor.sendToServer(new ActionPayload(wantAds ? ActionPayload.ADS_ON : ActionPayload.ADS_OFF));
        }

        // Koşma eğimi (sprint tilt).
        boolean sprinting = canControl && !wantAds && !reloading && player.isSprinting();
        float targetSprint = sprinting ? 1.0F : 0.0F;
        sprintProgress += (targetSprint - sprintProgress) * 0.25F;
        if (Math.abs(sprintProgress - targetSprint) < 0.01F) {
            sprintProgress = targetSprint;
        }
    }

    @SubscribeEvent
    public static void onFov(ComputeFovModifierEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        Gun held = player == null ? null : GunItem.of(player.getMainHandItem());
        if (held == null || adsProgress <= 0.01F) {
            return;
        }
        float zoom = switch (held) {
            case PISTOL -> 0.85F;
            case RIFLE -> 0.70F;
            case SHOTGUN -> 0.82F;
            case SNIPER -> 0.30F;
        };
        float factor = Mth.lerp(adsProgress, 1.0F, zoom);
        event.setNewFovModifier(event.getNewFovModifier() * factor);
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        Gun gun = GunItem.of(event.getItemStack());
        if (gun == null) {
            return;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        float pt = event.getPartialTick();
        float ads = Mth.lerp(pt, prevAds, adsProgress);
        // Keskin nişancı tam dürbündeyken el modeli gizlenir (taktik dürbün kaplaması çizilir).
        if (gun == Gun.SNIPER && ads > 0.85F) {
            event.setCanceled(true);
            return;
        }

        PoseStack pose = event.getPoseStack();
        float kick = Mth.lerp(pt, prevRecoil, recoil);
        float roll = Mth.lerp(pt, prevRollKick, rollKick);
        float sprint = Mth.lerp(pt, prevSprint, sprintProgress);
        float time = (player.tickCount + pt);

        // 1. Nişan alma (ADS): nişangâhı (tüfekte holografik nokta, tabanca ve pompalıda gez-arpacık,
        //    keskin nişancıdaki dürbün ekseni) kamera ekseninin tam ortasına getir. Değerler modeldeki
        //    nişangâh konumu, elde tutma dönüşümü ve kol dönüşümünden hesaplandı.
        if (ads > 0.001F) {
            float tx = switch (gun) {
                case PISTOL -> -0.6100F;
                case RIFLE -> -0.5913F;
                case SHOTGUN -> -0.5913F;
                case SNIPER -> -0.5850F;
            };
            float ty = switch (gun) {
                case PISTOL -> 0.2964F;
                case RIFLE -> 0.2449F;
                case SHOTGUN -> 0.2936F;
                case SNIPER -> 0.2548F;
            };
            // Solak oyuncuda kol ve model yatayda aynalanır.
            float side = player.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT ? -1F : 1F;
            pose.translate(side * tx * ads, ty * ads, 0.09F * ads);
        }

        // 2. Koşma eğimi (sprint tilt): koşarken silahı çapraz aşağı indir.
        if (sprint > 0.001F) {
            pose.translate(-0.10F * sprint, -0.09F * sprint, -0.02F * sprint);
            pose.mulPose(new Matrix4f().rotate(Axis.YP.rotationDegrees(28F * sprint)));
            pose.mulPose(new Matrix4f().rotate(Axis.XP.rotationDegrees(-14F * sprint)));
            pose.mulPose(new Matrix4f().rotate(Axis.ZP.rotationDegrees(10F * sprint)));
        }

        // 3. Silah çekme (equip/draw) animasyonu.
        if (drawProgress > 0.001F) {
            float d = drawProgress * drawProgress;
            pose.translate(0F, -0.35F * d, 0.12F * d);
            pose.mulPose(new Matrix4f().rotate(Axis.XP.rotationDegrees(-28F * d)));
        }

        // 4. Çok aşamalı şarjör değiştirme animasyonu (yan eğ -> şarjör çık/tak -> mekanizma çekme).
        int reloadPct = GunHud.reloadPercent();
        if (reloadPct >= 0) {
            float r = reloadPct / 100.0F;
            float dip = Mth.sin(r * (float) Math.PI);
            float magBump = (r > 0.45F && r < 0.72F) ? Mth.sin((r - 0.45F) / 0.27F * (float) Math.PI) * 0.09F : 0F;
            float boltKick = r > 0.80F ? Mth.sin((r - 0.80F) / 0.20F * (float) Math.PI) * 0.07F : 0F;
            pose.translate(-0.09F * dip, -0.20F * dip + magBump, 0.07F * dip + boltKick);
            pose.mulPose(new Matrix4f().rotate(Axis.ZP.rotationDegrees(28F * dip)));
            pose.mulPose(new Matrix4f().rotate(Axis.XP.rotationDegrees(-20F * dip)));
        }

        // 5. Yaylı ateş geri tepmesi, namlu kalkması, yan sallanma ve pompalı/sürgü döngüsü.
        if (kick > 0.001F || Math.abs(roll) > 0.01F) {
            float adsDamp = 1.0F - ads * 0.48F;
            pose.translate(0F, 0.028F * kick * adsDamp, 0.16F * kick * adsDamp);
            pose.mulPose(new Matrix4f().rotate(Axis.XP.rotationDegrees(11.5F * kick * adsDamp)));
            pose.mulPose(new Matrix4f().rotate(Axis.ZP.rotationDegrees(roll)));
        }
        if (shotCycleTicks > 0 && (gun == Gun.SHOTGUN || gun == Gun.SNIPER)) {
            float c = Mth.sin(shotCycleTicks / (gun == Gun.SHOTGUN ? 12.0F : 16.0F) * (float) Math.PI);
            pose.translate(-0.04F * c, -0.03F * c, 0.05F * c);
            pose.mulPose(new Matrix4f().rotate(Axis.ZP.rotationDegrees((gun == Gun.SHOTGUN ? 12F : 18F) * c)));
        }

        // 6. Doğal yürüyüş salınımı ve ince nefes hareketi (ADS sırasında sakinleşir).
        float swayScale = 1.0F - ads * 0.85F;
        double speed = player.getDeltaMovement().horizontalDistance();
        float walk = (float) Math.min(1.0, speed * 5.2);
        float bobX = Mth.cos(time * 0.54F) * 0.020F * walk * swayScale;
        float bobY = Math.abs(Mth.sin(time * 0.54F)) * 0.018F * walk * swayScale;
        float idleY = Mth.sin(time * 0.09F) * 0.004F * swayScale;
        pose.translate(bobX, idleY - bobY, 0F);
    }
}
