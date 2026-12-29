package com.cayadev.kulesavasi.client;

/** Küçük, değişmez 3x4 dönüşüm matrisi. Silah görünümünün hareketi oyundan bağımsız hesaplanıp denenebilsin diye ayrıdır. */
final class Mat {
    static final Mat ID = new Mat(1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0);

    final float a, b, c, x;
    final float d, e, f, y;
    final float g, h, i, z;

    private Mat(float a, float b, float c, float x, float d, float e, float f, float y, float g, float h, float i, float z) {
        this.a = a;
        this.b = b;
        this.c = c;
        this.x = x;
        this.d = d;
        this.e = e;
        this.f = f;
        this.y = y;
        this.g = g;
        this.h = h;
        this.i = i;
        this.z = z;
    }

    /** Sütunları verilen eksenler olan matris. */
    static Mat axes(float[] right, float[] up, float[] back, float[] origin) {
        return new Mat(right[0], up[0], back[0], origin[0], right[1], up[1], back[1], origin[1], right[2], up[2], back[2], origin[2]);
    }

    Mat mul(Mat o) {
        return new Mat(
                a * o.a + b * o.d + c * o.g, a * o.b + b * o.e + c * o.h, a * o.c + b * o.f + c * o.i, a * o.x + b * o.y + c * o.z + x,
                d * o.a + e * o.d + f * o.g, d * o.b + e * o.e + f * o.h, d * o.c + e * o.f + f * o.i, d * o.x + e * o.y + f * o.z + y,
                g * o.a + h * o.d + i * o.g, g * o.b + h * o.e + i * o.h, g * o.c + h * o.f + i * o.i, g * o.x + h * o.y + i * o.z + z);
    }

    Mat move(double tx, double ty, double tz) {
        return mul(new Mat(1, 0, 0, (float) tx, 0, 1, 0, (float) ty, 0, 0, 1, (float) tz));
    }

    Mat scale(double sx, double sy, double sz) {
        return mul(new Mat((float) sx, 0, 0, 0, 0, (float) sy, 0, 0, 0, 0, (float) sz, 0));
    }

    Mat rotX(double degrees) {
        float s = (float) Math.sin(Math.toRadians(degrees));
        float k = (float) Math.cos(Math.toRadians(degrees));
        return mul(new Mat(1, 0, 0, 0, 0, k, -s, 0, 0, s, k, 0));
    }

    Mat rotY(double degrees) {
        float s = (float) Math.sin(Math.toRadians(degrees));
        float k = (float) Math.cos(Math.toRadians(degrees));
        return mul(new Mat(k, 0, s, 0, 0, 1, 0, 0, -s, 0, k, 0));
    }

    Mat rotZ(double degrees) {
        float s = (float) Math.sin(Math.toRadians(degrees));
        float k = (float) Math.cos(Math.toRadians(degrees));
        return mul(new Mat(k, -s, 0, 0, s, k, 0, 0, 0, 0, 1, 0));
    }

    /** Verilen nokta etrafında x ekseninde döner. */
    Mat rotXAt(double degrees, double py, double pz) {
        return move(0, py, pz).rotX(degrees).move(0, -py, -pz);
    }

    Mat rotZAt(double degrees, double px, double py) {
        return move(px, py, 0).rotZ(degrees).move(-px, -py, 0);
    }

    float px(float vx, float vy, float vz) {
        return a * vx + b * vy + c * vz + x;
    }

    float py(float vx, float vy, float vz) {
        return d * vx + e * vy + f * vz + y;
    }

    float pz(float vx, float vy, float vz) {
        return g * vx + h * vy + i * vz + z;
    }

    float[] point(double vx, double vy, double vz) {
        float fx = (float) vx;
        float fy = (float) vy;
        float fz = (float) vz;
        return new float[] {px(fx, fy, fz), py(fx, fy, fz), pz(fx, fy, fz)};
    }

    float nx(float vx, float vy, float vz) {
        return a * vx + b * vy + c * vz;
    }

    float ny(float vx, float vy, float vz) {
        return d * vx + e * vy + f * vz;
    }

    float nz(float vx, float vy, float vz) {
        return g * vx + h * vy + i * vz;
    }

    boolean mirrored() {
        return a * (e * i - f * h) - b * (d * i - f * g) + c * (d * h - e * g) < 0;
    }
}
