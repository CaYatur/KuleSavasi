package com.cayadev.kulesavasi.client.show;

import com.cayadev.kulesavasi.client.show.Painter.Layer;

/** Düz renkli kutular. Yüzler oyundaki bloklar gibi yönüne göre gölgelenir. */
final class Boxes {
    private Boxes() {
    }

    static int dim(int rgb, double light) {
        int r = (int) Math.clamp((rgb >> 16 & 255) * light, 0, 255);
        int g = (int) Math.clamp((rgb >> 8 & 255) * light, 0, 255);
        int b = (int) Math.clamp((rgb & 255) * light, 0, 255);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    static double lit(double nx, double ny, double nz) {
        return ny * ny * (ny > 0 ? 1 : .5) + nx * nx * .66 + nz * nz * .82;
    }

    /** Eksenlere dik kutu. */
    static void box(Painter p, Layer layer, double x0, double y0, double z0, double x1, double y1, double z1, int rgb) {
        boolean flat = layer == Layer.BRIGHT;
        face(p, layer, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, dim(rgb, 1));
        face(p, layer, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, dim(rgb, flat ? 1 : .5));
        face(p, layer, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, dim(rgb, flat ? 1 : .82));
        face(p, layer, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, dim(rgb, flat ? 1 : .82));
        face(p, layer, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, dim(rgb, flat ? 1 : .66));
        face(p, layer, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, dim(rgb, flat ? 1 : .66));
    }

    static void face(Painter p, Layer layer, double x0, double y0, double z0, double x1, double y1, double z1, double x2, double y2, double z2,
                     double x3, double y3, double z3, int argb) {
        p.quad(layer, x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, .25F, .25F, .75F, .75F, argb);
    }

    private static final int[][] CORNERS = {{-1, -1, 1}, {1, -1, 1}, {1, 1, 1}, {-1, 1, 1}, {-1, -1, -1}, {1, -1, -1}, {1, 1, -1}, {-1, 1, -1}};
    private static final int[][] FACES = {{0, 1, 2, 3}, {5, 4, 7, 6}, {1, 5, 6, 2}, {4, 0, 3, 7}, {3, 2, 6, 7}, {4, 5, 1, 0}};

    /** Havada dönen küp. */
    static void turning(Painter p, double x, double y, double z, double size, double turn, int kind, int rgb) {
        double c = Math.cos(turn);
        double s = Math.sin(turn);
        double c2 = Math.cos(turn * .7 + kind);
        double s2 = Math.sin(turn * .7 + kind);
        double[][] at = new double[8][];
        for (int i = 0; i < 8; i++) {
            double ax = CORNERS[i][0] * size / 2;
            double ay = CORNERS[i][1] * size / 2;
            double az = CORNERS[i][2] * size / 2;
            double bx = ax * c + az * s;
            double bz = az * c - ax * s;
            double by = ay * c2 - bz * s2;
            bz = ay * s2 + bz * c2;
            at[i] = new double[] {x + bx, y + by, z + bz};
        }
        for (int[] f : FACES) {
            double[] a = at[f[0]];
            double[] b = at[f[1]];
            double[] d = at[f[3]];
            double nx = (b[1] - a[1]) * (d[2] - a[2]) - (b[2] - a[2]) * (d[1] - a[1]);
            double ny = (b[2] - a[2]) * (d[0] - a[0]) - (b[0] - a[0]) * (d[2] - a[2]);
            double nz = (b[0] - a[0]) * (d[1] - a[1]) - (b[1] - a[1]) * (d[0] - a[0]);
            double len = Math.sqrt(nx * nx + ny * ny + nz * nz);
            double[] e = at[f[2]];
            face(p, Layer.SOLID, a[0], a[1], a[2], b[0], b[1], b[2], e[0], e[1], e[2], d[0], d[1], d[2], dim(rgb, lit(nx / len, ny / len, nz / len)));
        }
    }
}
