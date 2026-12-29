package com.cayadev.kulesavasi.client.show;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;

/** Gösteri yazılarını oyunun arayüzüne çizer. */
record GuiBoard(GuiGraphicsExtractor graphics) implements Board {
    private static final int CELL = 128;

    private static Font font() {
        return Minecraft.getInstance().font;
    }

    @Override
    public int width() {
        return graphics.guiWidth();
    }

    @Override
    public int height() {
        return graphics.guiHeight();
    }

    @Override
    public void fill(double x0, double y0, double x1, double y1, int argb) {
        graphics.fill((int) Math.round(x0), (int) Math.round(y0), (int) Math.round(x1), (int) Math.round(y1), argb);
    }

    @Override
    public void text(String text, double x, double y, double scale, int argb, int align) {
        if (argb >>> 24 < 4) {
            return;
        }
        graphics.pose().pushMatrix();
        graphics.pose().translate((float) x, (float) y);
        graphics.pose().scale((float) scale, (float) scale);
        int shift = align < 0 ? 0 : align == 0 ? -width(text) / 2 : -width(text);
        graphics.text(font(), text, shift, 0, argb, true);
        graphics.pose().popMatrix();
    }

    @Override
    public int width(String text) {
        return font().width(text);
    }

    @Override
    public void icon(int cell, double x, double y, double size, int argb) {
        graphics.pose().pushMatrix();
        graphics.pose().translate((float) x, (float) y);
        graphics.pose().scale((float) size / 16, (float) size / 16);
        // Doku 4x4 bölmedir; her bölme 16 birim sayılır.
        graphics.blit(RenderPipelines.GUI_TEXTURED, ShowRenderer.LIGHTS, 0, 0, cell % 4 * CELL, cell / 4 * CELL, 16, 16, CELL, CELL, CELL * 4, CELL * 4, argb);
        graphics.pose().popMatrix();
    }
}
