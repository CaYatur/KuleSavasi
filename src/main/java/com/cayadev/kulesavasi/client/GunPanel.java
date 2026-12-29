package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.gun.BulletShield;
import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.core.gun.GunState;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * Savaşta alt çubuğun iki yanındaki göstergeler: solda sabit kalkan, sağda eldeki silahın mermisi. İkisi de eşya
 * çubuğuna, canlara ve yemek çubuğuna hiçbir arayüz ölçeğinde değmez; yer kalmazsa onların üstüne çıkar.
 */
final class GunPanel {
    private static final Identifier SHIELD = KuleSavasi.id("textures/fx/kalkan.png");
    /** Eşya çubuğunun yarısı, yan el gözü ve vuruş göstergesi. */
    private static final int TAKEN = 91 + 29;
    private static final int GAP = 6;

    /** @param reserve yedek şarjör veya roket, sınırsızsa -1 */
    record Ammo(String name, String mode, Gun gun, GunState state, int reserve, float reload, int gained, float gainedAge, String keys) {
    }

    private GunPanel() {
    }

    private static int free(int w) {
        return w / 2 - TAKEN - GAP;
    }

    // --- Kalkan

    /**
     * @param points kalkan puanı
     * @param ghost  az önceki puan; kaybedilen parça açık renkte kalıp erir
     * @param down   kırık kalkanın gelmesine kalan saniye
     */
    static void shield(GuiGraphicsExtractor g, Font font, int w, int h, float points, float ghost, int down, float hurt, float time) {
        int room = free(w) - 4;
        boolean beside = room >= 62;
        int width = beside ? Math.min(118, room) : 84;
        int x = beside ? w / 2 - TAKEN - GAP - width : w / 2 - 91;
        int y = beside ? h - 23 : h - 83;
        float full = (float) BulletShield.FULL;
        boolean broken = down > 0;
        boolean low = !broken && points <= full * 0.35F;
        int color = broken ? GunUi.BAD : low ? GunUi.WARN : GunUi.ACCENT;

        GunUi.cut(g, x, y, width, 20, 0xA80E1319);
        if (hurt > 0) {
            GunUi.cut(g, x, y, width, 20, GunUi.alpha(broken ? 0xFFFF4040 : 0xFFFFFFFF, hurt * 0.35F));
        }
        int frame = broken ? 2 : low ? 1 : 0;
        g.blit(RenderPipelines.GUI_TEXTURED, SHIELD, x + 3, y + 2, frame * 16F, 0F, 16, 16, 48, 16);

        int barX = x + 22;
        int barW = width - 26;
        int parts = 5;
        String count = broken ? GunUi.tr("kulesavasi.hud.shield_back", down) : String.valueOf(Math.round(points));
        g.text(font, count, barX, y + 2, broken ? GunUi.BAD : low ? GunUi.WARN : GunUi.TEXT, true);
        if (!broken && barW >= 60) {
            GunUi.right(g, font, "/ " + Math.round(full), x + width - 4, y + 2, GunUi.FAINT, false);
        }
        for (int i = 0; i < parts; i++) {
            int a = barX + i * (barW + 1) / parts;
            int b = barX + (i + 1) * (barW + 1) / parts - 1;
            g.fill(a, y + 12, b, y + 17, broken ? 0xFF3A1B1E : 0xFF232E3A);
            float from = full * i / parts;
            float each = full / parts;
            if (!broken) {
                int old = a + Math.round((b - a) * Math.clamp((ghost - from) / each, 0F, 1F));
                int now = a + Math.round((b - a) * Math.clamp((points - from) / each, 0F, 1F));
                g.fill(a, y + 12, old, y + 17, 0xFFE9F6FF);
                g.fill(a, y + 12, now, y + 17, color);
                g.fill(a, y + 12, now, y + 13, GunUi.mix(color, 0xFFFFFFFF, 0.45F));
            }
        }
        if (broken) {
            // Geri gelişi dolan ince çizgiyle görünür.
            float back = Math.clamp(1 - down * 20F / BulletShield.DOWN, 0F, 1F);
            float pulse = 0.6F + 0.4F * (float) Math.sin(time * 0.3F);
            g.fill(barX, y + 12, barX + Math.round(barW * back), y + 17, GunUi.mix(0xFF7A2A2C, GunUi.BAD, pulse));
        }
    }

    // --- Silah

    /** Silah paneli sığmıyorsa eşya çubuğunun sağ üstüne çıkar. */
    private static int[] corner(int w, int h, int width) {
        boolean beside = free(w) >= width;
        return new int[] {w - 4, beside ? h - 3 : h - 56};
    }

    /** Arkası sola doğru erir, sahneyi kapatmaz. */
    private static void back(GuiGraphicsExtractor g, int x, int y, int width, int bottom) {
        int fade = 40;
        for (int i = 0; i < fade; i += 2) {
            g.fill(x + i, y, x + i + 2, bottom, 176 * (i + 2) / fade << 24 | 0x0E1319);
        }
        g.fill(x + fade, y, x + width, bottom, 176 << 24 | 0x0E1319);
    }

    static void gun(GuiGraphicsExtractor g, Font font, int w, int h, Ammo ammo, float time) {
        Gun gun = ammo.gun();
        GunState state = ammo.state();
        int width = Math.clamp(free(w), 82, 112);
        int[] at = corner(w, h, width);
        int right = at[0];
        int bottom = at[1];
        int x = right - width;
        int y = bottom - 36;
        int clip = state.effectiveClip(gun);
        int loaded = state.loaded();
        boolean reloading = ammo.reload() >= 0;
        boolean empty = state.totalRounds() == 0;
        boolean low = !gun.isLauncher() && loaded <= Math.max(1, clip / 4);
        float blink = 0.55F + 0.45F * (float) Math.sin(time * 0.45F);
        int color = reloading ? GunUi.DIM : empty ? GunUi.mix(0xFF8A2A2A, GunUi.BAD, blink) : low ? GunUi.WARN : GunUi.TEXT;

        back(g, x, y, width, bottom);
        g.fill(right - 1, y, right, bottom, reloading ? GunUi.WARN : empty ? GunUi.BAD : GunUi.ACCENT);

        // Üst satır: silahın adı veya ne yapmak gerektiği
        String line = ammo.name();
        int lineColor = GunUi.DIM;
        if (reloading) {
            line = GunUi.tr("kulesavasi.hud.reloading");
            lineColor = GunUi.WARN;
        } else if (empty) {
            line = ammo.reserve() == 0 ? GunUi.tr(gun.isLauncher() ? "kulesavasi.hud.no_rocket" : "kulesavasi.hud.no_clip") : GunUi.tr("kulesavasi.hud.press_reload", ammo.keys());
            lineColor = GunUi.BAD;
        }
        GunUi.right(g, font, GunUi.fit(font, line, width - 10), right - 5, y + 3, lineColor, true);

        // Yedek: sağda şarjör simgesi ve sayısı
        int spareX = right - 24;
        if (ammo.reserve() < 0) {
            GunUi.endless(g, right - 15, y + 20, GunUi.WARN);
        } else {
            String spare = String.valueOf(ammo.reserve());
            int spareColor = ammo.reserve() == 0 ? GunUi.BAD : GunUi.TEXT;
            GunUi.right(g, font, spare, right - 5, y + 19, spareColor, true);
            int iconX = right - 5 - font.width(spare) - 9;
            if (gun.isLauncher()) {
                GunUi.round(g, iconX + 2, y + 19, 0xFFC0392F, 0xFF6F7B48);
            } else {
                GunUi.clip(g, iconX, y + 17, ammo.reserve() == 0 ? 0xFF6A3A3A : 0xFF9AA6B4);
            }
            spareX = iconX - 1;
        }
        g.fill(spareX - 3, y + 16, spareX - 2, y + 28, 0x60FFFFFF);
        if (ammo.gained() > 0 && ammo.gainedAge() < 40) {
            // Raftan veya öldürmeden gelen şarjör
            float fade = Math.min(1, (40 - ammo.gainedAge()) / 12F);
            GunUi.right(g, font, "+" + ammo.gained(), right - 5, y - 10 - Math.round(Math.min(6, ammo.gainedAge() / 2)), GunUi.alpha(GunUi.GOOD, fade), true);
        }

        // Ortada iki kat büyük mermi sayısı
        // Namludaki son mermi "0 +1" değil, düz 1 yazar
        boolean last = loaded == 0 && state.chambered();
        String big = last ? "1" : String.valueOf(loaded);
        String tail = state.chambered() && !last ? "+1" : "";
        int small = font.width("/" + clip);
        int numberRight = spareX - 7 - small;
        GunUi.scaled(g, font, big, numberRight - font.width(big) * 2, y + 14, 2F, color);
        if (!tail.isEmpty()) {
            g.text(font, tail, numberRight + 1, y + 13, reloading ? GunUi.FAINT : GunUi.ACCENT, true);
        }
        g.text(font, "/" + clip, numberRight + 1, y + 22, GunUi.FAINT, true);

        // Altta şarjör: az mermide tek tek, çokta kesintisiz
        int barX = x + 6;
        int barW = width - 11;
        int barY = bottom - 5;
        if (reloading) {
            g.fill(barX, barY, barX + barW, barY + 3, 0xFF2A323C);
            g.fill(barX, barY, barX + Math.round(barW * Math.clamp(ammo.reload(), 0F, 1F)), barY + 3, GunUi.WARN);
        } else if (barW / clip >= 2) {
            for (int i = 0; i < clip; i++) {
                int a = barX + i * (barW + 1) / clip;
                int b = barX + (i + 1) * (barW + 1) / clip - 1;
                g.fill(a, barY, b, barY + 3, i < loaded ? color : 0xFF2A323C);
            }
        } else {
            g.fill(barX, barY, barX + barW, barY + 3, 0xFF2A323C);
            g.fill(barX, barY, barX + Math.round(barW * Math.min(1F, loaded / (float) clip)), barY + 3, color);
        }
    }

    /** Bomba ve zırh plakası: adı ve kaç tane kaldığı. */
    static void gear(GuiGraphicsExtractor g, Font font, int w, int h, String name, int count) {
        int width = Math.clamp(free(w), 82, 112);
        int[] at = corner(w, h, width);
        int right = at[0];
        int bottom = at[1];
        int y = bottom - 24;
        int x = right - width;
        back(g, x, y, width, bottom);
        g.fill(right - 1, y, right, bottom, GunUi.ACCENT);
        String big = count < 0 ? "" : String.valueOf(count);
        int bigW = count < 0 ? 12 : font.width(big) * 2;
        if (count < 0) {
            GunUi.endless(g, right - 15, y + 10, GunUi.WARN);
        } else {
            GunUi.scaled(g, font, big, right - 5 - bigW, y + 5, 2F, GunUi.TEXT);
        }
        GunUi.right(g, font, GunUi.fit(font, name, width - bigW - 14), right - 9 - bigW, y + 8, GunUi.DIM, true);
    }

    /** Tuş ipuçları yalnız silah ilk ele alındığında, panelin üstünde kısa süre görünür. */
    static void hints(GuiGraphicsExtractor g, Font font, int w, int h, String text, float alpha) {
        int width = Math.clamp(free(w), 82, 112);
        int[] at = corner(w, h, width);
        if (alpha > 0.03F) {
            GunUi.right(g, font, text, at[0] - 5, at[1] - 48, GunUi.alpha(GunUi.DIM, alpha), true);
        }
    }
}
