package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.core.trap.TrapName;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Tuzak çekirdeğine ad verme ekranı: metin kutusu, Kaydet, Temizle, Vazgeç. */
final class TrapRenameScreen extends Screen {
    private final String current;
    private EditBox box;

    TrapRenameScreen(String current) {
        super(Component.translatable("kulesavasi.trap.rename.title"));
        this.current = current;
    }

    @Override
    protected void init() {
        int cx = width / 2;
        int y = height / 2 - 30;
        String typed = box == null ? current : box.getValue();
        box = new EditBox(font, cx - 110, y, 220, 20, Component.translatable("kulesavasi.trap.rename.title"));
        box.setMaxLength(TrapName.MAX_LENGTH);
        box.setValue(typed);
        box.setHint(Component.translatable("kulesavasi.trap.rename.box_hint"));
        addRenderableWidget(box);
        setInitialFocus(box);
        addRenderableWidget(Button.builder(Component.translatable("kulesavasi.trap.rename.save"), b -> save()).bounds(cx - 110, y + 28, 70, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("kulesavasi.trap.rename.clear"), b -> send("temizle")).bounds(cx - 35, y + 28, 70, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("kulesavasi.trap.rename.cancel"), b -> onClose()).bounds(cx + 40, y + 28, 70, 20).build());
    }

    private void save() {
        String name = TrapName.clean(box.getValue());
        send(name == null ? "temizle" : name);
    }

    private void send(String name) {
        if (minecraft.player != null) {
            minecraft.player.connection.sendCommand("kule tuzak isim " + name);
        }
        onClose();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(font, title, width / 2, height / 2 - 48, 0xFFFFFFFF);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
