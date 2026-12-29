package com.cayadev.kulesavasi.client.show;

import com.cayadev.kulesavasi.client.show.Painter.Layer;
import java.util.ArrayList;
import java.util.List;

/**
 * Kazananların sahnesi. Yıkılan arenanın üstünde, havada durur; kazananlar güneye (+z) bakar, herkes onları önden izler.
 */
public final class StageScene {
    /** Sahne zemininin arena zemininden yüksekliği. Yapı tavanının üstündedir, hiçbir kuleyle kesişmez. */
    public static final double FLOOR = 92;
    /** Sahneye sığan en çok kişi. */
    public static final int MOST = 24;
    private static final double RISER = 1.05;
    private static final int GOLD = 0xFFC83A;

    /** Bir kazananın sahnedeki yeri; y sahne zemininden yüksekliktir. */
    public record Place(double x, double y, double z, double yaw) {
    }

    private final double seconds;
    private final int team;
    private final int light;
    private final List<Place> places;
    private final double half;
    private final double back;
    private final boolean king;
    private final double detail;
    private final boolean listed;

    /**
     * @param listed sağda ödül listesi var; sahne sola kayar ki kimsenin önünü kapatmasın
     * @param team  kazanan takımın rengi; kazanan yoksa altın
     * @param stars sahnedeki kişi sayısı; ilki MVP'dir
     * @param king  MVP var mı; yoksa ortadaki kürsü kurulmaz
     */
    public StageScene(double seconds, int team, int stars, boolean king, boolean listed, double detail) {
        this.seconds = seconds;
        this.listed = listed;
        this.team = team;
        this.light = tint(team, .55);
        this.king = king && stars > 0;
        this.detail = Math.clamp(detail, .3, 1);
        this.places = place(Math.min(stars, MOST), this.king);
        double wide = 0;
        double deep = 0;
        for (Place place : places) {
            wide = Math.max(wide, Math.abs(place.x));
            deep = Math.min(deep, place.z);
        }
        this.half = Math.max(7.6, wide + 3.1);
        this.back = Math.min(-5.5, deep - 2.6);
    }

    /** MVP ortada kürsüde, ötekiler iki yanına sırayla; sığmayan arka sıraya, basamağın üstüne. */
    private static List<Place> place(int stars, boolean king) {
        List<Place> all = new ArrayList<>();
        int left = stars;
        if (king) {
            all.add(new Place(0, RISER, -.4, 0));
            left--;
        }
        int row = 0;
        while (left > 0) {
            int most = row == 0 ? king ? 6 : 7 : 8;
            int here = Math.min(most, left);
            for (int i = 0; i < here; i++) {
                double side;
                if (row == 0 && king) {
                    // Bir sağa bir sola
                    side = (i / 2 + 1) * 1.75 * (i % 2 == 0 ? 1 : -1) + (i % 2 == 0 ? .35 : -.35);
                } else {
                    side = (i - (here - 1) / 2.0) * 1.75;
                }
                double z = row * -2 + (row == 0 ? .9 - Math.abs(side) * .1 : -.6);
                all.add(new Place(side, row * .55, z, side * 2.2));
            }
            left -= here;
            row++;
        }
        return List.copyOf(all);
    }

    public double seconds() {
        return seconds;
    }

    public List<Place> places() {
        return places;
    }

    private static int tint(int rgb, double white) {
        int r = (int) Shot.mix(rgb >> 16 & 255, 255, white);
        int g = (int) Shot.mix(rgb >> 8 & 255, 255, white);
        int b = (int) Shot.mix(rgb & 255, 255, white);
        return r << 16 | g << 8 | b;
    }

    // --- Kamera ve ekran

    /** Yakın çekimin başı ve sonu, sahne süresine göre oran. */
    static final double CLOSE = .10;
    static final double WIDE = .30;

    public Shot camera(double time) {
        double part = Math.clamp(time / seconds, 0, 1);
        double width = half - 1.5;
        double away = 4.9 + width * .74;
        double drift = Math.sin(time * .21);
        double aside = listed ? .20 * (away + 1.2) : 0;
        if (listed) {
            away += .8;
        }
        Shot front = Shot.look(drift * width * .3 + aside * .75, FLOOR + 2.7 + .35 * Math.sin(time * .17), away - .6 * Math.abs(drift), drift * .6 + aside, FLOOR + 1.95, -1.2, 62);
        Shot start = Shot.look(width * .9, FLOOR + 13, away + 22, 0, FLOOR + 3.5, -2, 66);
        if (part < CLOSE) {
            return Shot.between(start, king ? close(time) : front, Shot.smooth(0, CLOSE, part));
        }
        if (king && part < WIDE + .06) {
            return Shot.between(close(time), front, Shot.smooth(WIDE - .02, WIDE + .06, part));
        }
        Shot end = Shot.look(0, FLOOR + 9, away + 15, 0, FLOOR + 3, -2, 66);
        return Shot.between(front, end, Shot.smooth(.93, 1, part));
    }

    /** MVP'nin çevresinde alçaktan ağır dönüş; ekranın solu kartına kalır. */
    private Shot close(double time) {
        double turn = -.34 + time * .045;
        double x = Math.sin(turn) * 4.7;
        double z = Math.cos(turn) * 4.7 - .4;
        return Shot.look(x, FLOOR + RISER + 1.25, z, -1.3, FLOOR + RISER + 1.18, -.4, 50);
    }

    /** MVP kartının görünme oranı. */
    public double card(double time) {
        double part = time / seconds;
        return king ? Shot.smooth(CLOSE * .7, CLOSE * 1.1, part) * (1 - Shot.smooth(WIDE - .02, WIDE + .01, part)) : 0;
    }

    /** Ödül listesinin görünme oranı. */
    public double list(double time) {
        double part = time / seconds;
        return Shot.smooth(king ? WIDE + .04 : CLOSE, king ? WIDE + .08 : CLOSE + .04, part) * (1 - Shot.smooth(.94, .97, part));
    }

    /** Açılışta beyazdan, kapanışta siyaha geçiş; artı beyaz, eksi siyah. */
    public double veil(double time) {
        return time < .7 ? 1 - Shot.smooth(0, .7, time) : -Shot.smooth(seconds - .5, seconds, time);
    }

    public double[] sky() {
        return new double[] {.05 + (team >> 16 & 255) / 255.0 * .07, .045 + (team >> 8 & 255) / 255.0 * .07, .10 + (team & 255) / 255.0 * .07, 1};
    }

    // --- Çizim

    /** @param beat müziğin başından beri geçen vuruş */
    public void draw(double time, double beat, Shot eye, Painter p) {
        double pulse = Math.pow(1 - (beat - Math.floor(beat)), 2.2);
        floor(p, beat, pulse);
        wall(p, time, beat, pulse);
        frame(p, pulse);
        flags(p, time);
        clouds(p, eye, time);
        speakers(p, pulse);
        confetti(p, eye, time);
        lamps(p, eye, time, beat, pulse);
        fireworks(p, eye, time);
        jets(p, eye, time, beat);
    }

    private void floor(Painter p, double beat, double pulse) {
        double y = FLOOR;
        double front = 3.6;
        Boxes.box(p, Layer.SOLID, -half, y - 1.6, back, half, y - .02, front, 0x1C1D24);
        Boxes.box(p, Layer.SOLID, -half - .5, y - 2, back - .5, half + .5, y - 1.5, front + .5, 0x2B2D36);
        // Zemindeki ışıklı kareler; vuruşla ortadan dışa yayılan halkalar
        int nx = (int) Math.round(half * 2 / 1.5);
        int nz = (int) Math.round((front - back) / 1.5);
        double sx = half * 2 / nx;
        double sz = (front - back) / nz;
        for (int i = 0; i < nx; i++) {
            for (int k = 0; k < nz; k++) {
                double x0 = -half + i * sx;
                double z0 = back + k * sz;
                double cx = x0 + sx / 2;
                double cz = z0 + sz / 2;
                double r = Math.sqrt(cx * cx + cz * cz * 1.4);
                double ring = Math.exp(-Math.pow((r - beat % 2 * 7) / 1.5, 2));
                double check = (i + k & 1) == 0 ? .16 : .09;
                double glow = check + .62 * ring;
                int rgb = Boxes.dim(ring > .5 ? light : team, glow + .04 * pulse);
                Boxes.face(p, Layer.BRIGHT, x0 + .05, y, z0 + sz - .05, x0 + sx - .05, y, z0 + sz - .05, x0 + sx - .05, y, z0 + .05, x0 + .05, y, z0 + .05, rgb);
            }
        }
        // Ön kenarda akan ışık
        int bars = nx * 2;
        for (int i = 0; i < bars; i++) {
            double x0 = -half + i * half * 2 / bars;
            double run = Math.pow(.5 + .5 * Math.sin(i * .55 - beat * Math.PI), 2);
            int rgb = Boxes.dim(run > .6 ? light : team, .3 + .75 * run);
            for (int row = 0; row < 2; row++) {
                double y0 = y - .5 - row * .62;
                Boxes.face(p, Layer.BRIGHT, x0 + .04, y0, front + .01, x0 + half * 2 / bars - .04, y0, front + .01,
                        x0 + half * 2 / bars - .04, y0 + (row == 0 ? .3 : .14), front + .01, x0 + .04, y0 + (row == 0 ? .3 : .14), front + .01, rgb);
            }
        }
        // Arka sıraların basamakları
        double last = 1;
        for (Place place : places) {
            if (place.y > 0 && place.y != RISER && place.z < last - .5) {
                last = place.z;
                Boxes.box(p, Layer.SOLID, -half + 1, y, place.z - 1, half - 1, y + place.y, place.z + 1, 0x2A2C35);
                Boxes.box(p, Layer.BRIGHT, -half + 1, y + place.y - .1, place.z + 1, half - 1, y + place.y - .03, place.z + 1.03, team);
            }
        }
        if (king) {
            Boxes.box(p, Layer.SOLID, -1.5, y, -1.7, 1.5, y + RISER * .5, 1.1, 0x33353F);
            Boxes.box(p, Layer.SOLID, -1.1, y + RISER * .5, -1.4, 1.1, y + RISER, .6, 0x3D404B);
            int gold = Boxes.dim(GOLD, .75 + .3 * pulse);
            Boxes.box(p, Layer.BRIGHT, -1.5, y + RISER * .5 - .1, 1.1, 1.5, y + RISER * .5 - .03, 1.13, gold);
            Boxes.box(p, Layer.BRIGHT, -1.1, y + RISER - .1, .6, 1.1, y + RISER - .03, .63, gold);
            float[] uv = Atlas.cell(Atlas.CROWN);
            p.quad(Layer.SIGN, -.26, y + RISER * .5 + .05, .62, .26, y + RISER * .5 + .05, .62, .26, y + RISER - .13, .62, -.26, y + RISER - .13, .62,
                    uv[0], uv[1], uv[2], uv[3], gold);
        }
    }

    /** Arkadaki ışık duvarı: müziğin vuruşuyla inip kalkan sütunlar ve ortada parlayan taç. */
    private void wall(Painter p, double time, double beat, double pulse) {
        double z = back + .3;
        double low = FLOOR + .8;
        double high = FLOOR + 9.4;
        double wide = half - 1.2;
        Boxes.box(p, Layer.SOLID, -wide - .35, low - .35, z - .5, wide + .35, high + .35, z, 0x14151B);
        int columns = 28;
        int rows = 14;
        double sx = wide * 2 / columns;
        double sy = (high - low) / rows;
        for (int i = 0; i < columns; i++) {
            double middle = Math.abs(i - (columns - 1) / 2.0) / (columns / 2.0);
            double noise = Noise.smooth(17, i * .9, time * 3.1);
            double level = rows * (.16 + .42 * noise + .34 * pulse * (1 - middle * .7) + .1 * Math.sin(beat * Math.PI + i * .5));
            for (int k = 0; k < rows; k++) {
                double on = Math.clamp(level - k, 0, 1);
                double part = k / (double) rows;
                int color = on > .02 ? Boxes.dim(tint(team, part * .75), (.42 + .5 * part) * on + .05) : Boxes.dim(team, .055 + .02 * ((i + k) & 1));
                double x0 = -wide + i * sx;
                double y0 = low + k * sy;
                Boxes.face(p, Layer.BRIGHT, x0 + .05, y0 + .05, z + .01, x0 + sx - .05, y0 + .05, z + .01, x0 + sx - .05, y0 + sy - .05, z + .01, x0 + .05, y0 + sy - .05, z + .01,
                        color);
            }
        }
        double size = 1.55 + .16 * pulse;
        double cy = FLOOR + 6.9;
        float[] ring = Atlas.cell(Atlas.RING);
        p.quad(Layer.GLOW, -size * 1.9, cy - size * 1.9, z + .06, size * 1.9, cy - size * 1.9, z + .06, size * 1.9, cy + size * 1.9, z + .06, -size * 1.9, cy + size * 1.9, z + .06,
                ring[0], ring[1], ring[2], ring[3], 0xFF000000 | light);
        float[] uv = Atlas.cell(king ? Atlas.CROWN : Atlas.STAR);
        p.quad(Layer.SIGN, -size, cy - size, z + .1, size, cy - size, z + .1, size, cy + size, z + .1, -size, cy + size, z + .1, uv[0], uv[1], uv[2], uv[3],
                Boxes.dim(GOLD, .85 + .2 * pulse));
    }

    private static final int STEEL = 0x8A8F99;

    /** Sahnenin iki yanındaki direkler ve üstündeki ışık köprüsü. */
    private void frame(Painter p, double pulse) {
        double top = FLOOR + 10.6;
        for (int side = -1; side <= 1; side += 2) {
            for (double z : new double[] {back + 1.2, 2.6}) {
                truss(p, side * (half + .1), FLOOR - 1.6, z, top);
            }
            beam(p, side * (half + .1), top, back + 1.2, side * (half + .1), 2.6);
        }
        beam(p, -half - .1, top, 2.6, half + .1, 2.6);
        beam(p, -half - .1, top, back + 1.2, half + .1, back + 1.2);
        int rgb = Boxes.dim(team, .6 + .5 * pulse);
        Boxes.box(p, Layer.BRIGHT, -half, top - .34, 2.95, half, top - .26, 3, rgb);
    }

    private static void truss(Painter p, double x, double y0, double z, double y1) {
        double r = .32;
        double w = .07;
        for (int i = 0; i < 4; i++) {
            double cx = x + ((i & 1) == 0 ? -r : r);
            double cz = z + ((i & 2) == 0 ? -r : r);
            Boxes.box(p, Layer.SOLID, cx - w, y0, cz - w, cx + w, y1, cz + w, STEEL);
        }
        int parts = (int) ((y1 - y0) / 1.2);
        for (int i = 0; i <= parts; i++) {
            double y = y0 + (y1 - y0) * i / parts;
            Boxes.box(p, Layer.SOLID, x - r, y - w, z - r - w, x + r, y + w, z - r + w, STEEL);
            Boxes.box(p, Layer.SOLID, x - r, y - w, z + r - w, x + r, y + w, z + r + w, STEEL);
            Boxes.box(p, Layer.SOLID, x - r - w, y - w, z - r, x - r + w, y + w, z + r, STEEL);
            Boxes.box(p, Layer.SOLID, x + r - w, y - w, z - r, x + r + w, y + w, z + r, STEEL);
        }
    }

    private static void beam(Painter p, double x0, double y, double z0, double x1, double z1) {
        double w = .07;
        double r = .3;
        boolean across = Math.abs(x1 - x0) > .1;
        for (int i = 0; i < 4; i++) {
            double dy = (i & 1) == 0 ? -r : r;
            double d = (i & 2) == 0 ? -r : r;
            Boxes.box(p, Layer.SOLID, Math.min(x0, x1) + (across ? 0 : d) - w, y + dy - w, Math.min(z0, z1) + (across ? d : 0) - w,
                    Math.max(x0, x1) + (across ? 0 : d) + w, y + dy + w, Math.max(z0, z1) + (across ? d : 0) + w, STEEL);
        }
        double length = across ? x1 - x0 : z1 - z0;
        int parts = (int) (Math.abs(length) / 1.3);
        for (int i = 1; i < parts; i++) {
            double at = (i + .0) / parts;
            double x = x0 + (x1 - x0) * at;
            double z = z0 + (z1 - z0) * at;
            if (across) {
                Boxes.box(p, Layer.SOLID, x - w, y - r, z - r - w, x + w, y + r, z - r + w, STEEL);
                Boxes.box(p, Layer.SOLID, x - w, y - r, z + r - w, x + w, y + r, z + r + w, STEEL);
            } else {
                Boxes.box(p, Layer.SOLID, x - r - w, y - r, z - w, x - r + w, y + r, z + w, STEEL);
                Boxes.box(p, Layer.SOLID, x + r - w, y - r, z - w, x + r + w, y + r, z + w, STEEL);
            }
        }
    }

    /** Dalgalanan takım bayrakları. */
    private void flags(Painter p, double time) {
        for (int side = -1; side <= 1; side += 2) {
            double x = side * (half - 1.7);
            double z = back + 1.6;
            double top = FLOOR + 10;
            int parts = 12;
            double width = 2.1;
            for (int i = 0; i < parts; i++) {
                double a = i / (double) parts;
                double b = (i + 1) / (double) parts;
                double za = z + Math.sin(time * 2.1 + a * 5 + side) * .32 * a;
                double zb = z + Math.sin(time * 2.1 + b * 5 + side) * .32 * b;
                double slope = Math.cos(time * 2.1 + a * 5 + side);
                double cut = i == parts - 1 ? .5 : 0;
                double ya = top - a * 6.4;
                double yb = top - b * 6.4;
                int rgb = Boxes.dim(i == 1 ? GOLD : team, .74 + .2 * slope);
                Boxes.face(p, Layer.SOLID, x - width / 2 + cut, yb, zb, x + width / 2 - cut, yb, zb, x + width / 2, ya, za, x - width / 2, ya, za, rgb);
            }
            float[] uv = Atlas.cell(Atlas.STAR);
            double y = top - 3.2;
            double at = z + Math.sin(time * 2.1 + 2.5 + side) * .32 * .5 + .12;
            p.quad(Layer.SIGN, x - .7, y - .7, at, x + .7, y - .7, at, x + .7, y + .7, at, x - .7, y + .7, at, uv[0], uv[1], uv[2], uv[3], 0xFFFFFFFF);
        }
    }

    /** Sahnenin altında ağır ağır akan bulut denizi. */
    private void clouds(Painter p, Shot eye, double time) {
        double[] rt = eye.right();
        double[] up = eye.up();
        int many = (int) (56 * detail);
        List<double[]> all = new ArrayList<>();
        for (int i = 0; i < many; i++) {
            double r = 12 + 46 * Math.sqrt(Noise.at(3, i, 1));
            double turn = i * 2.39996 + time * .02;
            double x = Math.cos(turn) * r;
            double z = back - 4 + Math.sin(turn) * r;
            double y = FLOOR - 9 - 7 * Noise.at(3, i, 2) + Math.sin(time * .3 + i) * .5;
            double away = Math.hypot(x - eye.x(), z - eye.z());
            all.add(new double[] {x, y, z, 9 + 7 * Noise.at(3, i, 3), i, away});
        }
        all.sort((a, b) -> Double.compare(b[5], a[5]));
        for (double[] c : all) {
            double fade = Shot.smooth(6, 16, c[5]);
            double light = .20 + .16 * Noise.at(3, (int) c[4], 4);
            int rgb = Boxes.dim(tint(team, .35), light) & 0xFFFFFF;
            NukeScene.billboard(p, Layer.PUFF, c[0], c[1], c[2], rt, up, c[3], 0, 1, 0, (int) (200 * fade) << 24 | rgb, (int) c[4] % 4);
        }
    }

    private void speakers(Painter p, double pulse) {
        for (int side = -1; side <= 1; side += 2) {
            double x = side * (half - 1.1);
            for (int i = 0; i < 3; i++) {
                double y = FLOOR + i * 1.25;
                Boxes.box(p, Layer.SOLID, x - .75, y, 1.5, x + .75, y + 1.2, 2.7, 0x17181D);
                double r = .4 + .05 * pulse;
                Boxes.box(p, Layer.SOLID, x - r, y + .6 - r, 2.7, x + r, y + .6 + r, 2.74 + .06 * pulse, 0x33353D);
                Boxes.box(p, Layer.SOLID, x - .16, y + .44, 2.74, x + .16, y + .76, 2.8 + .1 * pulse, 0x6A6E78);
            }
        }
    }

    private static final int[] PAPER = {0xFFFFFF, GOLD, 0, 0, 0xFFE9A0};

    private void confetti(Painter p, Shot eye, double time) {
        int many = (int) (190 * detail);
        for (int i = 0; i < many; i++) {
            double speed = 1.1 + Noise.at(5, i, 1);
            double height = 13;
            double start = Noise.at(5, i, 2) * 4;
            if (time < start * .3) {
                continue;
            }
            double y = FLOOR + height - (Noise.at(5, i, 3) * height + time * speed) % height;
            double x = (Noise.at(5, i, 4) * 2 - 1) * (half + 1) + Math.sin(time * 1.3 + i) * .4;
            double z = back + 1 + Noise.at(5, i, 5) * (3.4 - back) + Math.cos(time * 1.1 + i) * .3;
            if (Math.abs(x - eye.x()) + Math.abs(y - eye.y()) + Math.abs(z - eye.z()) < 2.6) {
                continue;
            }
            double turn = time * (2 + 3 * Noise.at(5, i, 6)) + i;
            double tip = time * 2.3 + i * 2;
            double s = .07 + .05 * Noise.at(5, i, 7);
            double ax = Math.cos(turn) * s;
            double az = Math.sin(turn) * s;
            double by = Math.cos(tip) * s * 1.5;
            double bx = -Math.sin(turn) * Math.sin(tip) * s * 1.5;
            double bz = Math.cos(turn) * Math.sin(tip) * s * 1.5;
            int rgb = PAPER[i % PAPER.length] == 0 ? i % 2 == 0 ? team : light : PAPER[i % PAPER.length];
            Boxes.face(p, Layer.SOLID, x - ax - bx, y - by, z - az - bz, x + ax - bx, y - by, z + az - bz, x + ax + bx, y + by, z + az + bz, x - ax + bx, y + by, z - az + bz,
                    Boxes.dim(rgb, .75 + .25 * Math.abs(Math.sin(tip))));
        }
    }

    /** Köprüdeki gezer ışıklar ve ışınları. */
    private void lamps(Painter p, Shot eye, double time, double beat, double pulse) {
        double top = FLOOR + 10.1;
        int many = 8;
        for (int i = 0; i < many; i++) {
            boolean rear = i % 2 == 1;
            double x = -half + 1.5 + i * (half * 2 - 3) / (many - 1);
            double z = rear ? back + 1.3 : 2.6;
            double swing = Math.sin(time * .9 + i * 1.7) * .55;
            double lean = Math.cos(time * .7 + i * 2.1) * .28 + (rear ? .28 : -.34);
            double len = Math.sqrt(swing * swing + 1 + lean * lean);
            double dx = swing / len;
            double dy = -1 / len;
            double dz = lean / len;
            Boxes.box(p, Layer.SOLID, x - .28, top - .35, z - .28, x + .28, top + .2, z + .28, 0x22242B);
            int rgb = i % 3 == 0 ? 0xFFF3D0 : i % 3 == 1 ? team : light;
            double reach = 10.2 / -dy;
            ray(p, eye, x, top - .3, z, dx, dy, dz, reach, .22, 2.1, rgb, .20 + .12 * pulse);
            // Zemindeki ışık dairesi
            double fx = x + dx * reach;
            double fz = z + dz * reach;
            float[] uv = Atlas.cell(Atlas.GLOW);
            double r = 2.2;
            p.quad(Layer.GLOW, fx - r, FLOOR + .03, fz + r, fx + r, FLOOR + .03, fz + r, fx + r, FLOOR + .03, fz - r, fx - r, FLOOR + .03, fz - r,
                    uv[0], uv[1], uv[2], uv[3], (int) (150 + 60 * pulse) << 24 | rgb);
            double[] rt = eye.right();
            double[] up = eye.up();
            NukeScene.billboard(p, Layer.GLOW, x, top - .35, z, rt, up, .8 + .3 * pulse, 0, 1, 0, 0xE0000000 | tint(rgb, .6), Atlas.GLOW);
        }
        // Gökyüzünü tarayan iki uzun ışın
        for (int side = -1; side <= 1; side += 2) {
            double swing = side * (.25 + .3 * Math.sin(time * .5 + side));
            double len = Math.sqrt(swing * swing + 1.16);
            ray(p, eye, side * (half + 1.5), FLOOR, back - 2, swing / len, 1 / len, -.4 / len, 46, .5, 4.5, tint(team, .3), .30);
        }
    }

    private static void ray(Painter p, Shot eye, double x, double y, double z, double dx, double dy, double dz, double length, double r0, double r1, int rgb, double alpha) {
        double vx = eye.x() - x;
        double vy = eye.y() - y;
        double vz = eye.z() - z;
        double sx = dy * vz - dz * vy;
        double sy = dz * vx - dx * vz;
        double sz = dx * vy - dy * vx;
        double len = Math.max(1e-6, Math.sqrt(sx * sx + sy * sy + sz * sz));
        sx /= len;
        sy /= len;
        sz /= len;
        double ex = x + dx * length;
        double ey = y + dy * length;
        double ez = z + dz * length;
        float[] uv = Atlas.cell(Atlas.BEAM);
        p.quad(Layer.GLOW, x - sx * r0, y - sy * r0, z - sz * r0, x + sx * r0, y + sy * r0, z + sz * r0, ex + sx * r1, ey + sy * r1, ez + sz * r1,
                ex - sx * r1, ey - sy * r1, ez - sz * r1, uv[0], uv[1], uv[2], uv[3], (int) (255 * Math.clamp(alpha, 0, 1)) << 24 | rgb);
    }

    /** Sahnenin arkasında açılan havai fişekler. */
    private void fireworks(Painter p, Shot eye, double time) {
        double[] rt = eye.right();
        double[] up = eye.up();
        double every = 1.35;
        int now = (int) (time / every);
        for (int n = Math.max(0, now - 1); n <= now; n++) {
            double t = time - n * every;
            double cx = (Noise.at(9, n, 1) * 2 - 1) * (half + 22);
            double cy = FLOOR + 12 + Noise.at(9, n, 2) * 15;
            double cz = back - 24 - Noise.at(9, n, 3) * 14;
            double life = 1 - Shot.smooth(.9, 2.4, t);
            if (life <= 0) {
                continue;
            }
            int rgb = n % 3 == 0 ? GOLD : n % 3 == 1 ? team : light;
            double r = 8.5 * (1 - Math.exp(-t * 2.4));
            int many = (int) (64 * Math.max(.5, detail));
            for (int i = 0; i < many; i++) {
                double y = 1 - 2 * (i + .5) / many;
                double turn = i * 2.39996;
                double flat = Math.sqrt(1 - y * y);
                for (int k = 0; k < 2; k++) {
                    double q = r * (1 - k * .13);
                    NukeScene.billboard(p, Layer.GLOW, cx + Math.cos(turn) * flat * q, cy + y * q - 1.2 * t * t, cz + Math.sin(turn) * flat * q, rt, up,
                            (.62 - k * .2) * (.5 + .5 * life), 0, 1, 0, (int) (235 * life * (1 - k * .5)) << 24 | tint(rgb, .25), Atlas.GLOW);
                }
            }
            if (t < .5) {
                NukeScene.billboard(p, Layer.GLOW, cx, cy, cz, rt, up, 9 * (1 - t), 0, 1, 0, (int) (190 * (1 - t * 2)) << 24 | tint(rgb, .5), Atlas.GLOW);
            }
        }
    }

    /** Sekiz vuruşta bir ön köşelerden fışkıran alevler. */
    private void jets(Painter p, Shot eye, double time, double beat) {
        double phrase = (beat % 8 + 8) % 8;
        if (phrase > 2.4) {
            return;
        }
        double[] rt = eye.right();
        double[] up = eye.up();
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < 16; i++) {
                double age = i / 16.0;
                double born = phrase - age * .7;
                double life = born < 0 ? 0 : 1 - Shot.smooth(1, 1.5, born);
                if (life <= 0) {
                    continue;
                }
                double y = FLOOR + .2 + age * 5.4;
                double wobble = Math.sin(time * 17 + i * 1.3) * .16 * age;
                double heat = 1 - age;
                int g = (int) Shot.mix(110, 235, heat);
                int b = (int) Shot.mix(30, 170, heat);
                double turn = time * 2 + i;
                NukeScene.billboard(p, Layer.PUFF, side * (half - 2.7) + wobble, y, back + 1.6, rt, up, .34 + age * .85, turn, Math.cos(turn), Math.sin(turn),
                        (int) (235 * life * (1 - age * .8)) << 24 | 0xFF0000 | g << 8 | b, 4 + i % 4);
            }
            // Fıskiyenin ağzı
            Boxes.box(p, Layer.SOLID, side * (half - 2.7) - .25, FLOOR, back + 1.35, side * (half - 2.7) + .25, FLOOR + .25, back + 1.85, 0x3A3D46);
        }
    }
}
