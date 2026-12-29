package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.KuleConfig;
import com.cayadev.kulesavasi.core.gun.AmmoRules;
import com.cayadev.kulesavasi.core.gun.FireClock;
import com.cayadev.kulesavasi.core.gun.FireMode;
import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.core.gun.GunState;
import com.cayadev.kulesavasi.core.gun.RecoilPattern;
import com.cayadev.kulesavasi.core.gun.SpreadModel;
import com.cayadev.kulesavasi.gun.GunItem;
import com.cayadev.kulesavasi.item.ModSounds;
import com.cayadev.kulesavasi.net.ActionPayload;
import com.cayadev.kulesavasi.net.GunPayload;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Silahın istemci beyni. Her karede bir kez çalışır: tetik, atış saati, geri tepme, nişan, doldurma saati ve
 * görünümü oynatan yaylar burada ilerler. Tick'e bağlı hiçbir hareket yoktur, bu yüzden kare hızı ne olursa olsun akıcıdır.
 */
public final class GunAnimator {
    private static final double TICK = 1.0 / 20;
    /** Hazır olmadan önce basılan tetik bu süre saklanır (saniye). */
    private static final double CLICK_MEMORY = 0.22;

    private static long lastNanos;
    /** İstemci saati, tick. Yalnız oyun durmamışken ilerler. */
    private static double now;

    private static Gun held;
    private static int slot = -1;
    private static FireClock clock = FireClock.client();
    private static double clickAt = -99;
    private static boolean attackWasDown;
    private static boolean wantedFire;
    private static final Deque<Double> BURST = new ArrayDeque<>();

    // Mermi öngörüsü: sunucudan onay gelmemiş atışlar
    private static final Deque<Double> UNCONFIRMED = new ArrayDeque<>();
    private static int seenRounds = -1;
    /** Sunucunun art arda saymadığı atışlar. Üçü geçince gösteri susar; oyuncu boşa ateş ettiğini görsün. */
    private static int lost;

    private static double shotAt = -99;
    private static double shotInterval = 2;
    private static int shotIndex;
    private static boolean tailDue;
    private static double cycleAt = -99;
    private static double cycleTicks = 1;
    private static int cycleStage = 3;
    private static double bloom;
    private static float flashSpin;

    private static boolean adsSent;
    private static double ads;
    private static double sprint;
    private static double draw;
    private static double inspectAt = -999;

    // Kamera geri tepmesi
    private static double pendingPitch;
    private static double pendingYaw;
    private static double owedPitch;
    private static float lastPitch;
    private static float lastYaw;

    // Doldurma
    private static double reloadAt = -1;
    private static double reloadTicks = 1;
    private static boolean tactical;
    private static double shellAt;
    private static double shellHold;
    private static boolean reloadEnding;

    private static final Spring KICK_BACK = new Spring(430, 30);
    private static final Spring KICK_PITCH = new Spring(320, 24);
    private static final Spring KICK_YAW = new Spring(260, 20);
    private static final Spring KICK_ROLL = new Spring(260, 19);
    private static final Spring SWAY_X = new Spring(130, 17);
    private static final Spring SWAY_Y = new Spring(130, 17);
    private static final Spring LAND = new Spring(150, 15);
    private static final Spring CAMERA_ROLL = new Spring(300, 20);
    private static double bobPhase;
    private static double bobAmount;
    private static boolean wasOnGround = true;
    private static double fallSpeed;

    private GunAnimator() {
    }

    // --- Başkalarının baktığı değerler

    public static boolean isAiming() {
        return ads > 0.35;
    }

    /** Nişana geçiş, yumuşatılmış 0..1. */
    static float ads() {
        return GunPose.ease((float) ads);
    }

    static boolean reloadingNow() {
        return GunHud.isReloading();
    }

    static float reloadProgress() {
        return reloadAt < 0 ? 0F : (float) Math.clamp((now - reloadAt) / reloadTicks, 0, 1);
    }

    static boolean laserOn() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || held == null || draw > .2 || Minecraft.getInstance().options.getCameraType().isFirstPerson() && scoped()) {
            return false;
        }
        GunState state = GunItem.state(player.getMainHandItem());
        return state != null && state.hasLaser() && held.supportsUnderbarrel() && !player.isSpectator();
    }

    /** 4x veya 8x dürbünden bakıyor. */
    static boolean scoped() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || held == null || ads < .8) {
            return false;
        }
        GunState state = GunItem.state(player.getMainHandItem());
        return state != null && state.optic().scopeOverlay();
    }

    /** Sunucunun atışı dağıtacağı yarıçap, derece. Nişangâh bunu çizer. */
    static double spread(LocalPlayer player, Gun gun, GunState state) {
        double speed = Math.min(1, player.position().subtract(player.xOld, player.yOld, player.zOld).horizontalDistance());
        return SpreadModel.degrees(gun, state, ads, speed, player.onGround(), player.isShiftKeyDown(), player.isSprinting(), bloom);
    }

    static float shotPulse() {
        return (float) Math.max(0, 1 - (now - shotAt) * TICK / .12);
    }

    public static void startInspect() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && held != null && !GunHud.isReloading() && ads < .1) {
            inspectAt = now;
        }
    }

    static void clear() {
        held = null;
        slot = -1;
        reset();
        ads = sprint = 0;
        adsSent = false;
        for (Spring spring : new Spring[] {KICK_BACK, KICK_PITCH, KICK_YAW, KICK_ROLL, SWAY_X, SWAY_Y, LAND, CAMERA_ROLL}) {
            spring.reset();
        }
    }

    private static void reset() {
        clock = FireClock.client();
        clickAt = shotAt = cycleAt = -99;
        cycleStage = 3;
        inspectAt = -999;
        BURST.clear();
        UNCONFIRMED.clear();
        seenRounds = -1;
        lost = 0;
        shotIndex = 0;
        tailDue = false;
        bloom = 0;
        pendingPitch = pendingYaw = owedPitch = 0;
        reloadAt = -1;
        reloadEnding = false;
        shellHold = 0;
        wantedFire = false;
    }

    // --- Sunucudan gelen durum

    /** Doldurma başladı, sürüyor veya bitti; ilerlemeyi istemci kendi saatiyle sayar. */
    static void serverState(GunPayload before, GunPayload next) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || held == null) {
            return;
        }
        GunState state = GunItem.state(player.getMainHandItem());
        if (state == null) {
            return;
        }
        if (next.reload() >= 0 && before.reload() < 0) {
            tactical = next.reload() == 1;
            reloadAt = now;
            shellAt = now;
            reloadEnding = false;
            inspectAt = -999;
            reloadTicks = held.shellByShell()
                    ? Math.max(1, state.effectiveClip(held) - state.loaded()) * (double) state.effectiveShellTicks(held)
                    : state.effectiveReloadTicks(held, tactical);
        } else if (next.reload() < 0 && before.reload() >= 0) {
            if (held.shellByShell()) {
                reloadAt = -1;
                if (!tactical && now - shotAt > 3) {
                    startCycle(16);
                    cycleStage = 3;
                }
            } else if (reloadProgress() > .8F) {
                reloadEnding = true;
            } else {
                reloadAt = -1;
                draw = Math.max(draw, .3);
            }
        } else if (next.reload() >= 0 && next.loaded() > before.loaded()) {
            shellAt = now;
        }
    }

    // --- Girişler

    /** Tıklama, kareler ve tick'ler arasında kaybolmasın diye basıldığı anda yazılır. */
    @SubscribeEvent
    public static void onMouse(InputEvent.MouseButton.Post event) {
        if (event.getAction() == InputConstants.PRESS && bound(Minecraft.getInstance().options.keyAttack, InputConstants.Type.MOUSE, event.getButton())) {
            click();
        }
    }

    private static boolean bound(KeyMapping key, InputConstants.Type type, int code) {
        return key.getKey().getType() == type && key.getKey().getValue() == code;
    }

    private static void click() {
        if (held != null && Minecraft.getInstance().gui.screen() == null) {
            clickAt = now;
        }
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

    // --- Kare

    @SubscribeEvent
    public static void onFrame(RenderFrameEvent.Pre event) {
        long nanos = System.nanoTime();
        double seconds = Math.clamp((nanos - lastNanos) / 1e9, 0, 0.1);
        lastNanos = nanos;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.isPaused()) {
            return;
        }
        now += seconds / TICK;
        ItemStack stack = player.getMainHandItem();
        Gun gun = player.isDeadOrDying() || player.isSpectator() ? null : GunItem.of(stack);
        int selected = player.getInventory().getSelectedSlot();
        if (gun != held || gun != null && selected != slot) {
            switched(player, gun, selected);
        }
        GunState state = gun == null ? null : GunItem.state(stack);
        if (state == null) {
            aim(player, false, 6, seconds);
            attackWasDown = mc.options.keyAttack.isDown();
            lastPitch = player.getXRot();
            lastYaw = player.getYRot();
            return;
        }
        confirm(state);
        if (reloadEnding && now - reloadAt >= reloadTicks) {
            reloadAt = -1;
            reloadEnding = false;
        }

        boolean control = mc.gui.screen() == null && !player.isSpectator();
        mouse(player);
        trigger(player, gun, state, control && mc.options.keyAttack.isDown(), control);
        burst(player, gun, state);
        cycle(player, gun);

        boolean wantAds = control && !GunHud.isReloading() && draw < .5 && (mc.options.keyUse.isDown() || KuleClient.ADS.isDown());
        if (wantAds) {
            inspectAt = -999;
        }
        aim(player, wantAds, gun.adsTicks() / state.optic().adsSpeedMult(), seconds);
        recoil(player, seconds);
        move(player, seconds);

        bloom = SpreadModel.decay(bloom, seconds / TICK);
        draw = Math.max(0, draw - seconds / TICK / gun.drawTicks());
        if (now - shotAt > RecoilPattern.RESET_TICKS) {
            shotIndex = 0;
        }
        if (tailDue && now - shotAt > shotInterval + 1.2) {
            tailDue = false;
            if (!state.suppressed()) {
                GunFx.tail(player, gun);
            }
        }
        boolean running = control && !wantAds && !GunHud.isReloading() && player.isSprinting() && now - shotAt > 7 && now - inspectAt > 60;
        sprint += ((running ? 1 : 0) - sprint) * (1 - Math.exp(-seconds * (running ? 9 : 16)));
        lastPitch = player.getXRot();
        lastYaw = player.getYRot();
    }

    private static void switched(LocalPlayer player, Gun gun, int selected) {
        held = gun;
        slot = selected;
        reset();
        ads = 0;
        if (adsSent) {
            send(player, ActionPayload.ADS_OFF);
            adsSent = false;
        }
        draw = gun == null ? 0 : 1;
        attackWasDown = Minecraft.getInstance().options.keyAttack.isDown();
        if (gun != null) {
            GunFx.local(player, ModSounds.DRAW.get(), .45F, gun.sidearm() ? 1.15F : 1F);
        }
    }

    /** Sunucudan gelen mermi sayısıyla kendi attıklarını eşleştirir. */
    private static void confirm(GunState state) {
        int rounds = state.totalRounds();
        if (seenRounds > rounds) {
            lost = 0;
        }
        for (int gone = seenRounds - rounds; gone > 0 && !UNCONFIRMED.isEmpty(); gone--) {
            UNCONFIRMED.pollFirst();
        }
        seenRounds = rounds;
        while (!UNCONFIRMED.isEmpty() && now - UNCONFIRMED.peekFirst() > 30) {
            UNCONFIRMED.pollFirst();
            lost++;
        }
    }

    private static int rounds(GunState state) {
        return Math.max(0, state.totalRounds() - UNCONFIRMED.size());
    }

    /** Sunucu atışı kabul edecek mi: karar sunucudan gelir, istemci tahmin yürütmez. */
    private static boolean allowed(LocalPlayer player) {
        return GunHud.state().ready() && !player.isSleeping();
    }

    private static void trigger(LocalPlayer player, Gun gun, GunState state, boolean down, boolean control) {
        if (down && !attackWasDown && now - clickAt > 2) {
            clickAt = now;
        }
        attackWasDown = down;
        if (!control || !player.connection.hasChannel(ActionPayload.TYPE)) {
            return;
        }
        boolean clicked = now - clickAt <= CLICK_MEMORY / TICK;
        boolean auto = state.fireMode() == FireMode.AUTO;
        if (!clicked && !(auto && down)) {
            wantedFire = false;
            return;
        }
        if (draw > .12 || !BURST.isEmpty()) {
            return;
        }
        if (!allowed(player)) {
            // Tetik yine gider: sunucu neden ateş edilemediğini yazar.
            if (!wantedFire) {
                wantedFire = true;
                send(player, ActionPayload.FIRE);
            }
            clickAt = -99;
            return;
        }
        if (GunHud.isReloading() && !(gun.shellByShell() && state.loaded() > 0)) {
            return;
        }
        for (int i = 0; i < 2 && clock.ready(now); i++) {
            if (rounds(state) <= 0) {
                // Boş: sunucu tık sesini çalar ve doldurmayı başlatır.
                if (UNCONFIRMED.isEmpty() && !wantedFire) {
                    wantedFire = true;
                    send(player, ActionPayload.FIRE);
                    clock.delay(now, AmmoRules.DRY_FIRE_INTERVAL);
                    clickAt = -99;
                }
                return;
            }
            double rate = gun.ticksPerShot(GunHud.state().rapid());
            boolean burst = state.fireMode() == FireMode.BURST;
            clock.fired(now, burst ? gun.burstTicks(rate) : rate);
            // Mermi son tick'teki değil, şu an bakılan yöne gitsin.
            player.connection.send(new ServerboundMovePlayerPacket.Rot(player.getYRot(), player.getXRot(), player.onGround(), player.horizontalCollision));
            send(player, ActionPayload.FIRE);
            shoot(player, gun, state, rate);
            if (burst) {
                int left = Math.min(gun.burstSize() - 1, rounds(state));
                for (int k = 1; k <= left; k++) {
                    BURST.add(now + rate * k);
                }
            }
            clickAt = -99;
            if (!auto || !down) {
                return;
            }
        }
    }

    private static void burst(LocalPlayer player, Gun gun, GunState state) {
        while (!BURST.isEmpty() && now >= BURST.peekFirst()) {
            BURST.pollFirst();
            shoot(player, gun, state, gun.ticksPerShot(GunHud.state().rapid()));
        }
    }

    /** Atışın oyuncuya görünen ve duyulan yanı, beklemeden. */
    private static void shoot(LocalPlayer player, Gun gun, GunState state, double rate) {
        UNCONFIRMED.addLast(now);
        if (lost >= 3) {
            return;
        }
        shotAt = now;
        shotInterval = rate;
        inspectAt = -999;
        reloadAt = gun.shellByShell() ? -1 : reloadAt;
        flashSpin = player.getRandom().nextFloat();
        boolean auto = state.fireMode() == FireMode.AUTO;
        GunFx.ownShot(player, gun, state, !auto);
        tailDue = auto;

        double eased = ads();
        double steady = 1 - eased * .30;
        double pitch = state.effectiveRecoilPitch(gun) * RecoilPattern.pitch(gun, shotIndex) * steady;
        double yaw = state.effectiveRecoilYaw(gun) * RecoilPattern.yaw(gun, shotIndex) * steady;
        double noise = .92 + player.getRandom().nextDouble() * .16;
        pendingPitch += pitch * noise;
        pendingYaw += yaw * noise;
        shotIndex++;
        bloom = SpreadModel.afterShot(gun, bloom);

        double[] kick = switch (gun) {
            case PISTOL -> new double[] {.020, 3.6, 1.6};
            case DEAGLE -> new double[] {.034, 9.0, 3.2};
            case MP5 -> new double[] {.012, .9, 1.0};
            case VECTOR -> new double[] {.010, .6, .8};
            case RIFLE -> new double[] {.017, 1.2, 1.3};
            case AK47 -> new double[] {.024, 1.9, 2.0};
            case SHOTGUN -> new double[] {.058, 7.0, 2.6};
            case MK14 -> new double[] {.034, 3.2, 2.0};
            case SNIPER -> new double[] {.062, 6.0, 2.8};
            case M249 -> new double[] {.020, 1.3, 1.5};
            case RPG7 -> new double[] {.070, 5.0, 3.0};
        };
        double side = yaw >= 0 ? 1 : -1;
        KICK_BACK.kick(kick[0] * (1 - eased * .35));
        KICK_PITCH.kick(kick[1] * (1 - eased * .62));
        KICK_YAW.kick(-side * kick[1] * .22 * (1 - eased * .6));
        KICK_ROLL.kick(-side * kick[2] * (1 - eased * .45));
        CAMERA_ROLL.kick(side * Math.min(1.1, .10 + kick[0] * 14) * (.7 + player.getRandom().nextDouble() * .5));

        if (gun.isBoltAction() || gun.isPumpAction()) {
            startCycle(rate);
        } else {
            GunFx.ejectOwn(player, gun);
        }
    }

    private static void startCycle(double ticks) {
        cycleAt = now;
        cycleTicks = ticks;
        cycleStage = 0;
    }

    private static float cycleProgress() {
        double t = (now - cycleAt) / cycleTicks;
        return t < 0 || t >= 1 ? -1 : (float) t;
    }

    /** Pompa ve sürgü sesleri ile kovan, elin hareketiyle aynı anda. */
    private static void cycle(LocalPlayer player, Gun gun) {
        float t = cycleProgress();
        if (t < 0) {
            return;
        }
        if (gun.isPumpAction()) {
            if (cycleStage == 0 && t > .20F) {
                cycleStage = 1;
                GunFx.local(player, ModSounds.SHOTGUN_PUMP.get(), .85F, 1F);
            }
            if (cycleStage == 1 && t > .43F) {
                cycleStage = 3;
                GunFx.ejectOwn(player, gun);
            }
        } else {
            if (cycleStage == 0 && t > .20F) {
                cycleStage = 1;
                GunFx.local(player, ModSounds.BOLT_PULL.get(), .85F, 1F);
            }
            if (cycleStage == 1 && t > .46F) {
                cycleStage = 2;
                GunFx.ejectOwn(player, gun);
            }
            if (cycleStage == 2 && t > .54F) {
                cycleStage = 3;
                GunFx.local(player, ModSounds.BOLT_RELEASE.get(), .85F, 1F);
            }
        }
    }

    private static void aim(LocalPlayer player, boolean want, double ticks, double seconds) {
        double step = seconds / TICK / Math.max(1, ticks);
        ads = Math.clamp(ads + (want ? step : -step * 1.25), 0, 1);
        if (want != adsSent && player.connection.hasChannel(ActionPayload.TYPE)) {
            adsSent = want;
            send(player, want ? ActionPayload.ADS_ON : ActionPayload.ADS_OFF);
        }
    }

    // --- Geri tepme

    /** Oyuncu namluyu kendi indiriyorsa, sonradan geri inecek pay o kadar azalır. */
    private static void mouse(LocalPlayer player) {
        double pulled = player.getXRot() - lastPitch;
        if (pulled > 0) {
            owedPitch = Math.max(0, owedPitch - pulled);
        }
    }

    private static void recoil(LocalPlayer player, double seconds) {
        double share = 1 - Math.exp(-seconds / .030);
        double up = pendingPitch * share;
        double side = pendingYaw * share;
        pendingPitch -= up;
        pendingYaw -= side;
        double down = 0;
        double rest = (now - shotAt) * TICK;
        if (rest > Math.max(.10, shotInterval * TICK * 1.15) && owedPitch > .01) {
            down = owedPitch * (1 - Math.exp(-seconds / .13));
            owedPitch -= down;
        }
        owedPitch = Math.min(9, owedPitch + up * .62);
        turn(player, side, down - up);
    }

    private static void turn(LocalPlayer player, double yaw, double pitch) {
        if (Math.abs(yaw) > 1e-5 || Math.abs(pitch) > 1e-5) {
            player.turn(yaw / .15, pitch / .15);
        }
    }

    // --- Görünümün hareketi

    private static void move(LocalPlayer player, double seconds) {
        KICK_BACK.toward(0, seconds);
        KICK_PITCH.toward(0, seconds);
        KICK_YAW.toward(0, seconds);
        KICK_ROLL.toward(0, seconds);
        CAMERA_ROLL.toward(0, seconds);
        LAND.toward(0, seconds);
        double per = seconds < 1e-4 ? 0 : 1 / seconds;
        double turnX = Mth.wrapDegrees(player.getYRot() - lastYaw) * per;
        double turnY = (player.getXRot() - lastPitch) * per;
        SWAY_X.toward(Math.clamp(-turnX * .00011, -.030, .030), seconds);
        SWAY_Y.toward(Math.clamp(turnY * .00010, -.024, .024), seconds);

        double speed = Math.min(1, player.position().subtract(player.xOld, player.yOld, player.zOld).horizontalDistance());
        boolean ground = player.onGround();
        if (ground && !wasOnGround) {
            LAND.kick(Math.min(.045, .012 + fallSpeed * .05));
        } else if (!ground && wasOnGround && player.getDeltaMovement().y > .1) {
            LAND.kick(-.012);
        }
        if (!ground) {
            fallSpeed = Math.max(0, -player.getDeltaMovement().y);
        }
        wasOnGround = ground;
        double target = ground ? Math.min(1, speed / .22) : 0;
        bobAmount += (target - bobAmount) * (1 - Math.exp(-seconds * 9));
        bobPhase += speed / TICK * seconds * 1.55;
        double hold = GunHud.isReloading() && held != null && held.shellByShell() ? 1 : 0;
        shellHold += (hold - shellHold) * (1 - Math.exp(-seconds * 11));
        if (shellHold < .004) {
            shellHold = 0;
        }
    }

    private static void send(LocalPlayer player, int action) {
        if (player.connection.hasChannel(ActionPayload.TYPE)) {
            ClientPacketDistributor.sendToServer(new ActionPayload(action));
        }
    }

    // --- Kamera

    private static double zoom(GunState state) {
        double factor = Math.min(.92, state.optic().fovFactor());
        return 1 + (factor - 1) * ads();
    }

    @SubscribeEvent
    public static void onFov(ViewportEvent.ComputeFov event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || held == null || ads <= 0) {
            return;
        }
        GunState state = GunItem.state(player.getMainHandItem());
        if (state != null) {
            event.setFOV((float) (event.getFOV() * zoom(state)));
        }
    }

    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        if (held != null) {
            event.setRoll(event.getRoll() + CAMERA_ROLL.get());
        }
    }

    /** Yakınlaştıkça fare de o oranda yavaşlar; ekrandaki hız hep aynı kalır. Ayardaki yüzde bunun üstüne çarpılır. */
    @SubscribeEvent
    public static void onMouseSpeed(CalculatePlayerTurnEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || held == null || ads <= 0) {
            return;
        }
        GunState state = GunItem.state(player.getMainHandItem());
        if (state == null) {
            return;
        }
        double fov = Math.toRadians(Minecraft.getInstance().options.fov().get());
        double same = Math.tan(fov * zoom(state) / 2) / Math.tan(fov / 2);
        double wish = 1 + (KuleConfig.AIM_SENSITIVITY.get() / 100.0 - 1) * ads();
        double scale = Math.cbrt(same * wish);
        // Oyunun hız eğrisi (0,6 s + 0,2) küpüdür; çarpan küpün içinden geçirilir.
        event.setMouseSensitivity(((event.getMouseSensitivity() * .6 + .2) * scale - .2) / .6);
    }

    // --- Çizim

    static GunPose.View view(Gun gun, GunState state) {
        GunPose.View v = new GunPose.View();
        v.gun = gun;
        v.state = state;
        v.ads = ads();
        v.sprint = (float) sprint;
        v.draw = (float) draw;
        double looked = (now - inspectAt) / 62;
        v.inspect = looked >= 0 && looked < 1 ? (float) looked : 0;
        v.kickBack = KICK_BACK.get();
        v.kickUp = KICK_BACK.get() * .22F * (1 - v.ads);
        v.kickPitch = KICK_PITCH.get();
        v.kickYaw = KICK_YAW.get();
        v.kickRoll = KICK_ROLL.get();
        v.swayX = SWAY_X.get();
        v.swayY = SWAY_Y.get();
        v.land = LAND.get();
        double t = now * TICK;
        v.breathX = (float) (Math.cos(t * .84) * .0022);
        v.breathY = (float) (Math.sin(t * 1.7) * .0034);
        v.bobX = (float) (Math.cos(bobPhase) * .0090 * bobAmount);
        v.bobY = (float) (-Math.abs(Math.sin(bobPhase)) * .0100 * bobAmount);
        v.bobRoll = (float) (Math.cos(bobPhase) * 1.1 * bobAmount);
        double since = (now - shotAt) * TICK;
        double span = Math.min(.085, shotInterval * TICK * .9);
        v.action = since < 0 || since > span ? 0 : (float) (since < span * .3 ? since / (span * .3) : 1 - (since - span * .3) / (span * .7));
        v.flash = (float) Math.max(0, 1 - since / (gun.isLauncher() ? .10 : .055));
        v.flashSpin = flashSpin;
        v.trigger = attackWasDown ? 1 : 0;
        v.cycle = cycleProgress();
        if (reloadAt >= 0 && !gun.shellByShell()) {
            v.reload = Math.min(.999F, reloadProgress());
            v.reloadSeconds = (float) (reloadTicks * TICK);
        }
        v.tactical = tactical;
        v.shellHold = (float) shellHold;
        double shell = (now - shellAt) / Math.max(1, state.effectiveShellTicks(gun));
        v.shell = (float) (shell - Math.floor(shell));
        v.rounds = rounds(state);
        v.empty = v.rounds <= 0;
        v.leftHanded = Minecraft.getInstance().options.mainHand().get() == HumanoidArm.LEFT;
        return v;
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || GunItem.of(player.getMainHandItem()) == null) {
            return;
        }
        // Silah iki elle tutulur; öteki elin eşyası da çizilmez.
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            event.setCanceled(true);
            return;
        }
        ItemStack stack = event.getItemStack();
        Gun gun = GunItem.of(stack);
        GunState state = gun == null ? null : GunItem.state(stack);
        if (state == null) {
            return;
        }
        event.setCanceled(true);
        if (gun != held || state.optic().scopeOverlay() && ads() > .85F) {
            return;
        }
        PlayerSkin skin = player.getSkin();
        GunViewmodelRenderer.Skin arms = player.isInvisible() ? null : new GunViewmodelRenderer.Skin(
                skin.body().texturePath(), skin.model() == PlayerModelType.SLIM,
                player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE), player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE));
        GunViewmodelRenderer.render(view(gun, state), event.getPoseStack(), event.getSubmitNodeCollector(), event.getPackedLight(), arms);
    }
}
