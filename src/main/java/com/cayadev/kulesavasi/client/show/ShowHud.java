package com.cayadev.kulesavasi.client.show;

import java.util.ArrayList;
import java.util.List;

/** Gösterinin yazıları: uyarı, kazanan başlığı, MVP kartı, ödüller, isimler ve tuşlar. Metinler çevrilmiş gelir. */
public final class ShowHud {
    private static final int GOLD = 0xFFC83A;
    private static final int WHITE = 0xFFFFFF;
    private static final int GREY = 0xB9C0CC;
    private static final int PANEL = 0x12141C;

    /** Renkli ad. */
    public record Name(String text, int color) {
    }

    /** @param stat boşsa altında yazı çıkmaz */
    public record Star(String name, int color, String stat) {
    }

    /** Bir ödül: başlığı, sayısı ve alanlar. */
    public record Prize(String title, String value, List<Name> holders) {
    }

    /**
     * @param result  kazananın başlığı
     * @param mvp     MVP adları; yoksa boş
     * @param points  MVP puanı yazısı
     * @param reasons MVP'yi MVP yapan işler
     * @param song    çalan müzik
     * @param dances  oyuncu sahnedeyse dansların adları, değilse boş
     */
    public record Texts(String warning, String result, int color, String mvpTitle, List<Name> mvp, String points, List<String> reasons, String song,
                        List<Star> stars, String prizeTitle, List<Prize> prizes, List<String> dances, String danceHint) {
    }

    private final Texts texts;

    public ShowHud(Texts texts) {
        this.texts = texts;
    }

    private static int alpha(double alpha, int rgb) {
        return (int) (255 * Math.clamp(alpha, 0, 1)) << 24 | rgb;
    }

    /** Çok saydam yazı bazı yazı tiplerinde tam dolu çizilir; o yüzden hiç çizilmez. */
    private static void text(Board b, String text, double x, double y, double scale, double alpha, int rgb, int align) {
        if (alpha > .06) {
            b.text(text, x, y, scale, alpha(alpha, rgb), align);
        }
    }

    /** Sığmayan yazıyı küçültür. */
    private static double fit(Board b, String text, double scale, double room) {
        return Math.min(scale, room / Math.max(1, b.width(text)));
    }

    /** Koyu takım renkleri koyu zeminde de okunsun. */
    private static int bright(int rgb) {
        int r = (int) Shot.mix(rgb >> 16 & 255, 255, .34);
        int g = (int) Shot.mix(rgb >> 8 & 255, 255, .34);
        int b = (int) Shot.mix(rgb & 255, 255, .34);
        return r << 16 | g << 8 | b;
    }

    // --- Bomba

    public void bomb(Board b, NukeScene scene, double time, double seconds, boolean soft) {
        int w = b.width();
        int h = b.height();
        double after = scene.after(time);
        if (after > 0) {
            b.fill(0, 0, w, h, alpha(.2 * Shot.smooth(.3, 2, after), 0x2A1206));
        }
        b.fill(0, 0, w, h, alpha(scene.flash(time, soft), 0xFFFAF0));
        double open = Shot.smooth(0, .8, time);
        double bar = h * .085 * open;
        b.fill(0, 0, w, bar, 0xFF000000);
        b.fill(0, h - bar, w, h, 0xFF000000);
        double warn = Shot.smooth(.4, 1, time) * (1 - Shot.smooth(-.6, -.2, after));
        if (warn > 0) {
            // Ağır ağır soluyan uyarı; yanıp sönmez
            double pulse = .72 + .28 * Math.sin(time * 3.2);
            double size = 13;
            double scale = fit(b, texts.warning, 1, w * .7);
            double wide = b.width(texts.warning) * scale + size + 18;
            double x = w / 2.0 - wide / 2;
            double y = bar + 8;
            b.fill(x, y, x + wide, y + size + 6, alpha(.72 * warn, 0x1A0E08));
            b.fill(x, y, x + 2, y + size + 6, alpha(warn * pulse, 0xFF7A28));
            b.icon(Atlas.TREFOIL, x + 6, y + 3, size, alpha(warn, WHITE));
            text(b, texts.warning, x + size + 12, y + 3 + (size - 8 * scale) / 2, scale, warn * pulse, 0xFFD9A0, -1);
        }
        text(b, texts.result, w / 2.0, h - bar / 2 - 4, fit(b, texts.result, 1, w * .5), Shot.smooth(.8, 1.6, time), bright(texts.color), 0);
    }

    // --- Sahne

    public void stage(Board b, StageScene scene, Shot shot, double time, double beat, List<double[]> heads) {
        int w = b.width();
        int h = b.height();
        names(b, shot, heads, scene.list(time), 1 - scene.card(time));
        double in = Shot.smooth(.5, 1.3, time);
        double veil = scene.veil(time);
        double scale = fit(b, texts.result, 2, w * .8);
        double wide = b.width(texts.result) * scale;
        double y = 10 - 26 * (1 - in);
        b.fill(w / 2.0 - wide / 2 - 14, y - 5, w / 2.0 + wide / 2 + 14, y + 8 * scale + 5, alpha(.72 * in, PANEL));
        b.fill(w / 2.0 - wide / 2 - 14, y + 8 * scale + 5, w / 2.0 + wide / 2 + 14, y + 8 * scale + 7, alpha(in, texts.color));
        text(b, texts.result, w / 2.0, y, scale, in, WHITE, 0);
        double card = scene.card(time);
        if (card > .01 && !texts.mvp.isEmpty()) {
            card(b, card, beat);
        }
        double list = scene.list(time);
        if (list > .01) {
            prizes(b, list, time);
        }
        if (!texts.dances.isEmpty()) {
            keys(b, in * (1 - Shot.smooth(.94, .97, time / Math.max(1, scene.seconds()))));
        }
        if (veil > 0) {
            b.fill(0, 0, w, h, alpha(veil, 0xFFFAF0));
        } else if (veil < 0) {
            b.fill(0, 0, w, h, alpha(-veil, 0));
        }
    }

    /** Solda, MVP'nin yakın çekiminde. */
    private void card(Board b, double in, double beat) {
        double wide = Math.min(b.width() * .40, 176);
        double x = b.width() * .05 - 40 * (1 - in);
        int lines = texts.reasons.size();
        double high = 66 + texts.mvp.size() * 13 + lines * 11;
        double y = Math.max(40, (b.height() - high) / 2);
        b.fill(x, y, x + wide, y + high, alpha(.80 * in, PANEL));
        b.fill(x, y, x + 3, y + high, alpha(in, GOLD));
        double pulse = 1 + .06 * Math.pow(1 - (beat - Math.floor(beat)), 3);
        b.icon(Atlas.CROWN, x + 12 - 11 * (pulse - 1), y + 8 - 11 * (pulse - 1), 22 * pulse, alpha(in, GOLD));
        text(b, "MVP", x + 40, y + 9, 2, in, GOLD, -1);
        text(b, texts.mvpTitle, x + 40, y + 27, fit(b, texts.mvpTitle, .75, wide - 48), in, GREY, -1);
        double at = y + 40;
        for (Name name : texts.mvp) {
            text(b, name.text, x + 12, at, fit(b, name.text, 1.4, wide - 22), in, bright(name.color), -1);
            at += 13;
        }
        at += 2;
        for (String reason : texts.reasons) {
            b.fill(x + 12, at + 3, x + 15, at + 6, alpha(in, GOLD));
            text(b, reason, x + 20, at, fit(b, reason, 1, wide - 30), in, WHITE, -1);
            at += 11;
        }
        text(b, texts.points, x + wide - 8, y + 9, .75, in, GREY, 1);
        b.icon(Atlas.NOTE, x + 11, at + 2, 9, alpha(in, GREY));
        text(b, texts.song, x + 23, at + 3, fit(b, texts.song, .75, wide - 32), in, GREY, -1);
    }

    /** Sağda sırayla kayarak gelen ödüller. */
    private void prizes(Board b, double in, double time) {
        if (texts.prizes.isEmpty()) {
            return;
        }
        double wide = Math.min(b.width() * .30, 138);
        double x = b.width() - wide - 6;
        double row = Math.min(25, (b.height() - 86.0) / texts.prizes.size());
        double y = Math.max(34, (b.height() - row * texts.prizes.size()) / 2 - 8);
        double titled = fit(b, texts.prizeTitle, .75, wide - 13);
        b.fill(x, y - 14, x + wide, y - 3, alpha(.76 * in, PANEL));
        text(b, texts.prizeTitle, x + 7, y - 8.5 - 4 * titled, titled, in, GREY, -1);
        for (int i = 0; i < texts.prizes.size(); i++) {
            Prize prize = texts.prizes.get(i);
            double one = Shot.smooth(i * .12, i * .12 + .4, in * (1 + texts.prizes.size() * .12));
            if (one <= 0) {
                continue;
            }
            double left = x + 60 * (1 - one);
            double top = y + i * row;
            int color = prize.holders.isEmpty() ? GOLD : prize.holders.getFirst().color;
            b.fill(left, top, left + wide, top + row - 3, alpha(.76 * one, PANEL));
            b.fill(left, top, left + 2, top + row - 3, alpha(one, color));
            double valueScale = 1.2;
            double valueWide = b.width(prize.value) * valueScale;
            text(b, prize.value, left + wide - 6, top + (row - 3 - 8 * valueScale) / 2 + .5, valueScale, one, GOLD, 1);
            double room = wide - valueWide - 18;
            text(b, prize.title, left + 7, top + 3, fit(b, prize.title, .7, room), one, GREY, -1);
            StringBuilder all = new StringBuilder();
            for (Name name : prize.holders) {
                all.append(all.isEmpty() ? "" : ", ").append(name.text);
            }
            text(b, all.toString(), left + 7, top + 11.5, fit(b, all.toString(), 1, room), one, bright(color), -1);
        }
    }

    /** Oyuncuların başının üstündeki ad ve en iyi işleri. */
    private void names(Board b, Shot shot, List<double[]> heads, double stats, double alpha) {
        List<double[]> taken = new ArrayList<>();
        for (int i = 0; i < Math.min(heads.size(), texts.stars.size()); i++) {
            double[] at = shot.project(heads.get(i)[0], heads.get(i)[1], heads.get(i)[2], b.width(), b.height());
            if (at == null) {
                continue;
            }
            Star star = texts.stars.get(i);
            double scale = Math.clamp(8 / at[2], .5, 1);
            double wide = b.width(star.name) * scale;
            boolean more = stats > .3 && !star.stat.isEmpty();
            double y = at[1] - (more ? 19 : 11) * scale;
            wide = Math.max(wide, more ? b.width(star.stat) * scale * .72 : 0);
            double high = (more ? 19 : 11) * scale;
            // Üst üste binen adlar yukarı kayar.
            for (int k = 0; k < taken.size(); k++) {
                double[] t = taken.get(k);
                if (Math.abs(at[0] - t[0]) < (wide + t[2]) / 2 + 4 && y < t[1] + t[3] && y + high > t[1]) {
                    y = t[1] - high - 1;
                    k = -1;
                }
            }
            taken.add(new double[] {at[0], y, wide, high});
            b.fill(at[0] - wide / 2 - 3, y - 2, at[0] + wide / 2 + 3, y + high - 1, alpha(.55 * alpha, PANEL));
            text(b, star.name, at[0], y, scale, alpha, bright(star.color), 0);
            if (more) {
                text(b, star.stat, at[0], y + 10 * scale, scale * .72, stats, WHITE, 0);
            }
        }
    }

    /** Sahnedekine dans tuşları. */
    private void keys(Board b, double in) {
        double y = b.height() - 24;
        double gap = 6;
        double total = -gap;
        double scale = .8;
        for (String dance : texts.dances) {
            total += b.width(dance) * scale + 17 + gap;
        }
        double shrink = Math.min(1, (b.width() - 16) / total);
        double x = b.width() / 2.0 - total * shrink / 2;
        text(b, texts.danceHint, b.width() / 2.0, y - 9, .75, in, GREY, 0);
        for (int i = 0; i < texts.dances.size(); i++) {
            String dance = texts.dances.get(i);
            double wide = (b.width(dance) * scale + 17) * shrink;
            b.fill(x, y, x + wide, y + 13, alpha(.8 * in, PANEL));
            b.fill(x, y, x + 10 * shrink, y + 13, alpha(in, texts.color));
            text(b, String.valueOf(i + 1), x + 5 * shrink, y + 3, scale * shrink, in, WHITE, 0);
            text(b, dance, x + 13 * shrink, y + 3.5, scale * shrink, in, WHITE, -1);
            x += wide + gap * shrink;
        }
    }

    /** Atlama isteği: basılı tutulan tuşun dolması ve oylar. */
    public static void skip(Board b, String text, double held, double y) {
        double scale = .75;
        double wide = b.width(text) * scale;
        double x = b.width() - wide - 8;
        b.fill(x - 4, y - 3, x + wide + 4, y + 9, 0x9012141C);
        if (held > 0) {
            b.fill(x - 4, y + 7, x - 4 + (wide + 8) * held, y + 9, 0xFF000000 | GOLD);
        }
        b.text(text, x, y, scale, 0xFFB9C0CC, -1);
    }
}
