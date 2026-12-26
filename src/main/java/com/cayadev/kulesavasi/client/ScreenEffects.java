package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.net.ScreenPayload;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

/** Tuzakların ekrandaki etkileri: beyaz ekran, sarsıntı, ters yön, sağırlık. */
public final class ScreenEffects {
    private static final Map<ScreenPayload.Kind, Integer> LEFT = new EnumMap<>(ScreenPayload.Kind.class);
    private static int time;

    private ScreenEffects() {
    }

    static void start(ScreenPayload payload) {
        LEFT.merge(payload.kind(), payload.ticks(), Math::max);
    }

    static void clear() {
        LEFT.clear();
    }

    private static int left(ScreenPayload.Kind kind) {
        return LEFT.getOrDefault(kind, 0);
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        time++;
        LEFT.replaceAll((kind, ticks) -> ticks - 1);
        LEFT.values().removeIf(ticks -> ticks <= 0);
    }

    static void render(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        int left = left(ScreenPayload.Kind.FLASH);
        if (left > 0) {
            int alpha = Math.min(255, 40 + left * 12);
            graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), alpha << 24 | 0xFFFFFF);
        }
    }

    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        int left = left(ScreenPayload.Kind.SHAKE);
        if (left > 0) {
            float strength = Math.min(1, left / 20F);
            float now = time + (float) event.getPartialTick();
            event.setRoll(event.getRoll() + Mth.sin(now * 1.9F) * 4 * strength);
            event.setPitch(event.getPitch() + Mth.sin(now * 2.7F) * 2 * strength);
            event.setYaw(event.getYaw() + Mth.cos(now * 2.3F) * 2 * strength);
        }
    }

    @SubscribeEvent
    public static void onMove(MovementInputUpdateEvent event) {
        if (left(ScreenPayload.Kind.REVERSE) > 0) {
            Vec2 move = event.getInput().getMoveVector();
            event.getInput().moveVector = new Vec2(-move.x, -move.y);
        }
    }

    @SubscribeEvent
    public static void onSound(PlaySoundEvent event) {
        if (left(ScreenPayload.Kind.DEAFEN) > 0) {
            event.setSound(null);
        }
    }
}
