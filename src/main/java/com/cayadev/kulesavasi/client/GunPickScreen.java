package com.cayadev.kulesavasi.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.core.gun.GunState;
import com.cayadev.kulesavasi.net.PagePayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Savaşa hangi uzun silahla girileceği. Sunucunun "silahlar" sayfasını kartlarla ve üstüne gelinen silahın tam sayılarıyla çizer. */
public final class GunPickScreen extends Screen {
    /** @param chosen seçili silah; düğmesi kapalı ama yazısı yeşil gelir */
    record Card(Gun gun, String name, String hint, boolean open, boolean chosen, int x, int y, int w, int h) {
        boolean over(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private PagePayload page;

    GunPickScreen(PagePayload page) {
        super(page.title());
        this.page = page;
    }

    PagePayload page() {
        return page;
    }

    void update(PagePayload next) {
        page = next;
    }

    private static int[] frame(int width, int height) {
        int w = Math.min(440, width - 12);
        int h = Math.min(226, height - 8);
        return new int[] {(width - w) / 2, (height - h) / 2, w, h};
    }

    /** Kartlar iki sütunda dizilir; sayılar sağda, dar pencerede altta kalan yere sığdığı kadar yazılır. */
    static List<Card> cards(List<Card> plain, int width, int height) {
        int[] f = frame(width, height);
        boolean narrow = f[2] < 380;
        int area = narrow ? f[2] - 16 : f[2] * 48 / 100;
        int each = (area - 4) / 2;
        int rows = (plain.size() + 1) / 2;
        int tall = Math.clamp((f[3] - 74) / Math.max(1, rows) - 4, 26, 32);
        List<Card> out = new ArrayList<>();
        for (int i = 0; i < plain.size(); i++) {
            Card c = plain.get(i);
            out.add(new Card(c.gun(), c.name(), c.hint(), c.open(), c.chosen(), f[0] + 8 + i % 2 * (each + 4), f[1] + 24 + i / 2 * (tall + 4), each, tall));
        }
        return out;
    }

    private List<Card> cards() {
        List<Card> plain = new ArrayList<>();
        for (PagePayload.Entry entry : page.buttons()) {
            Gun gun = Gun.parse(entry.command().replace("silah ", ""));
            if (gun != null) {
                var color = entry.label().getStyle().getColor();
                boolean chosen = color != null && color.equals(net.minecraft.network.chat.TextColor.fromLegacyFormat(net.minecraft.ChatFormatting.GREEN));
                plain.add(new Card(gun, entry.label().getString(), entry.hint().getString(), entry.enabled(), chosen, 0, 0, 0, 0));
            }
        }
        return cards(plain, width, height);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && minecraft.player != null) {
            for (Card card : cards()) {
                if (card.over(event.x(), event.y())) {
                    if (card.open()) {
                        minecraft.player.connection.sendCommand("kule silah " + card.gun().key());
                        minecraft.player.connection.sendCommand("kule sayfa silahlar yenile");
                    }
                    return true;
                }
            }
            int[] f = frame(width, height);
            if (overBack(f, event.x(), event.y())) {
                minecraft.gui.setScreen(new KuleScreen());
                return true;
            }
        }
        return super.mouseClicked(event, doubled);
    }

    private static boolean overBack(int[] f, double x, double y) {
        return x >= f[0] + f[2] - 66 && x < f[0] + f[2] - 8 && y >= f[1] + 4 && y < f[1] + 17;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        List<Card> cards = cards();
        List<String> text = page.text().stream().map(Component::getString).toList();
        draw(g, font, width, height, page.title().getString(), cards, text, mouseX, mouseY);
        for (Card card : cards) {
            ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("kulesavasi:gun_" + card.gun().key())));
            g.pose().pushMatrix();
            g.pose().translate(card.x() + 4, card.y() + (card.h() - 24) / 2F);
            g.pose().scale(1.5F, 1.5F);
            g.item(stack, 0, 0);
            g.pose().popMatrix();
        }
    }

    static void draw(GuiGraphicsExtractor g, Font font, int width, int height, String title, List<Card> cards, List<String> text, int mouseX, int mouseY) {
        int[] f = frame(width, height);
        GunUi.panel(g, f[0], f[1], f[2], f[3]);
        g.text(font, title, f[0] + 8, f[1] + 7, GunUi.TEXT, true);
        boolean back = overBack(f, mouseX, mouseY);
        GunUi.cut(g, f[0] + f[2] - 66, f[1] + 4, 58, 13, back ? GunUi.BOX_HOVER : GunUi.BOX);
        String label = GunUi.tr("kulesavasi.menu.back");
        g.text(font, label, f[0] + f[2] - 37 - font.width(label) / 2, f[1] + 7, back ? GunUi.ACCENT : GunUi.DIM, false);
        g.fill(f[0] + 6, f[1] + 19, f[0] + f[2] - 6, f[1] + 20, GunUi.LINE);

        Card shown = null;
        for (Card card : cards) {
            if (shown == null && card.chosen()) {
                shown = card;
            }
        }
        Card hover = null;
        for (Card card : cards) {
            if (card.over(mouseX, mouseY)) {
                hover = card;
                shown = card;
            }
        }
        for (Card card : cards) {
            boolean hot = card == hover && card.open();
            GunUi.cut(g, card.x(), card.y(), card.w(), card.h(), card.chosen() ? GunUi.GOOD : hot ? GunUi.ACCENT : GunUi.LINE);
            GunUi.cut(g, card.x() + 1, card.y() + 1, card.w() - 2, card.h() - 2, card.chosen() ? 0xFF17342A : hot ? GunUi.BOX_HOVER : card.open() ? GunUi.BOX : 0xFF12171D);
            int room = card.w() - 38;
            int y = card.y() + card.h() / 2 - 8;
            g.text(font, GunUi.fit(font, card.name(), room), card.x() + 33, y, card.chosen() ? GunUi.GOOD : card.open() ? GunUi.TEXT : GunUi.FAINT, false);
            g.text(font, GunUi.fit(font, GunUi.tr("kulesavasi.gun.class." + card.gun().weaponClass().key()), room), card.x() + 33, y + 10, GunUi.FAINT, false);
        }
        boolean narrow = f[2] < 380;
        int bottomOfCards = cards.isEmpty() ? f[1] + 24 : cards.getLast().y() + cards.getLast().h();
        int noteY = bottomOfCards + 6;
        int noteW = narrow ? f[2] - 16 : f[2] * 48 / 100;
        if (shown != null) {
            String state = GunUi.tr(shown.chosen() ? "kulesavasi.pick.chosen" : shown.open() ? "kulesavasi.pick.click" : "kulesavasi.pick.locked");
            if (narrow) {
                for (String line : GunSheet.wrap(font, shown.name() + ": " + shown.hint(), noteW)) {
                    g.text(font, line, f[0] + 8, noteY, GunUi.WARN, false);
                    noteY += 10;
                }
            } else {
                int x = f[0] + 8 + noteW + 12;
                int w = f[0] + f[2] - 8 - x;
                g.text(font, shown.name(), x, f[1] + 25, GunUi.TEXT, true);
                GunUi.right(g, font, state, x + w, f[1] + 25, shown.chosen() ? GunUi.GOOD : shown.open() ? GunUi.ACCENT : GunUi.FAINT, false);
                int y = GunSheet.damage(g, font, shown.gun(), x, f[1] + 39, w);
                GunState st = GunState.defaultFor(shown.gun());
                GunSheet.stats(g, font, shown.gun(), st, null, x, Math.max(y, f[1] + f[3] - 6 - GunSheet.STATS_HEIGHT), w);
            }
        }
        for (String line : text) {
            // Sığmayan cümle yarım yazılmaz
            List<String> parts = GunSheet.wrap(font, line, noteW);
            if (noteY + parts.size() * 9 > f[1] + f[3] - 3) {
                break;
            }
            for (String part : parts) {
                g.text(font, part, f[0] + 8, noteY, GunUi.FAINT, false);
                noteY += 9;
            }
            noteY += 2;
        }
    }
}
