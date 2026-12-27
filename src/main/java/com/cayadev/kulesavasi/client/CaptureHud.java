package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.net.CapturePayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * Hedef Karakolu, Gözetleme Kulesi ve İkmal Sandığı için kalkan çubuğuyla aynı şık çerçeveli
 * grafiksel ele geçirme çubuğu.
 */
public final class CaptureHud {
    private static CapturePayload state = CapturePayload.OFF;
    private static float smoothPct = 0F;

    private CaptureHud() {
    }

    static void update(CapturePayload next) {
        if (!state.active() || state.kind() != next.kind()) {
            smoothPct = next.percent();
        }
        state = next;
    }

    static void clear() {
        state = CapturePayload.OFF;
        smoothPct = 0F;
    }

    static void render(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        if (!state.active()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.isSpectator()) {
            return;
        }
        smoothPct += (state.percent() - smoothPct) * 0.25F;
        int w = graphics.guiWidth();
        int bw = 188;
        int bh = 26;
        int bx = (w - bw) / 2;
        int by = 12;

        boolean pulse = state.contested() && ((System.currentTimeMillis() / 220L) % 2 == 0);
        int teamRgb = state.team() != null ? (0xFF000000 | state.team().rgb()) : 0xFF38C8F4;
        int borderCol = state.contested()
                ? (pulse ? 0xFFFF3838 : 0xFFFFA030)
                : state.locked() ? 0xFF64748B : teamRgb;

        // Kalkan çubuğuyla aynı koyu yarı saydam çerçeveli tasarım.
        graphics.fill(bx, by, bx + bw, by + bh, 0xC410161E);
        graphics.fill(bx, by, bx + bw, by + 2, borderCol);
        graphics.fill(bx, by + bh - 1, bx + bw, by + bh, 0x8010161E);
        graphics.fill(bx, by, bx + 1, by + bh, 0x70243242);
        graphics.fill(bx + bw - 1, by, bx + bw, by + bh, 0x70243242);

        String titleKey = switch (state.kind()) {
            case CapturePayload.WATCHTOWER -> "kulesavasi.capture.title.watchtower";
            case CapturePayload.CRATE -> "kulesavasi.capture.title.crate";
            default -> "kulesavasi.capture.title.objective";
        };
        Component title = Component.translatable(titleKey);
        Component detail;
        int detailCol;
        if (state.contested()) {
            detail = Component.translatable("kulesavasi.capture.badge.contested");
            detailCol = pulse ? 0xFFFF5252 : 0xFFFFC048;
        } else if (state.locked()) {
            detail = Component.translatable("kulesavasi.capture.badge.locked");
            detailCol = 0xFF94A3B8;
        } else if (state.owned() && !state.teamName().isEmpty()) {
            detail = Component.translatable("kulesavasi.capture.badge.owned", state.teamName());
            detailCol = teamRgb;
        } else if (!state.teamName().isEmpty()) {
            detail = Component.literal(state.teamName() + " %" + state.percent());
            detailCol = teamRgb;
        } else {
            detail = Component.literal("%" + state.percent());
            detailCol = 0xFFE2E8F0;
        }

        graphics.text(mc.font, title, bx + 6, by + 4, 0xFFF1F5F9, true);
        int dw = mc.font.width(detail);
        graphics.text(mc.font, detail, bx + bw - 6 - dw, by + 4, detailCol, true);

        // Alt dolum çubuğu.
        int barX = bx + 6;
        int barY = by + 16;
        int barW = bw - 12;
        int barH = 6;
        graphics.fill(barX, barY, barX + barW, barY + barH, 0xFF1A2330);
        if (!state.locked()) {
            int fillW = Math.clamp(Math.round(smoothPct * barW / 100F), 0, barW);
            int fillCol = state.contested() ? (pulse ? 0xFFFF4242 : 0xFFFF9828) : teamRgb;
            if (fillW > 0) {
                graphics.fill(barX, barY, barX + fillW, barY + barH, fillCol);
                graphics.fill(barX, barY, barX + fillW, barY + 1, 0x60FFFFFF);
            }
        }
    }
}
