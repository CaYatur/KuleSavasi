package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.core.trap.TrapStatus;
import com.cayadev.kulesavasi.net.TrapStatusPayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Kendi takımının tuzak çekirdeğine bakınca nişangâhın altında küçük bir durum kartı gösterir. */
public final class TrapStatusHud {
    private static TrapStatusPayload state = TrapStatusPayload.OFF;

    private TrapStatusHud() {
    }

    static void update(TrapStatusPayload next) {
        state = next;
    }

    static void clear() {
        state = TrapStatusPayload.OFF;
    }

    private static MutableComponent summary(String keys) {
        MutableComponent out = Component.empty();
        if (keys.isEmpty()) {
            return Component.translatable("block.kulesavasi.trap_core");
        }
        boolean first = true;
        for (String key : keys.split("\\|")) {
            out.append(first ? "" : " + ").append(Component.translatable("kulesavasi.part." + key));
            first = false;
        }
        return out;
    }

    static void render(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (!state.active() || mc.player == null || mc.gui.screen() != null) {
            return;
        }
        Font font = mc.font;
        TrapStatus.State[] states = TrapStatus.State.values();
        TrapStatus.State kind = states[Math.clamp(state.state(), 0, states.length - 1)];
        MutableComponent badge = kind == TrapStatus.State.COOLDOWN
                ? Component.translatable("kulesavasi.trap.status.cooldown_long", state.seconds())
                : Component.translatable("kulesavasi.trap.status." + kind.key());
        int color = switch (kind) {
            case READY -> 0xFF4CE08A;
            case COOLDOWN -> 0xFFF2C94C;
            case EMPTY, NO_EXPLOSIVE, GENERATOR_OFF -> 0xFFFF6B6B;
        };
        Component title = state.name().isEmpty() ? summary(state.summary())
                : Component.literal(state.name()).append(Component.literal(" · ").withStyle(net.minecraft.ChatFormatting.DARK_GRAY))
                        .append(summary(state.summary()).withStyle(net.minecraft.ChatFormatting.GRAY));
        Component charges = state.charges() < 0 ? Component.translatable("kulesavasi.trap.status.unlimited")
                : Component.literal(state.charges() + " / " + state.maxCharges());
        MutableComponent detail = Component.translatable("kulesavasi.trap.status.charges", charges);
        if (state.explosive()) {
            detail.append(" · ").append(Component.translatable("kulesavasi.trap.status.explosive", state.explosives()));
        }

        int w = Math.max(font.width(title), Math.max(font.width(badge), font.width(detail))) + 16;
        w = Math.min(w, graphics.guiWidth() - 8);
        int h = 36;
        int x = (graphics.guiWidth() - w) / 2;
        int y = graphics.guiHeight() / 2 + 18;
        graphics.fill(x, y, x + w, y + h, 0xB0101820);
        graphics.fill(x, y, x + 2, y + h, color);
        graphics.fill(x, y, x + w, y + 1, 0x40FFFFFF);
        int cx = x + w / 2 + 1;
        graphics.centeredText(font, title, cx, y + 4, 0xFFFFFFFF);
        graphics.centeredText(font, badge, cx, y + 15, color);
        graphics.centeredText(font, detail, cx, y + 26, 0xFFD8DEE6);
    }
}
