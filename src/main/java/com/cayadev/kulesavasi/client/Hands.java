package com.cayadev.kulesavasi.client;

import java.util.HashMap;
import java.util.Map;

/**
 * Silahı tutan eller. Oyuncunun kendi kaplamasından boyanır: avuç ve parmaklar kolun el ucundaki noktaları,
 * ön kol kolun kalanını kullanır. Ölçüler silah modeliyle aynı birimdedir (2,5 cm).
 */
final class Hands {
    enum Shape {
        /** Kabzayı tutan el: avuç sağda ve arkada, parmaklar önden sola sarar, işaret parmağı tetikte. */
        GRIP(new float[] {1.0F, -.7F, 2.0F}),
        /** Tabancada öteki eli saran el. */
        WRAP(new float[] {-1.35F, -1.1F, 1.7F}),
        /** El kundağını veya şarjörü alttan tutan el. */
        CUP(new float[] {-.55F, -1.0F, 1.7F}),
        /** Kurma kolunu veya sürgüyü çeken yumruk. */
        PINCH(new float[] {0F, -.9F, 1.9F});

        final float[] wrist;

        Shape(float[] wrist) {
            this.wrist = wrist;
        }
    }

    private static final Map<String, float[]> CACHE = new HashMap<>();
    private static final float DEPTH = 9.4F;

    private Hands() {
    }

    /** x0 y0 z0 x1 y1 z1, sonra doku: 0 avuç, 1..4 parmak sırası. */
    private static float[][] boxes(Shape shape) {
        return switch (shape) {
            case GRIP -> new float[][] {
                    {-.55F, -1.7F, .85F, 1.45F, 1.9F, 2.0F, 0},
                    {.62F, -1.7F, -.9F, 1.5F, 1.75F, 1.1F, 0},
                    {-1.0F, .55F, -1.75F, 1.45F, 1.4F, -.85F, 1}, {-1.42F, .55F, -1.62F, -.62F, 1.4F, .1F, 1},
                    {-1.0F, -.4F, -1.72F, 1.45F, .45F, -.82F, 2}, {-1.42F, -.4F, -1.6F, -.62F, .45F, .15F, 2},
                    {-1.0F, -1.35F, -1.6F, 1.45F, -.5F, -.7F, 3}, {-1.38F, -1.35F, -1.5F, -.62F, -.5F, .1F, 3},
                    {.62F, 1.5F, -2.7F, 1.42F, 2.3F, -.5F, 4}, {-.05F, 1.5F, -3.1F, 1.35F, 2.25F, -2.4F, 4},
                    {-1.5F, 1.35F, -1.5F, -.62F, 2.2F, 1.0F, 1}, {-1.35F, 1.3F, .7F, -.3F, 2.15F, 1.9F, 0}};
            case WRAP -> new float[][] {
                    {-2.0F, -2.0F, -.7F, -1.2F, 1.5F, 1.9F, 0},
                    {-1.9F, .1F, -2.55F, 1.7F, .95F, -1.7F, 1}, {1.35F, .1F, -2.4F, 2.1F, .95F, -.9F, 1},
                    {-1.9F, -.85F, -2.5F, 1.7F, 0F, -1.65F, 2}, {1.35F, -.85F, -2.35F, 2.1F, 0F, -.9F, 2},
                    {-1.85F, -1.8F, -2.35F, 1.6F, -.95F, -1.5F, 3}, {1.35F, -1.8F, -2.2F, 2.05F, -.95F, -.8F, 3},
                    {-2.0F, -1.95F, -2.45F, -1.2F, 1.0F, -.7F, 0},
                    {-1.75F, 1.25F, -2.9F, -.9F, 2.05F, .6F, 4}};
            case CUP -> new float[][] {
                    {-1.6F, -1.25F, -1.75F, 1.45F, -.1F, 1.75F, 0},
                    {.98F, -.85F, -1.75F, 1.75F, 1.35F, -.95F, 1}, {.98F, -.85F, -.85F, 1.78F, 1.5F, -.05F, 2},
                    {.98F, -.85F, .05F, 1.78F, 1.45F, .85F, 3}, {.98F, -.85F, .95F, 1.72F, 1.2F, 1.72F, 4},
                    {-1.85F, -.9F, -.5F, -1.02F, .6F, 1.4F, 0}, {-1.8F, .1F, -2.1F, -1.0F, 1.0F, .5F, 1}};
            case PINCH -> new float[][] {
                    {-1.0F, -1.6F, .5F, 1.0F, 1.5F, 1.9F, 0},
                    {-1.0F, .75F, -.75F, 1.05F, 1.55F, .65F, 1}, {-1.0F, -.1F, -.8F, 1.05F, .68F, .65F, 2},
                    {-1.0F, -.92F, -.75F, 1.05F, -.16F, .65F, 3}, {-1.0F, -1.7F, -.65F, 1.0F, -.98F, .65F, 4},
                    {-.6F, 1.45F, -.9F, .35F, 2.2F, 1.3F, 1}};
        };
    }

    /** Elin dörtgenleri, elin kendi ekseninde. */
    static float[] hand(Shape shape, boolean leftArm, boolean slim, boolean sleeve) {
        return CACHE.computeIfAbsent(shape + "/" + leftArm + slim + sleeve, key -> {
            float[][] boxes = boxes(shape);
            float grow = sleeve ? .14F : 0F;
            Quads quads = new Quads();
            float ou = leftArm ? (sleeve ? 48 : 32) : 40;
            float ov = leftArm ? 48 : sleeve ? 32 : 16;
            int wide = slim ? 3 : 4;
            for (float[] box : boxes) {
                int kind = (int) box[6];
                if (sleeve && kind != 0) {
                    continue;
                }
                // Avuç: kolun el ucundaki yüz. Parmak: kolun ön yüzünün son iki sırası, her parmak kendi sütunundan.
                float u = kind == 0 ? ou + 4 + wide : ou + 4 + Math.min(wide - 1, kind - 1);
                float v = kind == 0 ? ov : ov + 13.5F;
                float du = kind == 0 ? wide : 1;
                float dv = kind == 0 ? 4 : 2;
                quads.box(box[0] - grow, box[1] - grow, box[2] - grow, box[3] + grow, box[4] + grow, box[5] + grow,
                        (u + .02F) / 64, (v + .02F) / 64, (u + du - .02F) / 64, (v + dv - .02F) / 64);
            }
            return quads.done();
        });
    }

    /** Bilekten dirseğe uzanan ön kol. Noktalar ve ölçüler aynı uzaydadır. */
    static float[] arm(float[] wrist, float[] elbow, float half, boolean leftArm, boolean slim, boolean sleeve) {
        float[] back = unit(new float[] {elbow[0] - wrist[0], elbow[1] - wrist[1], elbow[2] - wrist[2]});
        float[] right = unit(cross(new float[] {0, 1, 0}, back));
        float[] up = cross(back, right);
        float length = (float) Math.sqrt(sq(elbow[0] - wrist[0]) + sq(elbow[1] - wrist[1]) + sq(elbow[2] - wrist[2]));
        Mat at = Mat.axes(right, up, back, wrist);
        float w = (slim ? .8F : 1F) * half * (sleeve ? 1.09F : 1F);
        float h = half * (sleeve ? 1.09F : 1F);
        float ou = leftArm ? (sleeve ? 48 : 32) : 40;
        float ov = (leftArm ? 48 : sleeve ? 32 : 16) + 4;
        int wide = slim ? 3 : 4;
        Quads quads = new Quads();
        float v0 = ov / 64;
        float v1 = (ov + DEPTH) / 64;
        float z0 = -half * .15F;
        // Yan yüzler: dış, ön, iç, arka. Dokunun alt ucu bilekte.
        float[][] ring = {{w, -h}, {w, h}, {-w, h}, {-w, -h}};
        float[] us = {ou, ou + 4, ou + 4 + wide, ou + 8 + wide, ou + 8 + 2 * wide};
        for (int i = 0; i < 4; i++) {
            float[] p = ring[i];
            float[] q = ring[(i + 1) % 4];
            float nx = (p[0] + q[0]) / 2;
            float ny = (p[1] + q[1]) / 2;
            float len = (float) Math.sqrt(nx * nx + ny * ny);
            quads.quad(at, new float[] {p[0], p[1], z0, p[0], p[1], length, q[0], q[1], length, q[0], q[1], z0}, nx / len, ny / len, 0,
                    us[i] / 64, v0, us[i + 1] / 64, v1);
        }
        quads.quad(at, new float[] {-w, -h, z0, -w, h, z0, w, h, z0, w, -h, z0}, 0, 0, -1,
                (ou + 4 + wide) / 64, (ov - 4) / 64, (ou + 4 + 2 * wide) / 64, ov / 64);
        return quads.done();
    }

    private static float sq(float v) {
        return v * v;
    }

    private static float[] cross(float[] p, float[] q) {
        return new float[] {p[1] * q[2] - p[2] * q[1], p[2] * q[0] - p[0] * q[2], p[0] * q[1] - p[1] * q[0]};
    }

    private static float[] unit(float[] v) {
        float n = (float) Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
        return n < 1e-5F ? new float[] {1, 0, 0} : new float[] {v[0] / n, v[1] / n, v[2] / n};
    }

    /** Dörtgen toplayıcı; biçim {@link GunModels#STRIDE} ile aynı. */
    static final class Quads {
        private float[] data = new float[GunModels.STRIDE * 24];
        private int size;

        void quad(Mat m, float[] p, float nx, float ny, float nz, float u0, float v0, float u1, float v1) {
            if (size + GunModels.STRIDE > data.length) {
                data = java.util.Arrays.copyOf(data, data.length * 2);
            }
            for (int i = 0; i < 4; i++) {
                float x = p[i * 3];
                float y = p[i * 3 + 1];
                float z = p[i * 3 + 2];
                data[size++] = m.px(x, y, z);
                data[size++] = m.py(x, y, z);
                data[size++] = m.pz(x, y, z);
            }
            data[size++] = m.nx(nx, ny, nz);
            data[size++] = m.ny(nx, ny, nz);
            data[size++] = m.nz(nx, ny, nz);
            data[size++] = u0;
            data[size++] = v0;
            data[size++] = u1;
            data[size++] = v1;
        }

        void box(float x0, float y0, float z0, float x1, float y1, float z1, float u0, float v0, float u1, float v1) {
            quad(Mat.ID, new float[] {x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0}, 0, 0, -1, u0, v0, u1, v1);
            quad(Mat.ID, new float[] {x1, y0, z1, x1, y1, z1, x0, y1, z1, x0, y0, z1}, 0, 0, 1, u0, v0, u1, v1);
            quad(Mat.ID, new float[] {x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0}, 0, 1, 0, u0, v0, u1, v1);
            quad(Mat.ID, new float[] {x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1}, 0, -1, 0, u0, v0, u1, v1);
            quad(Mat.ID, new float[] {x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1}, 1, 0, 0, u0, v0, u1, v1);
            quad(Mat.ID, new float[] {x0, y0, z1, x0, y1, z1, x0, y1, z0, x0, y0, z0}, -1, 0, 0, u0, v0, u1, v1);
        }

        float[] done() {
            return java.util.Arrays.copyOf(data, size);
        }
    }
}
