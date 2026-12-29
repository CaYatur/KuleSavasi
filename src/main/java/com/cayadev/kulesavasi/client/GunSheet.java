package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.core.gun.Attachment.Mag;
import com.cayadev.kulesavasi.core.gun.Attachment.Muzzle;
import com.cayadev.kulesavasi.core.gun.Attachment.Optic;
import com.cayadev.kulesavasi.core.gun.Attachment.Underbarrel;
import com.cayadev.kulesavasi.core.gun.BallisticsMath.HitZone;
import com.cayadev.kulesavasi.core.gun.DamageTable;
import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.core.gun.GunState;
import com.cayadev.kulesavasi.gun.GunText;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Silahın sayıları ve eklenti düğmeleri. Eklenti ekranı ile silah seçme ekranı aynı parçaları çizer. */
final class GunSheet {
    /** Bir eklenti düğmesi. */
    record Cell(int slot, int value, int x, int y, int w, int h, String label, boolean fits, boolean on, GunState next) {
        boolean over(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    static final int CELL = 16;

    private GunSheet() {
    }

    /** Hasar tablosu: bölge satırları, kalkan ve can sütunları. Dönüş: altındaki ilk boş y. */
    static int damage(GuiGraphicsExtractor g, Font font, Gun gun, int x, int y, int w) {
        g.text(font, GunUi.tr("kulesavasi.sheet.damage"), x, y, GunUi.ACCENT, false);
        y += 11;
        if (gun.isLauncher()) {
            g.text(font, GunUi.tr("kulesavasi.sheet.rocket", GunText.number(DamageTable.ROCKET)), x, y, GunUi.TEXT, false);
            g.text(font, GunUi.tr("kulesavasi.sheet.rocket_reach", GunText.number(DamageTable.ROCKET_REACH)), x, y + 10, GunUi.DIM, false);
            return y + 22;
        }
        int second = x + w * 36 / 100;
        int third = x + w * 70 / 100;
        g.text(font, GunUi.tr("kulesavasi.sheet.to_shield"), second, y, GunUi.SHIELD, false);
        g.text(font, GunUi.tr("kulesavasi.sheet.to_health"), third, y, GunUi.HEALTH, false);
        y += 11;
        HitZone[] zones = {HitZone.HEAD, HitZone.BODY, HitZone.LIMB};
        for (int i = 0; i < zones.length; i++) {
            if (i % 2 == 0) {
                g.fill(x - 3, y - 2, x + w + 3, y + 9, 0x18FFFFFF);
            }
            g.text(font, GunText.zone(zones[i]).getString(), x, y, i == 0 ? GunUi.WARN : GunUi.TEXT, false);
            g.text(font, GunText.shield(gun, zones[i]), second, y, GunUi.TEXT, false);
            g.text(font, GunText.health(gun, zones[i]), third, y, GunUi.TEXT, false);
            y += 11;
        }
        y += 1;
        for (String line : wrap(font, GunText.distance(gun).getString(), w)) {
            g.text(font, line, x, y, GunUi.FAINT, false);
            y += 9;
        }
        y += 2;
        for (String line : wrap(font, GunText.breaks(gun).getString(), w)) {
            g.text(font, line, x, y, GunUi.WARN, false);
            y += 9;
        }
        return y + 3;
    }

    static List<String> wrap(Font font, String text, int room) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (!line.isEmpty() && font.width(line + " " + word) > room) {
                lines.add(line.toString());
                line.setLength(0);
            }
            line.append(line.isEmpty() ? "" : " ").append(word);
        }
        lines.add(line.toString());
        return lines;
    }

    /** Silahın öteki sayıları. next doluysa eklentinin yapacağı fark ok ile ve renkli yazılır. */
    static int stats(GuiGraphicsExtractor g, Font font, Gun gun, GunState now, GunState next, int x, int y, int w) {
        GunState after = next == null ? now : next;
        y = stat(g, font, "rate", gun.rpm(), gun.rpm(), "kulesavasi.sheet.unit.rpm", false, x, y, w);
        y = stat(g, font, "clip", now.effectiveClip(gun), after.effectiveClip(gun), "", false, x, y, w);
        if (gun.shellByShell()) {
            y = stat(g, font, "shell", now.effectiveShellTicks(gun) / 20.0, after.effectiveShellTicks(gun) / 20.0, "kulesavasi.sheet.unit.seconds", true, x, y, w);
        } else {
            y = stat(g, font, "reload", now.effectiveReloadTicks(gun, true) / 20.0, after.effectiveReloadTicks(gun, true) / 20.0, "kulesavasi.sheet.unit.seconds", true, x, y, w);
        }
        y = stat(g, font, "recoil", now.effectiveRecoilPitch(gun), after.effectiveRecoilPitch(gun), "kulesavasi.sheet.unit.degrees", true, x, y, w);
        y = stat(g, font, "hip", now.effectiveHipSpread(gun), after.effectiveHipSpread(gun), "kulesavasi.sheet.unit.degrees", true, x, y, w);
        y = stat(g, font, "aim", now.effectiveAdsSpread(gun), after.effectiveAdsSpread(gun), "kulesavasi.sheet.unit.degrees", true, x, y, w);
        y = stat(g, font, "ads", gun.adsTicks() / now.optic().adsSpeedMult() / 20.0, gun.adsTicks() / after.optic().adsSpeedMult() / 20.0, "kulesavasi.sheet.unit.seconds", true, x, y, w);
        return stat(g, font, "sound", now.heardFrom(), after.heardFrom(), "kulesavasi.sheet.unit.blocks", true, x, y, w);
    }

    private static int stat(GuiGraphicsExtractor g, Font font, String key, double now, double next, String unit, boolean lowerIsBetter, int x, int y, int w) {
        g.text(font, GunUi.tr("kulesavasi.sheet.stat." + key), x, y, GunUi.DIM, false);
        String from = GunText.number(now);
        String to = GunText.number(next);
        String tail = unit.isEmpty() ? "" : " " + GunUi.tr(unit);
        if (from.equals(to)) {
            GunUi.right(g, font, from + tail, x + w, y, GunUi.TEXT, false);
        } else {
            int color = next < now == lowerIsBetter ? GunUi.GOOD : GunUi.BAD;
            GunUi.right(g, font, to + tail, x + w, y, color, false);
            GunUi.right(g, font, from + " → ", x + w - font.width(to + tail), y, GunUi.FAINT, false);
        }
        return y + 10;
    }

    static final int STATS_HEIGHT = 80;

    /** Eklenti düğmelerini yerleştirir: her yuva bir başlık ve altında düğmeleri. */
    static List<Cell> cells(Font font, Gun gun, GunState st, int x, int y, int w, int gap) {
        List<Cell> cells = new ArrayList<>();
        int each = (w - 4) / 3;
        int top = y;
        int n = 0;
        for (Optic optic : Optic.values()) {
            cells.add(new Cell(0, optic.ordinal(), x + n % 3 * (each + 2), top + 10 + n / 3 * (CELL + 2), each, CELL, GunUi.tr("kulesavasi.attach.optic." + optic.key()),
                    gun.supportsOptic(optic), st.optic() == optic, st.withOptic(optic)));
            n++;
        }
        top += 10 + 2 * (CELL + 2) + gap;
        n = 0;
        for (Muzzle muzzle : Muzzle.values()) {
            cells.add(new Cell(1, muzzle.ordinal(), x + n++ * (each + 2), top + 10, each, CELL, GunUi.tr("kulesavasi.attach.muzzle." + muzzle.key()),
                    !gun.isLauncher() && (muzzle != Muzzle.SUPPRESSOR || gun.supportsSuppressor()), st.muzzle() == muzzle, st.withMuzzle(muzzle)));
        }
        top += 10 + CELL + 2 + gap;
        n = 0;
        for (Mag mag : Mag.values()) {
            cells.add(new Cell(2, mag.ordinal(), x + n++ * (each + 2), top + 10, each, CELL, GunUi.tr("kulesavasi.attach.mag." + mag.key()),
                    !gun.isLauncher(), st.mag() == mag, st.withMag(gun, mag)));
        }
        top += 10 + CELL + 2 + gap;
        n = 0;
        for (Underbarrel under : Underbarrel.values()) {
            cells.add(new Cell(3, under.ordinal(), x + n++ * (each + 2), top + 10, each, CELL, GunUi.tr("kulesavasi.attach.under." + under.key()),
                    under == Underbarrel.NONE || gun.supportsUnderbarrel(), st.underbarrel() == under, st.withUnderbarrel(under)));
        }
        return cells;
    }

    static int cellsHeight(int gap) {
        return 4 * 10 + 5 * (CELL + 2) + 3 * gap;
    }

    private static final String[] SLOTS = {"optic", "muzzle", "mag", "under"};

    static void drawCells(GuiGraphicsExtractor g, Font font, List<Cell> cells, Cell hover) {
        int slot = -1;
        for (Cell cell : cells) {
            if (cell.slot() != slot) {
                slot = cell.slot();
                g.text(font, GunUi.tr("kulesavasi.attach.slot." + SLOTS[slot]), cell.x(), cell.y() - 10, GunUi.ACCENT, false);
            }
            boolean hot = cell == hover && cell.fits();
            GunUi.cut(g, cell.x(), cell.y(), cell.w(), cell.h(), cell.on() ? GunUi.GOOD : hot ? GunUi.ACCENT : GunUi.LINE);
            GunUi.cut(g, cell.x() + 1, cell.y() + 1, cell.w() - 2, cell.h() - 2, cell.on() ? 0xFF17342A : hot ? GunUi.BOX_HOVER : cell.fits() ? GunUi.BOX : 0xFF12171D);
            String label = GunUi.fit(font, cell.label(), cell.w() - 6);
            g.text(font, label, cell.x() + (cell.w() - font.width(label)) / 2, cell.y() + 4, cell.on() ? GunUi.GOOD : cell.fits() ? GunUi.TEXT : GunUi.FAINT, false);
        }
    }
}
