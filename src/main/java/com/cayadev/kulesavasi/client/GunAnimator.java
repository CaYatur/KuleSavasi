package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.core.gun.FireMode;
import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.core.gun.GunState;
import com.cayadev.kulesavasi.gun.GunItem;
import com.cayadev.kulesavasi.net.ActionPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * TaCZ / CoD Seviyesi FPS Silah Animasyon & Kontrol Motoru:
 * - Sol tık = Ateş (Tam Otomatik / Seri / Tekli mod uyumlu, kesirli tick ateş hızı)
 * - Sağ tık = Matematiksel sıfır sapmalı göz hizalı ADS + optik FOV yakınlaştırma
 * - Yaylı geri tepme, kamera toparlanması, fare ataleti (sway), 8-şekilli yürüme salınımı,
 *   iniş darbesi (landing dip), taktik koşu, [Y] silah inceleme, sürgü/pompa/namlu alevi zamanlayıcıları!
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

    // Fare ataleti (sway) + yürüme salınımı + iniş darbesi
    private static float swayX = 0F, prevSwayX = 0F;
    private static float swayY = 0F, prevSwayY = 0F;
    private static float lastYaw = 0F, lastPitch = 0F;
    private static float bobPhase = 0F, prevBobPhase = 0F;
    private static float bobAmp = 0F, prevBobAmp = 0F;
    private static float landDip = 0F, prevLandDip = 0F;
    private static boolean wasOnGround = true;

    // Mekanik zamanlayıcılar
    private static int muzzleFlashTicks = 0;
    private static int boltCycleTicks = 0;
    private static int boltCycleMax = 12;
    private static float inspectProgress = 0F;
    private static float prevInspect = 0F;
    private static boolean inspecting = false;

    private static float drawProgress = 0F;
    private static float prevDraw = 0F;
    private static Gun lastGun = null;
    private static boolean attackWasDown = false;
    private static double clientFireAccum = 0.0;
    private static int sprayDir = 1;

    private GunAnimator() {
    }

    public static boolean isAiming() {
        return adsProgress > 0.35F;
    }

    public static float ads(float partialTick) {
        return Mth.lerp(partialTick, prevAds, adsProgress);
    }

    public static void startInspect() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && GunItem.of(player.getMainHandItem()) != null && !GunHud.isReloading()) {
            inspecting = true;
            inspectProgress = 0F;
            prevInspect = 0F;
        }
    }

    /** Dinamik CS nişangâhı için anlık sapma değeri (0..1+). */
    public static float dynamicSpread(float partialTick) {
        LocalPlayer player = Minecraft.getInstance().player;
        float bloom = Mth.lerp(partialTick, prevSprayBloom, sprayBloom);
        if (player == null) {
            return bloom;
        }
        ItemStack stack = player.getMainHandItem();
        GunState st = GunItem.state(stack);
        float laserTight = st != null && st.hasLaser() ? 0.60F : 1.0F;
        double move = player.getDeltaMovement().horizontalDistance();
        float moveFactor = (float) Math.min(1.0, move * 4.5);
        float airFactor = player.onGround() ? 0F : 0.65F;
        float crouchTight = player.isCrouching() ? 0.58F : 1.0F;
        return (0.12F + moveFactor * 0.55F + airFactor + bloom * 0.85F) * crouchTight * laserTight;
    }

    public static void triggerRecoil(Gun gun, GunState state) {
        LocalPlayer player = Minecraft.getInstance().player;
        float adsDamp = isAiming() ? 0.52F : 1.0F;
        float pitchBase = state != null ? state.effectiveRecoilPitch(gun) : gun.recoilPitch();
        float yawBase = state != null ? state.effectiveRecoilYaw(gun) : gun.recoilYaw();

        float kick = Math.min(1.6F, 0.35F + pitchBase * 0.25F);
        recoil = Math.min(1.8F, recoil + kick);
        recoilVel = Math.min(0.48F, recoilVel + kick * 0.24F);
        sprayDir = -sprayDir;
        rollKick = sprayDir * Math.min(4.8F, 1.2F + yawBase * 2.5F) * adsDamp;
        sprayBloom = Math.min(1.6F, sprayBloom + (gun.weaponClass() == Gun.WeaponClass.SHOTGUN ? 0.72F : 0.26F));
        muzzleFlashTicks = 2;
        inspecting = false;

        if (gun.isBoltAction()) {
            boltCycleMax = 16;
            boltCycleTicks = 16;
        } else if (gun.isPumpAction()) {
            boltCycleMax = 12;
            boltCycleTicks = 12;
        }

        if (player != null) {
            float pitchKick = adsDamp * (pitchBase * (1.0F + sprayBloom * 0.18F));
            float yawSway = adsDamp * sprayDir * yawBase;
            player.setXRot(Math.max(-90F, player.getXRot() - pitchKick));
            player.setYRot(player.getYRot() + yawSway);
            cameraRecoverPitch = Math.min(6.5F, cameraRecoverPitch + pitchKick * 0.56F);
        }
    }

    static void clear() {
        adsProgress = prevAds = 0F;
        adsSent = false;
        sprintProgress = prevSprint = 0F;
        recoil = prevRecoil = recoilVel = 0F;
        rollKick = prevRollKick = 0F;
        sprayBloom = prevSprayBloom = 0F;
        cameraRecoverPitch = 0F;
        swayX = prevSwayX = swayY = prevSwayY = 0F;
        bobPhase = prevBobPhase = bobAmp = prevBobAmp = 0F;
        landDip = prevLandDip = 0F;
        muzzleFlashTicks = boltCycleTicks = 0;
        inspectProgress = prevInspect = 0F;
        inspecting = false;
        drawProgress = prevDraw = 0F;
        lastGun = null;
        attackWasDown = false;
        clientFireAccum = 0.0;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || player.isSpectator() || mc.gui.screen() != null) {
            return;
        }
        if (GunItem.of(player.getMainHandItem()) == null) {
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
        prevSwayX = swayX;
        prevSwayY = swayY;
        prevBobPhase = bobPhase;
        prevBobAmp = bobAmp;
        prevLandDip = landDip;
        prevDraw = drawProgress;
        prevInspect = inspectProgress;

        // Sönümlü yay geri tepme fiziği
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
        if (muzzleFlashTicks > 0) {
            muzzleFlashTicks--;
        }
        if (boltCycleTicks > 0) {
            boltCycleTicks--;
        }

        if (player == null) {
            return;
        }

        // Fare ataleti (mouse inertia sway)
        float dYaw = Mth.wrapDegrees(player.getYRot() - lastYaw);
        float dPitch = player.getXRot() - lastPitch;
        lastYaw = player.getYRot();
        lastPitch = player.getXRot();
        float targetSwayX = Mth.clamp(-dYaw * 0.0022F, -0.045F, 0.045F);
        float targetSwayY = Mth.clamp(-dPitch * 0.0020F, -0.038F, 0.038F);
        swayX += (targetSwayX - swayX) * 0.35F;
        swayY += (targetSwayY - swayY) * 0.35F;

        // 8-şekilli yürüme salınımı & iniş darbesi
        double speed = player.getDeltaMovement().horizontalDistance();
        boolean onGround = player.onGround();
        if (onGround && !wasOnGround) {
            landDip = 0.055F;
        }
        wasOnGround = onGround;
        landDip *= 0.72F;
        float targetBob = onGround && speed > 0.02 ? (float) Math.min(1.0, speed * 5.0) : 0F;
        bobAmp += (targetBob - bobAmp) * 0.22F;
        bobPhase += onGround && speed > 0.02 ? (float) (speed * 2.2) : 0F;

        ItemStack heldStack = player.getMainHandItem();
        Gun held = GunItem.of(heldStack);
        if (held != lastGun || player.isDeadOrDying()) {
            lastGun = player.isDeadOrDying() ? null : held;
            drawProgress = (held == null || player.isDeadOrDying()) ? 0F : 1.0F;
            adsProgress = prevAds = 0F;
            if (adsSent && player.connection.hasChannel(ActionPayload.TYPE)) {
                adsSent = false;
                ClientPacketDistributor.sendToServer(new ActionPayload(ActionPayload.ADS_OFF));
            }
            cameraRecoverPitch = 0F;
            attackWasDown = false;
            clientFireAccum = 0.0;
            inspecting = false;
            inspectProgress = 0F;
        } else if (drawProgress > 0F) {
            drawProgress = Math.max(0F, drawProgress - 0.16F);
        }

        if (inspecting) {
            inspectProgress += 0.025F;
            if (inspectProgress >= 1.0F) {
                inspecting = false;
                inspectProgress = 0F;
            }
        }

        boolean canControl = !player.isSpectator() && mc.gui.screen() == null && held != null;
        boolean attackDown = canControl && mc.options.keyAttack.isDown();
        boolean reloading = GunHud.isReloading();
        GunState st = held == null ? null : GunItem.state(heldStack);

        if (clientFireAccum > 0) {
            clientFireAccum = Math.max(0.0, clientFireAccum - 1.0);
        }

        // Sol tık = Ateş! (Otomatik modda basılı tutunca kesintisiz tarama; tekli/seride tıklama başına atış; pompalı doldururken kesilebilir)
        if (attackDown && st != null && player.connection.hasChannel(ActionPayload.TYPE)) {
            boolean canInterrupt = reloading && held.shellByShell() && st.loaded() > 0;
            if (!reloading || canInterrupt) {
                boolean autoMode = st.fireMode() == FireMode.AUTO;
                if ((!attackWasDown || autoMode) && clientFireAccum <= 0.05) {
                    ClientPacketDistributor.sendToServer(new ActionPayload(ActionPayload.FIRE));
                    clientFireAccum = held.ticksPerShot();
                    if (st.totalRounds() > 0) {
                        triggerRecoil(held, st);
                    }
                }
            }
        }
        attackWasDown = attackDown;

        // Tetiği bırakınca pürüzsüz kamera toparlanması
        if (!attackDown && cameraRecoverPitch > 0.01F) {
            float step = Math.min(cameraRecoverPitch, Math.max(0.12F, cameraRecoverPitch * 0.24F));
            player.setXRot(Math.min(90F, player.getXRot() + step));
            cameraRecoverPitch -= step;
        }

        // Sağ tık basılı tut = Gerçek Göz Hizalı ADS!
        boolean wantAds = canControl && !reloading && (mc.options.keyUse.isDown() || KuleClient.ADS.isDown());
        if (wantAds) {
            inspecting = false;
        }
        float adsSpeed = st != null ? 0.34F * st.optic().adsSpeedMult() : 0.34F;
        float targetAds = wantAds ? 1.0F : 0.0F;
        adsProgress += (targetAds - adsProgress) * adsSpeed;
        if (Math.abs(adsProgress - targetAds) < 0.008F) {
            adsProgress = targetAds;
        }
        if (wantAds != adsSent && player.connection.hasChannel(ActionPayload.TYPE)) {
            adsSent = wantAds;
            ClientPacketDistributor.sendToServer(new ActionPayload(wantAds ? ActionPayload.ADS_ON : ActionPayload.ADS_OFF));
        }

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
        if (player == null || adsProgress <= 0.01F) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        Gun held = GunItem.of(stack);
        if (held == null) {
            return;
        }
        GunState st = GunItem.state(stack);
        float targetFov = st.optic().fovFactor();
        float factor = Mth.lerp(adsProgress, 1.0F, targetFov);
        event.setNewFovModifier(event.getNewFovModifier() * factor);
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        ItemStack stack = event.getItemStack();
        Gun gun = GunItem.of(stack);
        if (gun == null) {
            return;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        // Vanilla el çizimini iptal et -> kendi eklemli 3B viewmodelimizi kamera kökeninden çiz!
        event.setCanceled(true);

        float pt = event.getPartialTick();
        float ads = Mth.lerp(pt, prevAds, adsProgress);
        GunState st = GunItem.state(stack);

        // 4x/8x dürbün tam ADS'deyken viewmodel gizlenir, keskin dürbün kaplaması çizilir!
        if (st.optic().scopeOverlay() && ads > 0.85F) {
            return;
        }

        float kick = Mth.lerp(pt, prevRecoil, recoil);
        float roll = Mth.lerp(pt, prevRollKick, rollKick);
        float sprint = Mth.lerp(pt, prevSprint, sprintProgress);
        float draw = Mth.lerp(pt, prevDraw, drawProgress);
        float inspect = inspecting ? Mth.lerp(pt, prevInspect, inspectProgress) : 0F;
        float sx = Mth.lerp(pt, prevSwayX, swayX);
        float sy = Mth.lerp(pt, prevSwayY, swayY);
        float phase = Mth.lerp(pt, prevBobPhase, bobPhase);
        float amp = Mth.lerp(pt, prevBobAmp, bobAmp);
        float bobX = Mth.cos(phase) * 0.012F * amp;
        float bobY = Math.abs(Mth.sin(phase)) * 0.014F * amp;
        float land = Mth.lerp(pt, prevLandDip, landDip);
        float flashAlpha = muzzleFlashTicks > 0 ? Math.min(1.0F, (muzzleFlashTicks - pt * 0.5F) / 2.0F) : 0F;
        float bolt = boltCycleTicks > 0 ? Mth.sin((boltCycleTicks / (float) Math.max(1, boltCycleMax)) * (float) Math.PI) : 0F;
        boolean reloading = GunHud.isReloading();
        float relProg = GunHud.reloadProgress();

        GunViewmodelRenderer.render(
                gun, st,
                event.getPoseStack(),
                event.getSubmitNodeCollector(),
                event.getPackedLight(),
                ads, kick, roll, sprint, draw, inspect,
                relProg, reloading,
                sx, sy, bobX, bobY, land,
                flashAlpha, bolt,
                player.tickCount + pt,
                Minecraft.getInstance().options.mainHand().get() == HumanoidArm.LEFT,
                player
        );
    }
}
