package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.net.ControlPayload;
import com.cayadev.kulesavasi.net.SteerPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Klonu gözünden yönetme: tuşlar klona gider, beden olduğu yerde kalır. Eğilme tuşu çıkarır. */
public final class CloneControl {
    private static int entity = -1;
    private static float yaw;
    private static float pitch;
    private static Input keys = Input.EMPTY;
    private static Vec2 move = Vec2.ZERO;
    private static boolean swing;
    private static boolean use;
    private static int held;

    private CloneControl() {
    }

    public static boolean active() {
        return entity >= 0;
    }

    static void update(ControlPayload payload) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (payload.entity() < 0 && active() && player != null) {
            player.setYRot(payload.yaw());
            player.setXRot(payload.pitch());
        }
        entity = payload.entity();
        yaw = payload.yaw();
        pitch = payload.pitch();
        held = 0;
    }

    static void clear() {
        entity = -1;
    }

    @SubscribeEvent
    public static void onMove(MovementInputUpdateEvent event) {
        if (active()) {
            keys = event.getInput().keyPresses;
            move = event.getInput().getMoveVector();
            event.getInput().keyPresses = Input.EMPTY;
            event.getInput().moveVector = Vec2.ZERO;
        }
    }

    @SubscribeEvent
    public static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        if (active()) {
            swing |= event.isAttack();
            use |= event.isUseItem();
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
        if (clone != null && game.getCameraEntity() != clone) {
            game.setCameraEntity(clone);
        }
        held++;
        // Menüden çıkarken basılı kalan tuş kontrolü hemen bitirmesin.
        boolean leave = keys.shift() && held > 10;
        ClientPacketDistributor.sendToServer(new SteerPayload(move.y, move.x, game.player.getYRot(), game.player.getXRot(), keys.jump(), keys.sprint(), swing, use, leave));
        swing = false;
        use = false;
        if (held % 40 == 1) {
            game.player.sendOverlayMessage(Component.translatable("kulesavasi.clone.leave_hint"));
        }
    }

    /** Bakış, sunucudan dönmeyi beklemeden fareyi izler. */
    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (active() && player != null) {
            event.setYaw(player.getYRot());
            event.setPitch(player.getXRot());
        }
    }
}
