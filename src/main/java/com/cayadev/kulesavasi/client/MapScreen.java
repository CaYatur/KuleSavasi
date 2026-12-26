package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.clone.ScoutMap;
import com.cayadev.kulesavasi.net.MapPayload;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Keşif haritası: tek kat, iki düğmeyle kat değişir. */
final class MapScreen extends Screen {
    private static final int[] COLORS = {0, 0xFFC9BFA6, 0xFF4A4F58, 0xFFB07F3E, 0xFF3F76D8, 0xFFE8702A, 0xFF8A5A2B, 0xFFE0B33A, 0xFFE03C3C};
    private MapPayload map;

    MapScreen(MapPayload map) {
        super(Component.translatable("kulesavasi.menu.page.harita"));
        this.map = map;
    }

    void update(MapPayload next) {
        map = next;
        rebuildWidgets();
    }

    @Override
    protected void init() {
        int y = height - 28;
        List<Integer> floors = map.floors();
        int at = floors.indexOf(map.floor());
        Button down = Button.builder(Component.translatable("kulesavasi.map.down"), button -> ask(floors.get(at - 1))).bounds(width / 2 - 155, y, 100, 20).build();
        down.active = at > 0;
        addRenderableWidget(down);
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> onClose()).bounds(width / 2 - 50, y, 100, 20).build());
        Button up = Button.builder(Component.translatable("kulesavasi.map.up"), button -> ask(floors.get(at + 1))).bounds(width / 2 + 55, y, 100, 20).build();
        up.active = at >= 0 && at < floors.size() - 1;
        addRenderableWidget(up);
    }

    private void ask(int floor) {
        if (minecraft.player != null) {
            minecraft.player.connection.sendCommand("kule harita " + floor);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(font, map.floors().isEmpty() ? Component.translatable("kulesavasi.map.empty") : Component.translatable("kulesavasi.map.floor", map.floor()), width / 2, 8, 0xFFFFFFFF);
        int rows = map.cells().length / Math.max(1, map.width());
        int size = Math.max(1, Math.min((width - 20) / Math.max(1, map.width()), (height - 60) / Math.max(1, rows)));
        int left = (width - size * map.width()) / 2;
        int top = 22 + (height - 60 - size * rows) / 2;
        graphics.fill(left - 2, top - 2, left + size * map.width() + 2, top + size * rows + 2, 0xFF15181D);
        for (int z = 0; z < rows; z++) {
            int from = 0;
            // Yan yana aynı hücreler tek dikdörtgen çizilir.
            for (int x = 1; x <= map.width(); x++) {
                byte cell = map.cells()[z * map.width() + from];
                if (x == map.width() || map.cells()[z * map.width() + x] != cell) {
                    if (cell != 0) {
                        graphics.fill(left + from * size, top + z * size, left + x * size, top + (z + 1) * size, color(cell));
                    }
                    from = x;
                }
            }
        }
        if (map.x() >= 0 && map.z() >= 0 && map.x() < map.width() && map.z() < rows) {
            graphics.fill(left + map.x() * size - 1, top + map.z() * size - 1, left + (map.x() + 1) * size + 1, top + (map.z() + 1) * size + 1, 0xFF50E070);
        }
    }

    private static int color(byte cell) {
        int color = COLORS[Math.min(COLORS.length - 1, cell % ScoutMap.OLD)];
        return cell >= ScoutMap.OLD ? color & 0x00FFFFFF | 0x55000000 : color;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
