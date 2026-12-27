package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.gun.GunItem;
import com.cayadev.kulesavasi.net.GunPayload;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;

/**
 * Yenilenmiş kalkan çubuğu ve silah HUD'u.
 *
 * <p>0.8.0: Silah/mermi/doldurma göstergeleri YALNIZ elde silah varken görünür (#18).
 * Kalkan çubuğu ekran ortasını kapatmadan sol alt köşede sade ve modern bir şerit olarak durur (#9).
 */
public final class GunHud {
    private static GunPayload state = GunPayload.OFF;
    private static List<Integer> glowing = List.of();
    private static long hitAt;
    private static Gun held;
    private static float smoothShield = 100F;

    private GunHud() {
    }

    static boolean isReloading() {
        return state.on() && state.reload() >= 0;
    }

    static int reloadPercent() {
        return state.on() ? state.reload() : -1;
    }

    static void update(GunPayload next) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (next.on() && state.on() && next.hits() > state.hits()) {
            hitAt = System.currentTimeMillis();
        }
        Gun gun = player == null ? null : GunItem.of(player.getMainHandItem());
        if (gun != null && gun == held && next.loaded() >= 0 && next.loaded() == state.loaded() - 1) {
            GunAnimator.triggerRecoil(gun);
            float adsDamp = GunAnimator.isAiming() ? 0.65F : 1.0F;
            player.setXRot(player.getXRot() - adsDamp * switch (gun) {
                case PISTOL -> 0.85F;
                case RIFLE -> 1.15F;
                case SHOTGUN -> 3.4F;
                case SNIPER -> 3.8F;
            });
        }
        held = gun;
        state = next;
    }

    static void glow(List<Integer> ids) {
        glowing = ids;
    }

    static void clear() {
        state = GunPayload.OFF;
        glowing = List.of();
        held = null;
        smoothShield = 100F;
        GunAnimator.clear();
    }

    public static boolean glows(Entity entity) {
        return !glowing.isEmpty() && glowing.contains(entity.getId());
    }

    static void render(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        Minecraft game = Minecraft.getInstance();
        LocalPlayer player = game.player;
        if (!state.on() || player == null || player.isSpectator()) {
            return;
        }
        int w = graphics.guiWidth();
        int h = graphics.guiHeight();
        int middle = w / 2;
        int centre = h / 2;

        // 1. Keskin nişancı tam dürbün kaplaması (yalnız elde Sniper ve ADS varken).
        Gun mainGun = GunItem.of(player.getMainHandItem());
        Gun offGun = GunItem.of(player.getOffhandItem());
        Gun activeGun = mainGun != null ? mainGun : offGun;
        boolean holdingGun = activeGun != null;

        if (mainGun == Gun.SNIPER && GunAnimator.ads(delta.getGameTimeDeltaPartialTick(false)) > 0.85F) {
            renderSniperScope(graphics, w, h, middle, centre);
        }

        // 2. Yenilenmiş taktik kalkan çubuğu: sol alt köşede kompakt, ekran ortasını asla kapatmaz (#9 & #18).
        smoothShield += (state.shield() - smoothShield) * 0.25F;
        int sx = 10;
        int sy = h - 26;
        int sw = 96;
        int sh = 14;
        graphics.fill(sx, sy, sx + sw, sy + sh, 0xB810161E);
        graphics.fill(sx, sy, sx + sw, sy + 1, 0x8040B8E8);
        graphics.fill(sx, sy + sh - 1, sx + sw, sy + sh, 0x6010161E);
        if (state.down() > 0) {
            int pct = Math.clamp((12 - Math.min(12, state.down())) * (sw - 4) / 12, 0, sw - 4);
            graphics.fill(sx + 2, sy + 3, sx + 2 + pct, sy + sh - 3, 0xFF9C2C2C);
            graphics.text(game.font, Component.translatable("kulesavasi.hud.shield_down", state.down()), sx + 6, sy + 3, 0xFFFF8888, true);
        } else {
            int fill = Math.clamp(Math.round((sw - 4) * smoothShield / 100F), 0, sw - 4);
            int barCol = smoothShield > 35 ? 0xFF32C8F4 : 0xFFF09830;
            graphics.fill(sx + 2, sy + 3, sx + 2 + fill, sy + sh - 3, barCol);
            graphics.text(game.font, Component.literal(Math.round(smoothShield) + "%"), sx + 6, sy + 3, 0xFFFFFFFF, true);
        }

        // 3. Silah/mermi/doldurma/özel atış göstergeleri: YALNIZ elde silah varken görünür (#18)!
        if (!holdingGun) {
            return;
        }
        if (state.loaded() >= 0) {
            int ax = w - 108;
            int ay = h - 34;
            graphics.fill(ax, ay, w - 10, h - 10, 0xB810161E);
            graphics.fill(ax, ay, w - 10, ay + 1, 0x80E0B850);
            Component ammo = Component.literal(state.loaded() + " / " + state.clip() + "  (+" + state.clips() + ")");
            graphics.text(game.font, ammo, ax + 6, ay + 4, state.loaded() == 0 ? 0xFFFF6060 : 0xFFFFFFFF, true);
            Component special = state.rest() > 0
                    ? Component.literal(state.rest() + " s")
                    : Component.translatable("kulesavasi.gun.ready", KuleClient.SPECIAL.getTranslatedKeyMessage());
            graphics.text(game.font, special, ax + 6, ay + 14, state.rest() > 0 ? 0xFF9098A4 : 0xFF6CE8A4, true);
        }

        if (state.reload() >= 0) {
            graphics.fill(middle - 28, centre + 14, middle + 28, centre + 19, 0xC810161E);
            graphics.fill(middle - 27, centre + 15, middle - 27 + 54 * state.reload() / 100, centre + 18, 0xFF56E0FF);
        }

        // 4. İsabet işareti (hitmarker).
        if (System.currentTimeMillis() - hitAt < 180) {
            for (int i = 3; i < 8; i++) {
                graphics.fill(middle + i, centre + i, middle + i + 1, centre + i + 1, 0xFFFFE040);
                graphics.fill(middle - i, centre + i, middle - i + 1, centre + i + 1, 0xFFFFE040);
                graphics.fill(middle + i, centre - i, middle + i + 1, centre - i + 1, 0xFFFFE040);
                graphics.fill(middle - i, centre - i, middle - i + 1, centre - i + 1, 0xFFFFE040);
            }
        }
    }

    private static void renderSniperScope(GuiGraphicsExtractor graphics, int w, int h, int mx, int my) {
        int r = Math.min(w, h) / 2 - 22;
        graphics.fill(0, 0, w, my - r, 0xF005070A);
        graphics.fill(0, my + r, w, h, 0xF005070A);
        graphics.fill(0, my - r, mx - r, my + r, 0xF005070A);
        graphics.fill(mx + r, my - r, w, my + r, 0xF005070A);
        // İnce keskin nişancı artısı ve mesafe çizgileri.
        graphics.fill(mx - r, my, mx + r, my + 1, 0xC0101010);
        graphics.fill(mx, my - r, mx + 1, my + r, 0xC0101010);
        graphics.fill(mx - 1, my - 1, mx + 2, my + 2, 0xFFFF3838);
        for (int step : new int[] {16, 32, 48}) {
            graphics.fill(mx - 4, my + step, mx + 5, my + step + 1, 0xC0101010);
        }
    }
}
