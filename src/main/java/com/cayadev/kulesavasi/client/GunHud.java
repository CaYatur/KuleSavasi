package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.gun.GunItem;
import com.cayadev.kulesavasi.net.GunPayload;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * Yenilenmiş kalkan çubuğu, dinamik 4-çubuklu CS/Fortnite taktik nişangâhı ve isabet/kafa vuruşu göstergesi.
 */
public final class GunHud {
    private static GunPayload state = GunPayload.OFF;
    private static List<Integer> glowing = List.of();
    private static long hitAt;
    private static boolean lastHeadshot;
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
            lastHeadshot = next.headshots() > state.headshots();
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(
                    lastHeadshot ? SoundEvents.EXPERIENCE_ORB_PICKUP : SoundEvents.ARROW_HIT_PLAYER,
                    lastHeadshot ? 1.75F : 1.15F,
                    lastHeadshot ? 0.55F : 0.35F));
        }
        Gun gun = player == null ? null : GunItem.of(player.getMainHandItem());
        if (gun != null && gun == held && next.loaded() >= 0 && next.loaded() == state.loaded() - 1) {
            GunAnimator.triggerRecoil(gun);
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
        lastHeadshot = false;
        GunAnimator.clear();
    }

    public static boolean glows(Entity entity) {
        return !glowing.isEmpty() && glowing.contains(entity.getId());
    }

    /** Elde silah varken vanilla sabit '+' nişangâhını gizler; yerine dinamik 4-çubuklu CS nişangâhı çizilir. */
    @SubscribeEvent
    public static void onRenderGuiPre(RenderGuiLayerEvent.Pre event) {
        if (!VanillaGuiLayers.CROSSHAIR.equals(event.getName())) {
            return;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && !player.isSpectator() && GunItem.of(player.getMainHandItem()) != null) {
            event.setCanceled(true);
        }
    }

    static void render(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        Minecraft game = Minecraft.getInstance();
        LocalPlayer player = game.player;
        if (player == null || player.isSpectator()) {
            return;
        }
        int w = graphics.guiWidth();
        int h = graphics.guiHeight();
        int middle = w / 2;
        int centre = h / 2;
        float pt = delta.getGameTimeDeltaPartialTick(false);

        Gun mainGun = GunItem.of(player.getMainHandItem());
        Gun offGun = GunItem.of(player.getOffhandItem());
        Gun activeGun = mainGun != null ? mainGun : offGun;
        boolean holdingGun = activeGun != null;

        // 1. Keskin nişancı tam dürbün kaplaması VEYA dinamik 4-çubuklu CS nişangâhı (savaş dışında elde silah varken de çalışır).
        float ads = GunAnimator.ads(pt);
        if (mainGun == Gun.SNIPER && ads > 0.85F) {
            renderSniperScope(graphics, w, h, middle, centre);
        } else if (mainGun != null && game.gui.screen() == null) {
            renderDynamicCrosshair(graphics, middle, centre, mainGun, ads, GunAnimator.dynamicSpread(pt));
        }

        if (!state.on()) {
            return;
        }

        // 2. Yenilenmiş taktik kalkan çubuğu: sol alt köşede kompakt, ekran ortasını asla kapatmaz.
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
            String txt = state.down() + "s";
            graphics.text(game.font, txt, sx + sw / 2 - game.font.width(txt) / 2, sy + 3, 0xFFFFB0B0, true);
        } else {
            int fill = Math.clamp(Math.round(smoothShield * (sw - 4) / 100F), 0, sw - 4);
            int barCol = smoothShield > 35 ? 0xFF32C8F4 : 0xFFF09830;
            graphics.fill(sx + 2, sy + 3, sx + 2 + fill, sy + sh - 3, barCol);
            String txt = state.shield() + "%";
            graphics.text(game.font, txt, sx + sw / 2 - game.font.width(txt) / 2, sy + 3, 0xFFFFFFFF, true);
        }

        // 3. Silah / mermi / doldurma HUD'u YALNIZ elde silah varken görünür.
        if (!holdingGun) {
            return;
        }
        if (state.loaded() >= 0) {
            int ax = w - 108;
            int ay = h - 32;
            graphics.fill(ax, ay, ax + 98, ay + 24, 0xB010161E);
            graphics.fill(ax, ay, ax + 98, ay + 1, 0x7058D8FF);
            Component ammo = Component.literal(state.loaded() + " / " + state.clip() + "  [" + state.clips() + "]");
            int ammoCol = state.loaded() == 0 ? 0xFFFF5A5A : 0xFFF0F4F8;
            graphics.text(game.font, ammo, ax + 6, ay + 3, ammoCol, true);
            Component special = state.rest() > 0
                    ? Component.literal(state.rest() + " s")
                    : Component.translatable("kulesavasi.gun.ready", KuleClient.SPECIAL.getTranslatedKeyMessage());
            graphics.text(game.font, special, ax + 6, ay + 14, state.rest() > 0 ? 0xFF9098A4 : 0xFF6CE8A4, true);
        }

        if (state.reload() >= 0) {
            graphics.fill(middle - 28, centre + 18, middle + 28, centre + 23, 0xC810161E);
            graphics.fill(middle - 27, centre + 19, middle - 27 + 54 * state.reload() / 100, centre + 22, 0xFF56E0FF);
        }

        // 4. Geliştirilmiş isabet işareti (hitmarker): gövde/kalkan = net beyaz X, kafa vuruşu = büyük altın-kırmızı X!
        long elapsed = System.currentTimeMillis() - hitAt;
        long dur = lastHeadshot ? 240L : 170L;
        if (elapsed < dur) {
            int col = lastHeadshot ? (elapsed < 100L ? 0xFFFF4242 : 0xFFFFD838) : 0xFFF8FAFC;
            int from = lastHeadshot ? 3 : 3;
            int to = lastHeadshot ? 10 : 8;
            for (int i = from; i < to; i++) {
                graphics.fill(middle + i, centre + i, middle + i + 1, centre + i + 1, col);
                graphics.fill(middle - i, centre + i, middle - i + 1, centre + i + 1, col);
                graphics.fill(middle + i, centre - i, middle + i + 1, centre - i + 1, col);
                graphics.fill(middle - i, centre - i, middle - i + 1, centre - i + 1, col);
            }
        }
    }

    private static void renderDynamicCrosshair(GuiGraphicsExtractor graphics, int mx, int my, Gun gun, float ads, float spread) {
        float alphaF = Math.clamp(1.0F - ads * 1.15F, 0F, 1F);
        if (alphaF < 0.05F) {
            return;
        }
        int a = Math.clamp(Math.round(alphaF * 240F), 0, 255);
        int fg = (a << 24) | 0xFFFFFF;
        int bg = ((a * 3 / 4) << 24) | 0x0A0E14;
        float baseGap = switch (gun) {
            case PISTOL -> 4.0F;
            case RIFLE -> 5.0F;
            case SHOTGUN -> 8.5F;
            case SNIPER -> 6.5F;
        };
        int gap = Math.round(baseGap + spread * 14.0F);
        int len = gun == Gun.SHOTGUN ? 5 : 6;

        // Üst, alt, sol, sağ 4 çubuk (koyu 1px kenarlık ile her arka planda net görünür).
        bar(graphics, mx - 1, my - gap - len, 2, len, fg, bg);
        bar(graphics, mx - 1, my + gap, 2, len, fg, bg);
        bar(graphics, mx - gap - len, my - 1, len, 2, fg, bg);
        bar(graphics, mx + gap, my - 1, len, 2, fg, bg);
        // İnce merkez nokta.
        graphics.fill(mx - 1, my - 1, mx + 1, my + 1, fg);
    }

    private static void bar(GuiGraphicsExtractor g, int x, int y, int w, int h, int fg, int bg) {
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, bg);
        g.fill(x, y, x + w, y + h, fg);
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
