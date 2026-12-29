package com.cayadev.kulesavasi.client.show;

/** Aynı tohumdan herkesin ekranında aynı sonucu veren hesaplı rastgelelik. */
final class Noise {
    private Noise() {
    }

    /** 0 ile 1 arası. */
    static double at(int seed, int a, int b) {
        int h = seed * 374761393 + a * 668265263 + b * 1274126177;
        h = (h ^ h >>> 13) * 1103515245;
        h = (h ^ h >>> 16) * 1597334677;
        return ((h ^ h >>> 15) & 0xFFFFFF) / 16777216.0;
    }

    /** Yumuşak iki boyutlu gürültü, 0 ile 1 arası. */
    static double smooth(int seed, double x, double z) {
        int ix = (int) Math.floor(x);
        int iz = (int) Math.floor(z);
        double fx = x - ix;
        double fz = z - iz;
        fx = fx * fx * (3 - 2 * fx);
        fz = fz * fz * (3 - 2 * fz);
        double a = at(seed, ix, iz) * (1 - fx) + at(seed, ix + 1, iz) * fx;
        double b = at(seed, ix, iz + 1) * (1 - fx) + at(seed, ix + 1, iz + 1) * fx;
        return a * (1 - fz) + b * fz;
    }
}
