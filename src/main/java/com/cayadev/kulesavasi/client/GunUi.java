package com.cayadev.kulesavasi.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Silahla ilgili bütün ekranların ortak görünümü: koyu panel, kesik köşe, mavi vurgu, kehribar uyarı. */
final class GunUi {
    static final int BACK = 0xE60E1319;
    static final int BOX = 0xFF18202A;
    static final int BOX_HOVER = 0xFF223040;
    static final int LINE = 0xFF2C3947;
    static final int ACCENT = 0xFF38C4FF;
    static final int TEXT = 0xFFF2F6FA;
    static final int DIM = 0xFF93A3B5;
    static final int FAINT = 0xFF5C6B7C;
    static final int GOOD = 0xFF58E08A;
    static final int WARN = 0xFFFFB02E;
    static final int BAD = 0xFFFF5650;
    static final int SHIELD = 0xFF7ED8FF;
    static final int HEALTH = 0xFFFF8A80;

    private GunUi() {
    }

    static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        cut(g, x, y, w, h, LINE);
        cut(g, x + 1, y + 1, w - 2, h - 2, BACK | 0xFF000000);
        g.fill(x + 2, y, x + w - 2, y + 1, ACCENT);
    }

    /** Köşeleri birer nokta kesik dikdörtgen. */
    static void cut(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        g.fill(x + 1, y, x + w - 1, y + 1, color);
        g.fill(x, y + 1, x + w, y + h - 1, color);
        g.fill(x + 1, y + h - 1, x + w - 1, y + h, color);
    }

    static void right(GuiGraphicsExtractor g, Font font, String text, int x, int y, int color, boolean shadow) {
        g.text(font, text, x - font.width(text), y, color, shadow);
    }

    static void scaled(GuiGraphicsExtractor g, Font font, String text, float x, float y, float scale, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.text(font, text, 0, 0, color, true);
        g.pose().popMatrix();
    }

    /** Sığmayan yazıyı üç noktayla keser. */
    static String fit(Font font, String text, int room) {
        if (font.width(text) <= room) {
            return text;
        }
        String cut = text;
        while (!cut.isEmpty() && font.width(cut + "...") > room) {
            cut = cut.substring(0, cut.length() - 1);
        }
        return cut + "...";
    }

    static String tr(String key, Object... args) {
        return Component.translatable(key, args).getString();
    }

    static int alpha(int color, float alpha) {
        return Math.clamp(Math.round((color >>> 24) * alpha), 0, 255) << 24 | color & 0xFFFFFF;
    }

    static int mix(int from, int to, float t) {
        int out = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int a = from >>> shift & 255;
            int b = to >>> shift & 255;
            out |= Math.round(a + (b - a) * Math.clamp(t, 0F, 1F)) << shift;
        }
        return out;
    }

    /** Fişek simgesi, 3x8 nokta. */
    static void round(GuiGraphicsExtractor g, int x, int y, int tip, int body) {
        g.fill(x + 1, y, x + 2, y + 1, tip);
        g.fill(x, y + 1, x + 3, y + 3, tip);
        g.fill(x, y + 3, x + 3, y + 8, body);
    }

    /** Şarjör simgesi, 6x10 nokta. */
    static void clip(GuiGraphicsExtractor g, int x, int y, int color) {
        g.fill(x + 1, y, x + 5, y + 2, 0xFFE2B24C);
        g.fill(x + 1, y + 2, x + 6, y + 6, color);
        g.fill(x, y + 6, x + 5, y + 9, color);
        g.fill(x, y + 9, x + 6, y + 10, mix(color, 0xFF000000, 0.35F));
    }

    private static final String[] ENDLESS = {".XX...XX.", "X..X.X..X", "X...X...X", "X..X.X..X", ".XX...XX."};

    /** Sonsuz işareti, 9x5 nokta; yazı tipindeki soluk karakter yerine. */
    static void endless(GuiGraphicsExtractor g, int x, int y, int color) {
        for (int r = 0; r < ENDLESS.length; r++) {
            for (int c = 0; c < 9; c++) {
                if (ENDLESS[r].charAt(c) == 'X') {
                    g.fill(x + c, y + r, x + c + 1, y + r + 1, color);
                }
            }
        }
    }
}
