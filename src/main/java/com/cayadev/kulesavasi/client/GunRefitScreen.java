package com.cayadev.kulesavasi.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.core.gun.GunState;
import com.cayadev.kulesavasi.gun.GunItem;
import com.cayadev.kulesavasi.gun.GunText;
import com.cayadev.kulesavasi.net.RefitPayload;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** [Z] Eklenti ekranı: solda silahın tam hasarı ve sayıları, sağda eklentiler. Üstüne gelinen eklentinin farkı sayılarda görünür. */
public final class GunRefitScreen extends Screen {
    /** Pencereye göre yerleşim. Dar pencerede iki yarı sekmeye bölünür. */
    record Frame(int x, int y, int w, int h, boolean tabs) {
        static Frame of(int width, int height) {
            int w = Math.min(468, width - 12);
            return new Frame((width - w) / 2, Math.max(4, (height - 224) / 2), w, Math.min(224, height - 8), w < 400);
        }

        int leftW() {
            return tabs ? w - 16 : (w - 28) * 46 / 100;
        }

        int rightX() {
            return tabs ? x + 8 : x + 8 + leftW() + 12;
        }

        int rightW() {
            return tabs ? w - 16 : w - 28 - leftW();
        }

        int top() {
            return y + (tabs ? 36 : 24);
        }

        int gap() {
            return Math.clamp((y + h - 30 - top() - GunSheet.cellsHeight(0)) / 3, 0, 7);
        }
    }

    private boolean numbers;

    public GunRefitScreen() {
        super(Component.translatable("kulesavasi.refit.title"));
    }

    private ItemStack held() {
        return minecraft != null && minecraft.player != null ? minecraft.player.getMainHandItem() : ItemStack.EMPTY;
    }

    private List<GunSheet.Cell> cells() {
        ItemStack stack = held();
        Gun gun = GunItem.of(stack);
        Frame frame = Frame.of(width, height);
        return gun == null || frame.tabs() && numbers ? List.of()
                : GunSheet.cells(font, gun, GunItem.state(stack), frame.rightX(), frame.top(), frame.rightW(), frame.gap());
    }

    /** Bir eklenti düğmesinin ortası; istemci denemesi buraya tıklar. */
    public int[] spot(int slot, int value) {
        for (GunSheet.Cell cell : cells()) {
            if (cell.slot() == slot && cell.value() == value) {
                return new int[] {cell.x() + cell.w() / 2, cell.y() + cell.h() / 2};
            }
        }
        return null;
    }

    @Override
    public void tick() {
        if (GunItem.of(held()) == null) {
            onClose();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        Frame frame = Frame.of(width, height);
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            if (frame.tabs() && event.y() >= frame.y() + 17 && event.y() < frame.y() + 32 && event.x() >= frame.x() + 8 && event.x() < frame.x() + frame.w() - 8) {
                numbers = event.x() >= frame.x() + frame.w() / 2.0;
                return true;
            }
            for (GunSheet.Cell cell : cells()) {
                if (cell.over(event.x(), event.y())) {
                    if (cell.fits() && !cell.on() && minecraft.player != null && minecraft.player.connection.hasChannel(RefitPayload.TYPE)) {
                        ClientPacketDistributor.sendToServer(new RefitPayload(cell.slot(), cell.value()));
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubled);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        ItemStack stack = held();
        Gun gun = GunItem.of(stack);
        if (gun != null) {
            draw(g, font, width, height, stack.getHoverName().getString(), gun, GunItem.state(stack), numbers, mouseX, mouseY);
        }
    }

    static void draw(GuiGraphicsExtractor g, Font font, int width, int height, String name, Gun gun, GunState state, boolean numbers, int mouseX, int mouseY) {
        Frame f = Frame.of(width, height);
        GunUi.panel(g, f.x(), f.y(), f.w(), f.h());
        g.text(font, name, f.x() + 8, f.y() + 6, GunUi.TEXT, true);
        g.text(font, gun.caliber(), f.x() + 14 + font.width(name), f.y() + 6, GunUi.WARN, false);
        GunUi.right(g, font, GunUi.tr("kulesavasi.firemode." + state.fireMode().key()), f.x() + f.w() - 8, f.y() + 6, GunUi.DIM, false);
        if (f.tabs()) {
            int half = (f.w() - 20) / 2;
            for (int i = 0; i < 2; i++) {
                boolean on = (i == 1) == numbers;
                int x = f.x() + 8 + i * (half + 4);
                GunUi.cut(g, x, f.y() + 18, half, 13, on ? 0xFF1C3A4A : GunUi.BOX);
                String tab = GunUi.tr(i == 0 ? "kulesavasi.sheet.tab.parts" : "kulesavasi.sheet.tab.numbers");
                g.text(font, tab, x + (half - font.width(tab)) / 2, f.y() + 21, on ? GunUi.ACCENT : GunUi.DIM, false);
            }
        } else {
            g.fill(f.x() + 6, f.y() + 18, f.x() + f.w() - 6, f.y() + 19, GunUi.LINE);
            g.fill(f.rightX() - 7, f.top(), f.rightX() - 6, f.y() + f.h() - 8, GunUi.LINE);
        }
        boolean parts = !f.tabs() || !numbers;
        GunSheet.Cell hover = null;
        if (parts) {
            List<GunSheet.Cell> cells = GunSheet.cells(font, gun, state, f.rightX(), f.top(), f.rightW(), f.gap());
            for (GunSheet.Cell cell : cells) {
                if (cell.over(mouseX, mouseY)) {
                    hover = cell;
                }
            }
            GunSheet.drawCells(g, font, cells, hover);
        }
        GunState next = hover != null && hover.fits() && !hover.on() ? hover.next() : null;
        if (!f.tabs() || numbers) {
            int y = GunSheet.damage(g, font, gun, f.x() + 8, f.top(), f.leftW());
            GunSheet.stats(g, font, gun, state, next, f.x() + 8, Math.max(y, f.y() + f.h() - 8 - GunSheet.STATS_HEIGHT), f.leftW());
        }
        if (parts) {
            footer(g, font, f, gun, state, hover, next);
        }
    }

    /** Sağ altta: üstüne gelinen eklentinin ne yapacağı. */
    private static void footer(GuiGraphicsExtractor g, Font font, Frame f, Gun gun, GunState state, GunSheet.Cell hover, GunState next) {
        int x = f.rightX();
        int y = f.top() + GunSheet.cellsHeight(f.gap()) + 2;
        int bottom = f.y() + f.h() - 6;
        if (next == null) {
            String text = hover == null ? GunUi.tr("kulesavasi.sheet.hover") + " " + GunUi.tr("kulesavasi.sheet.no_damage_change")
                    : hover.label() + ": " + GunUi.tr(hover.on() ? "kulesavasi.sheet.fitted" : "kulesavasi.sheet.not_fit");
            for (String line : GunSheet.wrap(font, text, f.rightW())) {
                if (y + 8 <= bottom) {
                    g.text(font, line, x, y, GunUi.FAINT, false);
                }
                y += 10;
            }
            return;
        }
        // Farklar iki sütunda, iyiler yeşil kötüler kırmızı.
        List<Component> lines = GunText.change(gun, state, next);
        int half = f.rightW() / 2;
        for (int i = 0; i < lines.size(); i++) {
            int row = y + i / 2 * 10;
            if (row + 8 > bottom) {
                break;
            }
            g.text(font, lines.get(i), x + i % 2 * half, row, GunUi.TEXT, false);
        }
    }
}
