package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.core.Box;
import com.cayadev.kulesavasi.core.RepairArea;
import com.cayadev.kulesavasi.item.ModItems;
import com.cayadev.kulesavasi.net.RepairPayload;
import com.cayadev.kulesavasi.war.RepairKitItem;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Onarım kiti eldeyken 10x10x10 hedef alan önizleme çerçevesi + onarım sürerken animasyonlu HUD ilerleme çubuğu.
 */
public final class RepairHud {
    private static final DustParticleOptions PREVIEW_EDGE = new DustParticleOptions(0x40E8FF, 0.9F);
    private static RepairPayload state = RepairPayload.OFF;
    private static float smoothPct = 0F;

    private RepairHud() {
    }

    static void update(RepairPayload next) {
        if (!next.active()) {
            smoothPct = 0F;
        }
        state = next;
    }

    static void clear() {
        state = RepairPayload.OFF;
        smoothPct = 0F;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || player.tickCount % 4 != 0) {
            return;
        }
        boolean holding = player.getMainHandItem().is(ModItems.REPAIR_KIT.get()) || player.getOffhandItem().is(ModItems.REPAIR_KIT.get());
        if (!holding) {
            return;
        }
        BlockPos center = RepairKitItem.aimTarget(player);
        Box cube = RepairArea.cube(center.getX(), center.getY(), center.getZ());
        double x0 = cube.minX();
        double y0 = cube.minY();
        double z0 = cube.minZ();
        double x1 = cube.maxX() + 1.0;
        double y1 = cube.maxY() + 1.0;
        double z1 = cube.maxZ() + 1.0;
        // 10x10x10 kutunun 12 kenarını ince ışıklı çerçeveyle göster (Iris uyumlu).
        for (int i = 0; i <= 10; i += 2) {
            double t = i;
            mc.level.addParticle(PREVIEW_EDGE, x0 + t, y0, z0, 0, 0, 0);
            mc.level.addParticle(PREVIEW_EDGE, x0 + t, y1, z0, 0, 0, 0);
            mc.level.addParticle(PREVIEW_EDGE, x0 + t, y0, z1, 0, 0, 0);
            mc.level.addParticle(PREVIEW_EDGE, x0 + t, y1, z1, 0, 0, 0);
            mc.level.addParticle(PREVIEW_EDGE, x0, y0, z0 + t, 0, 0, 0);
            mc.level.addParticle(PREVIEW_EDGE, x1, y0, z0 + t, 0, 0, 0);
            mc.level.addParticle(PREVIEW_EDGE, x0, y1, z0 + t, 0, 0, 0);
            mc.level.addParticle(PREVIEW_EDGE, x1, y1, z0 + t, 0, 0, 0);
            mc.level.addParticle(PREVIEW_EDGE, x0, y0 + t, z0, 0, 0, 0);
            mc.level.addParticle(PREVIEW_EDGE, x1, y0 + t, z0, 0, 0, 0);
            mc.level.addParticle(PREVIEW_EDGE, x0, y0 + t, z1, 0, 0, 0);
            mc.level.addParticle(PREVIEW_EDGE, x1, y0 + t, z1, 0, 0, 0);
        }
    }

    static void render(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (!state.active() || mc.player == null) {
            return;
        }
        int pct = RepairArea.percent(state.done(), state.total());
        smoothPct += (pct - smoothPct) * 0.28F;
        int w = graphics.guiWidth();
        int h = graphics.guiHeight();
        int bw = 160;
        int bh = 24;
        int bx = (w - bw) / 2;
        int by = h - 78;

        graphics.fill(bx, by, bx + bw, by + bh, 0xC8101820);
        graphics.fill(bx, by, bx + bw, by + 1, 0xB040E8FF);
        graphics.fill(bx, by + bh - 1, bx + bw, by + bh, 0x80101820);
        int fillW = Math.clamp(Math.round((bw - 8) * smoothPct / 100F), 0, bw - 8);
        graphics.fill(bx + 4, by + 14, bx + bw - 4, by + 20, 0xFF1E2A36);
        graphics.fill(bx + 4, by + 14, bx + 4 + fillW, by + 20, 0xFF34E2A8);
        Component label = Component.translatable("kulesavasi.repair.hud", Math.round(smoothPct), state.done(), state.total());
        graphics.centeredText(mc.font, label, bx + bw / 2, by + 3, 0xFFFFFFFF);
    }
}
