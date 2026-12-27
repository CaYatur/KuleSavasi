package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.net.ControlPayload;
import com.cayadev.kulesavasi.net.SteerPayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * Klonu gözünden (POV) akıcı yönetme (#32, #34, #35):
 * - 1. şahısta klonun kendi kafasını/zırhını gizler (kamera kırpılması yok).
 * - Gerçek bedeni kilitler; WASD, zıplama, koşma, eğilme ve sol tık saldırıyı doğrudan klona aktarır.
 * - Shift + Sağ Tık ile bedene geri döner (klonu silmeden!).
 * - Üstte şık KLON KONTROLÜ HUD çubuğu gösterir.
 */
public final class CloneControl {
    private static int entity = -1;
    private static int leftTicks;
    private static int maxTicks = 600;
    private static float health = 20F;
    private static float maxHealth = 20F;
    private static Input keys = Input.EMPTY;
    private static Vec2 move = Vec2.ZERO;
    private static boolean swing;
    private static boolean use;
    private static boolean leaveRequested;
    private static int held;

    private CloneControl() {
    }

    public static boolean active() {
        return entity >= 0;
    }

    static void update(ControlPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (payload.entity() < 0) {
            if (player != null) {
                if (active()) {
                    player.setYRot(payload.yaw());
                    player.setXRot(payload.pitch());
                }
                mc.setCameraEntity(player);
            }
            entity = -1;
            leaveRequested = false;
            return;
        }
        boolean newlyEntered = entity != payload.entity();
        entity = payload.entity();
        leftTicks = payload.leftTicks();
        maxTicks = Math.max(1, payload.maxTicks());
        health = payload.health();
        maxHealth = Math.max(1F, payload.maxHealth());
        if (newlyEntered) {
            held = 0;
            leaveRequested = false;
        }
    }

    static void clear() {
        entity = -1;
        leaveRequested = false;
    }

    /** 1. şahıs klon gözündeyken klonun kendi gövde/kafa modelini kameraya çizme (#35.1). */
    @SubscribeEvent
    public static void onRenderLiving(RenderLivingEvent.Pre<?, ?, ?> event) {
        if (!active()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Entity cam = mc.getCameraEntity();
        if (mc.options.getCameraType().isFirstPerson() && cam != null && cam.getId() == entity) {
            var rs = event.getRenderState();
            double dx = rs.x - cam.getX();
            double dy = rs.y - cam.getY();
            double dz = rs.z - cam.getZ();
            if (dx * dx + dy * dy + dz * dz < 0.25) {
                event.setCanceled(true);
            }
        }
    }

    /** Gerçek bedeni kilitle; tüm hareket tuşlarını klona yönlendir (#34.2). */
    @SubscribeEvent
    public static void onMove(MovementInputUpdateEvent event) {
        if (active()) {
            keys = event.getInput().keyPresses;
            move = event.getInput().getMoveVector();
            event.getInput().keyPresses = Input.EMPTY;
            event.getInput().moveVector = Vec2.ZERO;
        }
    }

    /** Sol tık klondan saldırır; Shift+Sağ tık klon POV'dan çıkarır (#32, #35.3). */
    @SubscribeEvent
    public static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        if (active()) {
            if (event.isUseItem() && keys.shift() && held > 6) {
                leaveRequested = true;
            } else {
                swing |= event.isAttack();
                use |= event.isUseItem();
            }
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft game = Minecraft.getInstance();
        if (!active() || game.player == null || game.level == null) {
            return;
        }
        Entity clone = game.level.getEntity(entity);
        if (clone == null || clone.isRemoved()) {
            if (held > 20) {
                entity = -1;
                game.setCameraEntity(game.player);
            }
            return;
        }
        if (game.getCameraEntity() != clone) {
            game.setCameraEntity(clone);
        }
        held++;
        if (leftTicks > 0) {
            leftTicks--;
        }
        // İstemci tarafında klon rotasyonunu fareye kilitleyerek titremeyi önle (#35.2).
        float yaw = game.player.getYRot();
        float pitch = game.player.getXRot();
        clone.setYRot(yaw);
        clone.yRotO = yaw;
        clone.setXRot(pitch);
        clone.xRotO = pitch;
        if (clone instanceof LivingEntity living) {
            living.setYHeadRot(yaw);
            living.yHeadRotO = yaw;
            living.setYBodyRot(yaw);
            living.yBodyRotO = yaw;
        }
        ClientPacketDistributor.sendToServer(new SteerPayload(
                move.y, move.x, yaw, pitch,
                keys.jump(), keys.sprint(), keys.shift(),
                swing, use, leaveRequested));
        swing = false;
        use = false;
        leaveRequested = false;
    }

    /** Bakış, sunucudan dönmeyi beklemeden fareyi pürüzsüz izler. */
    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (active() && player != null) {
            event.setYaw(player.getYRot());
            event.setPitch(player.getXRot());
        }
    }

    /** Klon POV üst HUD çubuğu: başlık, canlı can, kalan süre ve çıkış tuşu (#34.3). */
    static void render(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        if (!active()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        int w = graphics.guiWidth();
        int bw = 196;
        int bh = 34;
        int bx = (w - bw) / 2;
        int by = 10;

        graphics.fill(bx, by, bx + bw, by + bh, 0xCC0D1620);
        graphics.fill(bx, by, bx + bw, by + 2, 0xFF38D8FF);
        int secs = (leftTicks + 19) / 20;
        String timer = (secs / 60) + ":" + String.format(java.util.Locale.ROOT, "%02d", secs % 60);
        Component title = Component.translatable("kulesavasi.clone.hud.title", timer);
        graphics.centeredText(mc.font, title, bx + bw / 2, by + 5, 0xFF7CEEFF);

        // Sol: Can çubuğu, Sağ: Kalan süre çubuğu
        int half = (bw - 14) / 2;
        int hpFill = Math.clamp(Math.round(half * (health / maxHealth)), 0, half);
        int timeFill = Math.clamp(Math.round(half * ((float) leftTicks / maxTicks)), 0, half);
        graphics.fill(bx + 5, by + 16, bx + 5 + half, by + 21, 0xFF28181C);
        graphics.fill(bx + 5, by + 16, bx + 5 + hpFill, by + 21, 0xFF3EE07A);
        graphics.fill(bx + 9 + half, by + 16, bx + 9 + half * 2, by + 21, 0xFF182430);
        graphics.fill(bx + 9 + half, by + 16, bx + 9 + half + timeFill, by + 21, 0xFF38D8FF);

        Component hint = Component.translatable("kulesavasi.clone.hud.exit");
        graphics.centeredText(mc.font, hint, bx + bw / 2, by + 24, 0xFFD0DCE6);
    }
}
