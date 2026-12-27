package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.core.SabotageLogic;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.net.SabotagePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import com.mojang.blaze3d.platform.InputConstants;

/** 3 aşamalı Jeneratör Sabotajı zamanlama (devre kesme) mini oyunu ekranı. */
public final class GeneratorSabotageScreen extends Screen {
    private final BlockPos pos;
    private final TeamColor owner;
    private int stage = 0;
    private double phase = 0.0;
    private long lastNanos = System.nanoTime();
    private long missFlashUntil = 0L;
    private long hitFlashUntil = 0L;
    private float startHealth = -1F;

    public GeneratorSabotageScreen(SabotagePayload.Open open) {
        super(Component.translatable("kulesavasi.sabotage.title"));
        this.pos = open.pos();
        this.owner = open.owner();
    }

    @Override
    protected void init() {
        int cx = width / 2;
        int cy = height / 2;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && startHealth < 0F) {
            startHealth = player.getHealth();
        }
        addRenderableWidget(Button.builder(Component.translatable("kulesavasi.sabotage.cut"), b -> attemptCut())
                .bounds(cx - 75, cy + 28, 150, 22).build());
    }

    @Override
    public void tick() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !player.isAlive() || player.isSpectator()) {
            onClose();
            return;
        }
        // Hasar alma veya menzilden uzaklaşma durumunda sabotaj güvenli şekilde iptal edilir.
        if (startHealth > 0F && player.getHealth() < startHealth - 0.1F) {
            onClose();
            return;
        }
        startHealth = Math.min(startHealth, player.getHealth());
        double distSq = player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        if (distSq > 26.0) {
            onClose();
        }
    }

    private void attemptCut() {
        double needle = SabotageLogic.needleAt(phase);
        if (SabotageLogic.isHit(needle, stage)) {
            stage++;
            hitFlashUntil = System.currentTimeMillis() + 220L;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.35F + stage * 0.15F));
            if (stage >= SabotageLogic.STAGES) {
                ClientPacketDistributor.sendToServer(new SabotagePayload.Result(pos, true));
                onClose();
            }
        } else {
            missFlashUntil = System.currentTimeMillis() + 340L;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS, 0.55F));
            ClientPacketDistributor.sendToServer(new SabotagePayload.Result(pos, false));
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_SPACE) {
            attemptCut();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        long now = System.nanoTime();
        double dt = Math.min(0.08, (now - lastNanos) / 1_000_000_000.0);
        lastNanos = now;
        phase += dt * SabotageLogic.speed(stage);

        int cx = width / 2;
        int cy = height / 2;
        int pw = 240;
        int ph = 116;
        int px = cx - pw / 2;
        int py = cy - ph / 2;

        long ms = System.currentTimeMillis();
        boolean missFlash = ms < missFlashUntil;
        boolean hitFlash = ms < hitFlashUntil;
        int accent = missFlash ? 0xFFFF3838 : hitFlash ? 0xFF3EE88A : (0xFF000000 | owner.rgb());

        // Koyu taktik panel gövdesi ve çerçevesi.
        graphics.fill(px, py, px + pw, py + ph, 0xDC0E141C);
        graphics.fill(px, py, px + pw, py + 2, accent);
        graphics.fill(px, py + ph - 1, px + pw, py + ph, 0x90283444);
        graphics.fill(px, py, px + 1, py + ph, 0x90283444);
        graphics.fill(px + pw - 1, py, px + pw, py + ph, 0x90283444);

        graphics.centeredText(font, title, cx, py + 10, 0xFFFFFFFF);
        graphics.centeredText(font, Component.translatable("kulesavasi.sabotage.stage", Math.min(stage + 1, SabotageLogic.STAGES), SabotageLogic.STAGES), cx, py + 24, 0xFFAEC4D8);

        // 3 aşama rozeti.
        for (int i = 0; i < SabotageLogic.STAGES; i++) {
            int bx = cx - 42 + i * 32;
            int by = py + 38;
            int col = i < stage ? 0xFF3EE88A : i == stage ? 0xFF38C8FF : 0xFF2B3645;
            graphics.fill(bx, by, bx + 20, by + 5, col);
        }

        // Devre zamanlama çubuğu + yeşil hedef bölge + salınan ibre.
        int barW = 200;
        int barH = 14;
        int bx = cx - barW / 2;
        int by = py + 52;
        graphics.fill(bx - 1, by - 1, bx + barW + 1, by + barH + 1, 0xFF2C3A4A);
        graphics.fill(bx, by, bx + barW, by + barH, 0xFF121A24);

        int t0 = bx + (int) Math.round(SabotageLogic.targetMin(stage) * barW);
        int t1 = bx + (int) Math.round(SabotageLogic.targetMax(stage) * barW);
        graphics.fill(t0, by + 1, t1, by + barH - 1, 0xCC24D678);
        graphics.fill(t0, by + 1, t1, by + 2, 0xFF8CFFBE);

        double needle = SabotageLogic.needleAt(phase);
        int nx = bx + (int) Math.round(needle * (barW - 4));
        graphics.fill(nx, by - 2, nx + 4, by + barH + 2, 0xFFFFFFFF);
        graphics.fill(nx + 1, by - 1, nx + 3, by + barH + 1, missFlash ? 0xFFFF3838 : 0xFF38E0FF);

        graphics.centeredText(font, Component.translatable("kulesavasi.sabotage.hint"), cx, py + 72, 0xFF8FA4B8);

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
