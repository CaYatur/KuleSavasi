package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.net.PagePayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Sunucunun gönderdiği sayfayı çizer. Tüm GUI ölçeklerinde taşma/kesilme olmadan sığar. */
public final class PageScreen extends Screen {
    private record Icon(ItemStack stack, int x, int y) {
    }

    private PagePayload page;
    private int part;
    private int parts = 1;
    private int left;
    private int top;
    private int textBottom;
    private List<FormattedCharSequence> lines = List.of();
    private final List<Icon> icons = new ArrayList<>();

    PageScreen(PagePayload page) {
        super(page.title());
        this.page = page;
    }

    public PagePayload page() {
        return page;
    }

    void update(PagePayload next) {
        if (!next.id().equals(page.id())) {
            part = 0;
        }
        page = next;
        rebuildWidgets();
    }

    @Override
    protected void init() {
        icons.clear();
        int columns = Math.max(1, Math.min(page.columns(), Math.max(1, (width - 24) / 96)));
        int wide = Math.min(columns == 1 ? 300 : 136 * columns, width - 24);
        left = (width - wide) / 2;

        List<FormattedCharSequence> wrapped = new ArrayList<>();
        for (Component line : page.text()) {
            wrapped.addAll(font.split(line, wide));
        }

        int titleY = 12;
        top = titleY + 14;
        int bottomBarY = height - 28;
        int availableH = Math.max(40, bottomBarY - top - 6);
        int textRoom = page.buttons().isEmpty() ? availableH : Math.min(availableH / 3, Math.max(20, wrapped.size() * 10));
        int textLines = Math.min(wrapped.size(), Math.max(1, textRoom / 10));
        int textParts = wrapped.isEmpty() ? 1 : (wrapped.size() + textLines - 1) / textLines;
        int shownTextLines = wrapped.isEmpty() ? 0 : Math.min(textLines, wrapped.size());
        textBottom = top + shownTextLines * 10 + (shownTextLines > 0 ? 6 : 0);

        int btnAreaH = Math.max(22, bottomBarY - textBottom - 4);
        int rowStep = btnAreaH >= 110 ? 22 : 20;
        int btnH = rowStep - 2;
        int rows = Math.max(1, btnAreaH / rowStep);
        int perPart = rows * columns;

        parts = Math.max(textParts, Math.max(1, (page.buttons().size() + perPart - 1) / perPart));
        part = Math.clamp(part, 0, parts - 1);
        int textPart = Math.min(part, textParts - 1);
        lines = wrapped.isEmpty() ? List.of()
                : wrapped.subList(textPart * textLines, Math.min(wrapped.size(), (textPart + 1) * textLines));

        int each = (wide - (columns - 1) * 4) / columns;
        for (int i = part * perPart; i < Math.min(page.buttons().size(), (part + 1) * perPart); i++) {
            PagePayload.Entry entry = page.buttons().get(i);
            int place = i - part * perPart;
            int x = left + (place % columns) * (each + 4);
            int y = textBottom + (place / columns) * rowStep;
            if (y + btnH > bottomBarY - 2) {
                continue;
            }
            boolean icon = !entry.icon().isEmpty();
            Button button = Button.builder(entry.label(), ignored -> press(entry))
                    .bounds(icon ? x + 20 : x, y, icon ? Math.max(24, each - 20) : each, btnH)
                    .build();
            button.active = entry.enabled();
            if (!entry.hint().getString().isEmpty()) {
                button.setTooltip(Tooltip.create(entry.hint()));
            }
            addRenderableWidget(button);
            if (icon) {
                Identifier id = Identifier.tryParse(entry.icon());
                Item item = id == null ? Items.AIR : BuiltInRegistries.ITEM.getValue(id);
                icons.add(new Icon(new ItemStack(item), x, y + Math.max(0, (btnH - 16) / 2)));
            }
        }

        addRenderableWidget(Button.builder(Component.translatable("kulesavasi.menu.back"), ignored -> back())
                .bounds(left, bottomBarY, 84, 20).build());
        if (parts > 1) {
            addRenderableWidget(Button.builder(Component.translatable("kulesavasi.menu.page", part + 1, parts), ignored -> {
                part = (part + 1) % parts;
                rebuildWidgets();
            }).bounds(left + wide - 110, bottomBarY, 110, 20).build());
        }
    }

    private void press(PagePayload.Entry entry) {
        if (minecraft.player == null || entry.command().isEmpty()) {
            return;
        }
        String cmd = entry.command();
        if (cmd.startsWith("atolye raf ") || cmd.startsWith("tuzak sec ")) {
            part = 0;
        }
        minecraft.player.connection.sendCommand("kule " + cmd);
        if (entry.closes()) {
            onClose();
        } else if (!cmd.startsWith("sayfa ") && !cmd.startsWith("atolye ") && !cmd.startsWith("tuzak ")) {
            // atolye ve tuzak komutları sunucudan kendi güncel sayfasını doğrudan gönderir (#27, #36).
            minecraft.player.connection.sendCommand("kule sayfa " + page.id() + " yenile");
        }
    }

    private void back() {
        minecraft.gui.setScreen(new KuleScreen());
    }

    private int refreshIn;

    /** Tuzak sayfaları açıkken durum (bekleme, dolum) canlı kalsın diye saniyede bir yenilenir. */
    @Override
    public void tick() {
        if ((page.id().equals("tuzaklar") || page.id().equals("tuzak")) && ++refreshIn >= 20) {
            refreshIn = 0;
            if (minecraft.player != null) {
                minecraft.player.connection.sendCommand("kule sayfa " + page.id() + " yenile");
            }
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(font, title(), width / 2, 12, 0xFFFFFFFF);
        for (int i = 0; i < lines.size(); i++) {
            graphics.text(font, lines.get(i), left, top + i * 10, 0xFFD8DEE6, true);
        }
        for (Icon icon : icons) {
            if (!icon.stack().isEmpty()) {
                graphics.item(icon.stack(), icon.x(), icon.y());
            }
        }
    }

    private Component title() {
        return page.title();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
