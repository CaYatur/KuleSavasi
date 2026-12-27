package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.gun.GunItem;
import com.cayadev.kulesavasi.net.ActionPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import org.joml.Matrix4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * Sıfır harici bağımlılıklı, Iris uyumlu FPS silah animasyon sistemi:
 * gerçek nişan alma (ADS), geri tepme/namlu kalkması, çok aşamalı şarjör değiştirme, çekme, yürüyüş salınımı ve nefes hareketi.
 */
public final class GunAnimator {
    private static float adsProgress = 0F;
    private static float prevAds = 0F;
    private static boolean adsSent = false;

    private static float recoil = 0F;
    private static float prevRecoil = 0F;
    private static float drawProgress = 0F;
    private static Gun lastGun = null;

    private GunAnimator() {
    }

    public static boolean isAiming() {
        return adsProgress > 0.35F;
    }

    public static float ads(float partialTick) {
        return Mth.lerp(partialTick, prevAds, adsProgress);
    }

    public static void triggerRecoil(Gun gun) {
        float kick = switch (gun) {
            case PISTOL -> 0.45F;
            case RIFLE -> 0.58F;
            case SHOTGUN -> 1.15F;
            case SNIPER -> 1.25F;
        };
        recoil = Math.min(1.4F, recoil + kick);
    }

    static void clear() {
        adsProgress = 0F;
        prevAds = 0F;
        adsSent = false;
        recoil = 0F;
        prevRecoil = 0F;
        drawProgress = 0F;
        lastGun = null;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        prevAds = adsProgress;
        prevRecoil = recoil;
        recoil *= 0.62F;
        if (recoil < 0.005F) {
            recoil = 0F;
        }
        Gun held = player == null ? null : GunItem.of(player.getMainHandItem());
        if (held != lastGun) {
            lastGun = held;
            drawProgress = held == null ? 0F : 1.0F;
        } else if (drawProgress > 0F) {
            drawProgress = Math.max(0F, drawProgress - 0.16F);
        }

        boolean reloading = GunHud.isReloading();
        boolean wantAds = held != null && !reloading && mc.gui.screen() == null && player != null && !player.isSpectator()
                && (KuleClient.ADS.isDown() || player.isCrouching());
        float target = wantAds ? 1.0F : 0.0F;
        adsProgress += (target - adsProgress) * 0.34F;
        if (Math.abs(adsProgress - target) < 0.01F) {
            adsProgress = target;
        }
        if (wantAds != adsSent && player != null && player.connection.hasChannel(ActionPayload.TYPE)) {
            adsSent = wantAds;
            ClientPacketDistributor.sendToServer(new ActionPayload(wantAds ? ActionPayload.ADS_ON : ActionPayload.ADS_OFF));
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
            case PISTOL -> 0.86F;
            case RIFLE -> 0.72F;
            case SHOTGUN -> 0.84F;
            case SNIPER -> 0.32F;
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
        // Keskin nişancı tam dürbündeyken el modeli gizlenir (dürbün kaplaması çizilir).
        if (gun == Gun.SNIPER && ads > 0.85F) {
            event.setCanceled(true);
            return;
        }

        PoseStack pose = event.getPoseStack();
        float kick = Mth.lerp(pt, prevRecoil, recoil);
        float time = (player.tickCount + pt);

        // 1. Nişan alma (ADS): silahı ekranın tam ortasına ve göz hizasına getir.
        if (ads > 0.001F) {
            float tx = switch (gun) {
                case PISTOL -> -0.34F;
                case RIFLE -> -0.38F;
                case SHOTGUN -> -0.36F;
                case SNIPER -> -0.39F;
            };
            float ty = switch (gun) {
                case PISTOL -> 0.14F;
                case RIFLE -> 0.12F;
                case SHOTGUN -> 0.10F;
                case SNIPER -> 0.14F;
            };
            pose.translate(tx * ads, ty * ads, 0.08F * ads);
        }

        // 2. Silah çekme animasyonu.
        if (drawProgress > 0.001F) {
            float d = drawProgress * drawProgress;
            pose.translate(0F, -0.35F * d, 0.12F * d);
            pose.mulPose(new Matrix4f().rotate(Axis.XP.rotationDegrees(-28F * d)));
        }

        // 3. Çok aşamalı şarjör değiştirme animasyonu (eğim -> şarjör çık/tak -> mekanizma çekme).
        int reloadPct = GunHud.reloadPercent();
        if (reloadPct >= 0) {
            float r = reloadPct / 100.0F;
            float dip = Mth.sin(r * (float) Math.PI);
            float magBump = (r > 0.45F && r < 0.72F) ? Mth.sin((r - 0.45F) / 0.27F * (float) Math.PI) * 0.08F : 0F;
            float boltKick = r > 0.80F ? Mth.sin((r - 0.80F) / 0.20F * (float) Math.PI) * 0.06F : 0F;
            pose.translate(-0.08F * dip, -0.18F * dip + magBump, 0.06F * dip + boltKick);
            pose.mulPose(new Matrix4f().rotate(Axis.ZP.rotationDegrees(26F * dip)));
            pose.mulPose(new Matrix4f().rotate(Axis.XP.rotationDegrees(-18F * dip)));
        }

        // 4. Ateş geri tepmesi ve namlu kalkması.
        if (kick > 0.001F) {
            float adsDamp = 1.0F - ads * 0.45F;
            pose.translate(0F, 0.025F * kick * adsDamp, 0.14F * kick * adsDamp);
            pose.mulPose(new Matrix4f().rotate(Axis.XP.rotationDegrees(10.5F * kick * adsDamp)));
        }

        // 5. İnce nefes salınımı ve yürüyüş hareketi (ADS sırasında azaltılır).
        float swayScale = 1.0F - ads * 0.82F;
        double speed = player.getDeltaMovement().horizontalDistance();
        float walk = (float) Math.min(1.0, speed * 5.0);
        float bobX = Mth.cos(time * 0.52F) * 0.018F * walk * swayScale;
        float bobY = Math.abs(Mth.sin(time * 0.52F)) * 0.016F * walk * swayScale;
        float idleY = Mth.sin(time * 0.09F) * 0.004F * swayScale;
        pose.translate(bobX, idleY - bobY, 0F);
    }
}
