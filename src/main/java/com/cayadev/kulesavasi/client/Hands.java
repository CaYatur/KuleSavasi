package com.cayadev.kulesavasi.client;

import java.util.HashMap;
import java.util.Map;

/**
 * Silahı tutan eller. Oyuncunun kendi kaplamasından boyanır: avuç ve boğum boğum parmaklar kolun el ucundaki yüzü,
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

    private static final Map<String, float[][]> CACHE = new HashMap<>();
    private static final float DEPTH = 10F;
    /** Bileğin dirseğe göre inceliği. */
    private static final float WRIST = .74F;

    private Hands() {
    }

    /** Elin gövdesi: x0 y0 z0 x1 y1 z1. */
    private static float[][] palm(Shape shape) {
        return switch (shape) {
            case GRIP -> new float[][] {{.58F, -1.32F, -.80F, 1.26F, 1.42F, 1.05F}, {-.40F, -1.32F, .84F, 1.14F, 1.50F, 1.56F}};
            case WRAP -> new float[][] {{-2.02F, -1.72F, -1.45F, -1.36F, 1.14F, 1.15F}, {-1.90F, -1.60F, .95F, -1.0F, .95F, 1.60F}};
            case CUP -> new float[][] {{-1.22F, -.86F, -1.42F, 1.02F, -.12F, 1.42F}};
            case PINCH -> new float[][] {{-.86F, -1.46F, .48F, .92F, 1.40F, 1.30F}};
        };
    }

    /** Parmaklar: eklem noktaları sırayla. İlk dördü yan yana parmaklar, sonuncusu başparmaktır. */
    private static float[][] fingers(Shape shape) {
        return switch (shape) {
            case GRIP -> new float[][] {
                    {1.00F, 1.42F, -.55F, 1.02F, 1.74F, -1.75F, .62F, 1.84F, -2.50F, -.05F, 1.84F, -2.62F},
                    {.94F, .72F, -.62F, .72F, .72F, -1.20F, -.60F, .72F, -1.24F, -1.02F, .72F, -.62F, -1.0F, .72F, .06F},
                    {.94F, -.02F, -.62F, .72F, -.02F, -1.17F, -.60F, -.02F, -1.21F, -1.02F, -.02F, -.60F, -.99F, -.02F, .10F},
                    {.92F, -.75F, -.60F, .70F, -.75F, -1.12F, -.56F, -.75F, -1.16F, -.98F, -.75F, -.58F, -.95F, -.75F, .02F},
                    {.0F, 1.18F, 1.22F, -.86F, 1.52F, .70F, -1.02F, 1.56F, -.25F, -.98F, 1.50F, -.95F}};
            case WRAP -> new float[][] {
                    {-1.70F, .78F, -1.25F, -1.25F, .78F, -1.92F, .85F, .78F, -1.94F, 1.56F, .78F, -1.36F, 1.60F, .78F, -.80F},
                    {-1.70F, .04F, -1.25F, -1.25F, .04F, -1.90F, .85F, .04F, -1.92F, 1.56F, .04F, -1.32F, 1.60F, .04F, -.72F},
                    {-1.70F, -.70F, -1.25F, -1.25F, -.70F, -1.86F, .82F, -.70F, -1.88F, 1.52F, -.70F, -1.28F, 1.56F, -.70F, -.72F},
                    {-1.68F, -1.42F, -1.20F, -1.22F, -1.42F, -1.78F, .74F, -1.42F, -1.80F, 1.42F, -1.42F, -1.24F, 1.44F, -1.42F, -.78F},
                    {-1.62F, .85F, .95F, -1.66F, 1.42F, .20F, -1.50F, 1.60F, -.90F, -1.40F, 1.62F, -1.75F}};
            case CUP -> new float[][] {
                    {.55F, -.50F, -1.08F, 1.20F, -.22F, -1.08F, 1.36F, .52F, -1.08F, 1.22F, 1.10F, -1.08F},
                    {.55F, -.50F, -.35F, 1.22F, -.22F, -.35F, 1.38F, .60F, -.35F, 1.24F, 1.24F, -.35F},
                    {.55F, -.50F, .38F, 1.20F, -.22F, .38F, 1.36F, .56F, .38F, 1.22F, 1.16F, .38F},
                    {.55F, -.50F, 1.10F, 1.16F, -.24F, 1.10F, 1.30F, .42F, 1.10F, 1.18F, .92F, 1.10F},
                    {-.95F, -.48F, .85F, -1.38F, .06F, .35F, -1.40F, .62F, -.55F, -1.30F, .78F, -1.25F}};
            case PINCH -> new float[][] {
                    {.60F, 1.02F, .90F, .74F, 1.02F, -.25F, -.45F, 1.02F, -.46F, -.62F, 1.02F, .30F},
                    {.60F, .30F, .90F, .76F, .30F, -.30F, -.45F, .30F, -.50F, -.62F, .30F, .30F},
                    {.60F, -.42F, .90F, .74F, -.42F, -.26F, -.45F, -.42F, -.46F, -.62F, -.42F, .30F},
                    {.60F, -1.12F, .90F, .70F, -1.12F, -.18F, -.40F, -1.12F, -.38F, -.58F, -1.12F, .30F},
                    {-.55F, 1.10F, 1.0F, -.82F, 1.36F, .20F, -.20F, 1.50F, -.42F, .25F, 1.48F, -.50F}};
        };
    }

    /**
     * Elin dörtgenleri, elin kendi ekseninde: [0] gövde ve tek parmaklar, [1] aralarındaki biraz koyu çizilen parmaklar.
     *
     * <p>Rengin tamamı kaplamanın el ucundaki yüzünden gelir. Kolun ön yüzü kullanılmaz: oradaki kol ağzı ve şeritler
     * parmaklara çizgi olarak taşıyordu.
     */
    static float[][] hand(Shape shape, boolean leftArm, boolean slim, boolean sleeve) {
        return CACHE.computeIfAbsent(shape + "/" + leftArm + slim + sleeve, key -> {
            float grow = sleeve ? .10F : 0F;
            Quads main = new Quads();
            Quads dim = new Quads();
            int wide = slim ? 3 : 4;
            float u = (leftArm ? (sleeve ? 48 : 32) : 40) + 4 + wide;
            float v = leftArm ? 48 : sleeve ? 32 : 16;
            for (float[] box : palm(shape)) {
                main.box(Mat.ID, box[0] - grow, box[1] - grow, box[2] - grow, box[3] + grow, box[4] + grow, box[5] + grow,
                        (u + .02F) / 64, (v + .02F) / 64, (u + wide - .02F) / 64, (v + 3.98F) / 64);
            }
            float[][] fingers = fingers(shape);
            boolean across = shape == Shape.CUP;
            for (int i = 0; i < fingers.length; i++) {
                float[] line = fingers[i];
                boolean thumb = i == fingers.length - 1;
                int joints = line.length / 3;
                for (int k = 0; k + 1 < joints; k++) {
                    float[] from = {line[k * 3], line[k * 3 + 1], line[k * 3 + 2]};
                    float[] to = {line[k * 3 + 3], line[k * 3 + 4], line[k * 3 + 5]};
                    float[] back = unit(new float[] {from[0] - to[0], from[1] - to[1], from[2] - to[2]});
                    float[] right = unit(cross(across && !thumb ? new float[] {0, 0, 1} : new float[] {0, 1, 0}, back));
                    Mat at = Mat.axes(right, cross(back, right), back, from);
                    float length = (float) Math.sqrt(sq(to[0] - from[0]) + sq(to[1] - from[1]) + sq(to[2] - from[2]));
                    // Uca doğru incelir; eklemde boşluk kalmasın diye parçalar birbirine biraz girer.
                    float thin = .345F - .012F * k + (thumb ? .02F : 0) + grow;
                    float wideHalf = .362F - .014F * k + grow;
                    float over = k + 2 == joints ? .06F + grow : thin * .55F;
                    // Her boğum el ucunun tek noktasından boyanır.
                    float pu = u + (thumb ? wide - 1 : Math.min(wide - 1, i));
                    float pv = v + Math.min(3, k);
                    // Boğumların iç kapakları çizilmez; yüzeye çıkıp karanlık çizik gibi görünüyorlardı.
                    (i % 2 == 0 ? main : dim).tube(at, thin, wideHalf, thin * .4F, -length - over, k == 0, k + 2 == joints,
                            (pu + .1F) / 64, (pv + .1F) / 64, (pu + .9F) / 64, (pv + .9F) / 64);
                }
            }
            return new float[][] {main.done(), dim.done()};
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
        float z0 = -half * (sleeve ? .26F : .15F);
        // Yan yüzler: dış, ön, iç, arka. Dokunun alt ucu bilekte.
        float[][] ring = {{w, -h}, {w, h}, {-w, h}, {-w, -h}};
        float[] us = {ou, ou + 4, ou + 4 + wide, ou + 8 + wide, ou + 8 + 2 * wide};
        for (int i = 0; i < 4; i++) {
            float[] p = ring[i];
            float[] q = ring[(i + 1) % 4];
            float nx = (p[0] + q[0]) / 2;
            float ny = (p[1] + q[1]) / 2;
            float len = (float) Math.sqrt(nx * nx + ny * ny);
            quads.quad(at, new float[] {p[0] * WRIST, p[1] * WRIST, z0, p[0], p[1], length, q[0], q[1], length, q[0] * WRIST, q[1] * WRIST, z0}, nx / len, ny / len, 0,
                    us[i] / 64, v0, us[i + 1] / 64, v1);
        }
        quads.quad(at, new float[] {-w * WRIST, -h * WRIST, z0, -w * WRIST, h * WRIST, z0, w * WRIST, h * WRIST, z0, w * WRIST, -h * WRIST, z0}, 0, 0, -1,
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

        /** Boyu z ekseninde uzanan parça; uç kapakları isteğe bağlı. */
        void tube(Mat at, float w, float h, float z0, float z1, boolean start, boolean end, float u0, float v0, float u1, float v1) {
            quad(at, new float[] {-w, h, z1, -w, h, z0, w, h, z0, w, h, z1}, 0, 1, 0, u0, v0, u1, v1);
            quad(at, new float[] {-w, -h, z0, -w, -h, z1, w, -h, z1, w, -h, z0}, 0, -1, 0, u0, v0, u1, v1);
            quad(at, new float[] {w, -h, z1, w, h, z1, w, h, z0, w, -h, z0}, 1, 0, 0, u0, v0, u1, v1);
            quad(at, new float[] {-w, -h, z0, -w, h, z0, -w, h, z1, -w, -h, z1}, -1, 0, 0, u0, v0, u1, v1);
            if (start) {
                quad(at, new float[] {w, -h, z0, w, h, z0, -w, h, z0, -w, -h, z0}, 0, 0, 1, u0, v0, u1, v1);
            }
            if (end) {
                quad(at, new float[] {-w, -h, z1, -w, h, z1, w, h, z1, w, -h, z1}, 0, 0, -1, u0, v0, u1, v1);
            }
        }

        void box(Mat at, float x0, float y0, float z0, float x1, float y1, float z1, float u0, float v0, float u1, float v1) {
            quad(at, new float[] {x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0}, 0, 0, -1, u0, v0, u1, v1);
            quad(at, new float[] {x1, y0, z1, x1, y1, z1, x0, y1, z1, x0, y0, z1}, 0, 0, 1, u0, v0, u1, v1);
            quad(at, new float[] {x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0}, 0, 1, 0, u0, v0, u1, v1);
            quad(at, new float[] {x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1}, 0, -1, 0, u0, v0, u1, v1);
            quad(at, new float[] {x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1}, 1, 0, 0, u0, v0, u1, v1);
            quad(at, new float[] {x0, y0, z1, x0, y1, z1, x0, y1, z0, x0, y0, z0}, -1, 0, 0, u0, v0, u1, v1);
        }

        float[] done() {
            return java.util.Arrays.copyOf(data, size);
        }
    }
}
