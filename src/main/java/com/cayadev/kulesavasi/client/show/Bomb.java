package com.cayadev.kulesavasi.client.show;

import com.cayadev.kulesavasi.client.show.Painter.Layer;

/** Bombanın modeli: tombul gövde, sarı şeritler, dört kanat ve kuyruk halkası. */
final class Bomb {
    private static final int SIDES = 12;
    /** Aşağıdan yukarı kesitler: yükseklik, yarıçap, renk. */
    private static final double[][] BODY = {
            {-8.2, .0, 0x7E2420}, {-8.0, .9, 0xB53A30}, {-7.4, 1.7, 0xB53A30}, {-6.4, 2.5, 0xB53A30}, {-5.6, 2.9, 0xE8C22A}, {-5.0, 3.1, 0x4B5A45},
            {-3.0, 3.35, 0x55664E}, {-1.0, 3.35, 0x55664E}, {-.9, 3.42, 0xE8C22A}, {-.2, 3.42, 0xE8C22A}, {-.1, 3.35, 0x55664E}, {1.6, 3.1, 0x4B5A45},
            {3.6, 2.3, 0x46543F}, {5.4, 1.45, 0x3D4A38}, {6.6, 1.2, 0x333E30}, {8.6, 1.2, 0x333E30}, {8.7, .0, 0x20261E}};

    private Bomb() {
    }

    private static double[] place(double x, double y, double z, double height, double sway) {
        // Hafif yalpa
        double c = Math.cos(sway);
        double s = Math.sin(sway);
        return new double[] {x * c - y * s, height + x * s + y * c, z};
    }

    static void draw(Painter paint, double height, double spin, double sway) {
        for (int i = 0; i + 1 < BODY.length; i++) {
            double[] low = BODY[i];
            double[] high = BODY[i + 1];
            double slope = (low[1] - high[1]) / Math.max(.05, high[0] - low[0]);
            for (int k = 0; k < SIDES; k++) {
                double a = spin + k * Math.PI * 2 / SIDES;
                double b = spin + (k + 1) * Math.PI * 2 / SIDES;
                double m = (a + b) / 2;
                double len = Math.sqrt(1 + slope * slope);
                double light = light(Math.cos(m) / len, slope / len, Math.sin(m) / len);
                int color = Boxes.dim((int) low[2], light);
                side(paint, a, b, low[0], low[1], high[0], high[1], height, sway, color);
            }
        }
        // Perçinli iki halka
        for (double y : new double[] {-3, 1.5}) {
            for (int k = 0; k < SIDES; k++) {
                double a = spin + (k + .5) * Math.PI * 2 / SIDES;
                double r = y < 0 ? 3.36 : 3.14;
                double[] at = place(Math.cos(a) * r, y, Math.sin(a) * r, height, sway);
                Boxes.box(paint, Layer.SOLID, at[0] - .11, at[1] - .11, at[2] - .11, at[0] + .11, at[1] + .11, at[2] + .11, 0x2C352A);
            }
        }
        // Kanatlar
        for (int k = 0; k < 4; k++) {
            double a = spin + k * Math.PI / 2;
            double cx = Math.cos(a);
            double cz = Math.sin(a);
            double w = .16;
            double[][] f = {{1.1, 4.2}, {3.9, 6.2}, {3.9, 9.4}, {1.1, 9.4}};
            for (int s = -1; s <= 1; s += 2) {
                double[][] v = new double[4][];
                for (int i = 0; i < 4; i++) {
                    v[i] = place(cx * f[i][0] - cz * w * s, f[i][1], cz * f[i][0] + cx * w * s, height, sway);
                }
                quad(paint, s > 0 ? new double[][] {v[3], v[2], v[1], v[0]} : v, Boxes.dim(0x8E2A24, light(-cz * s, 0, cx * s)));
            }
            double[][] edge = {place(cx * 3.9 - cz * -w, 6.2, cz * 3.9 + cx * -w, height, sway), place(cx * 3.9 - cz * w, 6.2, cz * 3.9 + cx * w, height, sway),
                    place(cx * 3.9 - cz * w, 9.4, cz * 3.9 + cx * w, height, sway), place(cx * 3.9 - cz * -w, 9.4, cz * 3.9 + cx * -w, height, sway)};
            quad(paint, edge, Boxes.dim(0xC24A3C, light(cx, 0, cz)));
        }
        // Kuyruk halkası, içi ve dışı
        for (int k = 0; k < SIDES; k++) {
            double a = spin + k * Math.PI * 2 / SIDES;
            double b = spin + (k + 1) * Math.PI * 2 / SIDES;
            double m = (a + b) / 2;
            side(paint, a, b, 7.6, 4, 9.4, 4, height, sway, Boxes.dim(0x55664E, light(Math.cos(m), 0, Math.sin(m))));
            side(paint, b, a, 7.6, 3.75, 9.4, 3.75, height, sway, Boxes.dim(0x55664E, .4));
            double[][] rim = {place(Math.cos(a) * 3.75, 9.4, Math.sin(a) * 3.75, height, sway), place(Math.cos(a) * 4, 9.4, Math.sin(a) * 4, height, sway),
                    place(Math.cos(b) * 4, 9.4, Math.sin(b) * 4, height, sway), place(Math.cos(b) * 3.75, 9.4, Math.sin(b) * 3.75, height, sway)};
            quad(paint, rim, Boxes.dim(0xE8C22A, 1));
        }
        // Gövdenin iki yanında radyasyon işareti
        for (int k = 0; k < 3; k++) {
            double a = spin + (k * 4 + .5) * Math.PI * 2 / SIDES;
            double half = .84;
            double r = 3.45;
            double tx = -Math.sin(a) * half;
            double tz = Math.cos(a) * half;
            double mx = Math.cos(a) * r;
            double mz = Math.sin(a) * r;
            float[] uv = Atlas.cell(Atlas.TREFOIL);
            double[][] v = {place(mx + tx, -2.9, mz + tz, height, sway), place(mx - tx, -2.9, mz - tz, height, sway),
                    place(mx - tx, -1.22, mz - tz, height, sway), place(mx + tx, -1.22, mz + tz, height, sway)};
            paint.quad(Layer.SIGN, v[0][0], v[0][1], v[0][2], v[1][0], v[1][1], v[1][2], v[2][0], v[2][1], v[2][2], v[3][0], v[3][1], v[3][2],
                    uv[0], uv[1], uv[2], uv[3], 0xFFFFFFFF);
        }
    }

    private static double light(double nx, double ny, double nz) {
        double sun = nx * .45 + ny * .75 + nz * .48;
        return .52 + .52 * Math.max(0, sun) + .1 * Math.max(0, -ny);
    }

    private static void side(Painter paint, double a, double b, double y0, double r0, double y1, double r1, double height, double sway, int color) {
        quad(paint, new double[][] {place(Math.cos(b) * r0, y0, Math.sin(b) * r0, height, sway), place(Math.cos(a) * r0, y0, Math.sin(a) * r0, height, sway),
                place(Math.cos(a) * r1, y1, Math.sin(a) * r1, height, sway), place(Math.cos(b) * r1, y1, Math.sin(b) * r1, height, sway)}, color);
    }

    private static void quad(Painter paint, double[][] v, int color) {
        Boxes.face(paint, Layer.SOLID, v[0][0], v[0][1], v[0][2], v[1][0], v[1][1], v[1][2], v[2][0], v[2][1], v[2][2], v[3][0], v[3][1], v[3][2], color);
    }
}
