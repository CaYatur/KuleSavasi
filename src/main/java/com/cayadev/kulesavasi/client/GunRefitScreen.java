package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.core.gun.Attachment.Mag;
import com.cayadev.kulesavasi.core.gun.Attachment.Muzzle;
import com.cayadev.kulesavasi.core.gun.Attachment.Optic;
import com.cayadev.kulesavasi.core.gun.Attachment.Underbarrel;
import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.core.gun.GunState;
import com.cayadev.kulesavasi.gun.GunItem;
import com.cayadev.kulesavasi.net.RefitPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** [Z] Hızlı Eklenti Ekranı (TaCZ tarzı): Eldeki silahın 4 yuvasını anında değiştir + canlı istatistik çubukları. */
public final class GunRefitScreen extends Screen {
    private GunState lastSyncedState;
    public GunRefitScreen() {
        super(Component.translatable("kulesavasi.refit.title"));
    }

    private ItemStack heldStack() {
        return minecraft != null && minecraft.player != null ? minecraft.player.getMainHandItem() : ItemStack.EMPTY;
    }

    @Override
    protected void init() {
        ItemStack stack = heldStack();
        Gun gun = GunItem.of(stack);
        if (gun == null) {
            onClose();
            return;
        }
        GunState st = GunItem.state(stack);
        this.lastSyncedState = st;
        int panelW = Math.min(440, width - 20);
        int left = (width - panelW) / 2;
        int colW = (panelW - 18) / 4;
        int topY = 92;

        // Sütun 0: Optik
        int y = topY;
        for (Optic opt : Optic.values()) {
            boolean supported = gun.supportsOptic(opt);
            boolean active = st.optic() == opt;
            Component label = Component.translatable("kulesavasi.attach.optic." + opt.key())
                    .withStyle(active ? ChatFormatting.GREEN : supported ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY);
            Button btn = Button.builder(label, b -> sendRefit(0, opt.ordinal()))
                    .bounds(left, y, colW, 18).build();
            btn.active = supported && !active;
            addRenderableWidget(btn);
            y += 21;
        }

        // Sütun 1: Namlu
        y = topY;
        for (Muzzle mz : Muzzle.values()) {
            boolean supported = !gun.isLauncher() && (mz != Muzzle.SUPPRESSOR || gun.supportsSuppressor());
            boolean active = st.muzzle() == mz;
            Component label = Component.translatable("kulesavasi.attach.muzzle." + mz.key())
                    .withStyle(active ? ChatFormatting.GREEN : supported ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY);
            Button btn = Button.builder(label, b -> sendRefit(1, mz.ordinal()))
                    .bounds(left + (colW + 6), y, colW, 18).build();
            btn.active = supported && !active;
            addRenderableWidget(btn);
            y += 21;
        }

        // Sütun 2: Şarjör
        y = topY;
        for (Mag mg : Mag.values()) {
            boolean supported = !gun.isLauncher();
            boolean active = st.mag() == mg;
            Component label = Component.translatable("kulesavasi.attach.mag." + mg.key())
                    .withStyle(active ? ChatFormatting.GREEN : supported ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY);
            Button btn = Button.builder(label, b -> sendRefit(2, mg.ordinal()))
                    .bounds(left + (colW + 6) * 2, y, colW, 18).build();
            btn.active = supported && !active;
            addRenderableWidget(btn);
            y += 21;
        }

        // Sütun 3: Namlu Altı
        y = topY;
        for (Underbarrel ub : Underbarrel.values()) {
            boolean supported = ub == Underbarrel.NONE || gun.supportsUnderbarrel();
            boolean active = st.underbarrel() == ub;
            Component label = Component.translatable("kulesavasi.attach.under." + ub.key())
                    .withStyle(active ? ChatFormatting.GREEN : supported ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY);
            Button btn = Button.builder(label, b -> sendRefit(3, ub.ordinal()))
                    .bounds(left + (colW + 6) * 3, y, colW, 18).build();
            btn.active = supported && !active;
            addRenderableWidget(btn);
            y += 21;
        }

        addRenderableWidget(Button.builder(Component.translatable("kulesavasi.menu.close"), b -> onClose())
                .bounds(width / 2 - 55, height - 32, 110, 20).build());
    }

    private void sendRefit(int slot, int val) {
        if (minecraft != null && minecraft.player != null && minecraft.player.connection.hasChannel(RefitPayload.TYPE)) {
            ClientPacketDistributor.sendToServer(new RefitPayload(slot, val));
        }
        // Bir sonraki tick'te bileşen güncellenince butonları yenile
        if (minecraft != null) {
            minecraft.execute(this::rebuildWidgets);
        }
    }

    @Override
    public void tick() {
        ItemStack stack = heldStack();
        if (GunItem.of(stack) == null) {
            onClose();
            return;
        }
        GunState cur = GunItem.state(stack);
        if (cur != null && !cur.equals(lastSyncedState)) {
            rebuildWidgets();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        ItemStack stack = heldStack();
        Gun gun = GunItem.of(stack);
        if (gun == null) {
            onClose();
            return;
        }
        GunState st = GunItem.state(stack);
        int panelW = Math.min(440, width - 20);
        int left = (width - panelW) / 2;
        int colW = (panelW - 18) / 4;

        // Taktik koyu arka plan
        g.fill(left - 10, 14, left + panelW + 10, height - 10, 0xCC0D1118);
        g.fill(left - 10, 14, left + panelW + 10, 16, 0xFF38C4FF);

        super.extractRenderState(g, mouseX, mouseY, partialTick);

        // Başlık + silah bilgisi
        g.centeredText(font, stack.getHoverName().copy().append("  [" + gun.caliber() + "]"), width / 2, 22, 0xFFFFFFFF);

        // Canlı istatistik çubukları
        int barW = (panelW - 24) / 3;
        drawStatBar(g, left, 38, barW, Component.translatable("kulesavasi.refit.stat.damage"), (float) Math.min(1.0, gun.damage(10) / 85.0), 0xFFFF6A42);
        drawStatBar(g, left + barW + 12, 38, barW, Component.translatable("kulesavasi.refit.stat.control"), (float) Math.clamp(1.0 - st.effectiveRecoilPitch(gun) / 5.5, 0.1, 1.0), 0xFF38D4FF);
        drawStatBar(g, left + (barW + 12) * 2, 38, barW, Component.translatable("kulesavasi.refit.stat.hip"), (float) Math.clamp(1.0 - st.effectiveHipSpread(gun) / 6.0, 0.1, 1.0), 0xFF5CE072);

        drawStatBar(g, left, 56, barW, Component.translatable("kulesavasi.refit.stat.rpm"), Math.min(1.0F, gun.rpm() / 1100.0F), 0xFFFFC845);
        drawStatBar(g, left + barW + 12, 56, barW, Component.translatable("kulesavasi.refit.stat.mag"), Math.min(1.0F, st.effectiveClip(gun) / 75.0F), 0xFFA28BFF);
        drawStatBar(g, left + (barW + 12) * 2, 56, barW, Component.translatable("kulesavasi.refit.stat.reload"), Math.clamp(1.0F - st.effectiveReloadTicks(gun, true) / 95.0F, 0.1F, 1.0F), 0xFF4BE0C6);

        // 4 Sütun başlığı
        g.centeredText(font, Component.translatable("kulesavasi.attach.slot.optic"), left + colW / 2, 78, 0xFFFFD86B);
        g.centeredText(font, Component.translatable("kulesavasi.attach.slot.muzzle"), left + (colW + 6) + colW / 2, 78, 0xFFFFD86B);
        g.centeredText(font, Component.translatable("kulesavasi.attach.slot.mag"), left + (colW + 6) * 2 + colW / 2, 78, 0xFFFFD86B);
        g.centeredText(font, Component.translatable("kulesavasi.attach.slot.under"), left + (colW + 6) * 3 + colW / 2, 78, 0xFFFFD86B);
    }

    private void drawStatBar(GuiGraphicsExtractor g, int x, int y, int w, Component label, float ratio, int color) {
        g.text(font, label, x, y, 0xFFBAC4D0, false);
        int barY = y + 10;
        g.fill(x, barY, x + w, barY + 4, 0xFF222A36);
        g.fill(x, barY, x + Math.max(2, (int) (w * Math.clamp(ratio, 0F, 1F))), barY + 4, color);
    }
}
