package com.cayadev.kulesavasi.core;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Sis bulutunun yumakları. Bulutun yerinden ve yaşından hesaplanır, ağdan gelmez: her oyuncu aynı bulutu aynı anda görür.
 *
 * <p>İçerisi ile dışarısı ayrı iki etki değildir. Kamera nerede olursa olsun aynı yumaklar, aynı renk ve yoğunlukla çizilir;
 * bu yüzden içeriden dışarı bakan ile dışarıdan içeri bakan birbirini eşit ölçüde görür ({@link #clarity}).
 */
public final class SmokePuffs {
    public static final int COUNT = 330;
    /** Bir yumağın ortasındaki örtme payı. Dokunun kenarı {@link #falloff} ile söner. */
    public static final float ALPHA = 0.62F;
    /** Kameraya bundan yakın yumak saydamlaşır, içinden geçerken ekranda patlamaz. */
    public static final double NEAR_START = 0.1;
    public static final double NEAR_FULL = 0.8;
    /** Bulutun içinde bu kadar yol alan bakış artık bir şey seçemez; arkadaki yumak çizilmez. */
    public static final double DEPTH = 9.5;
    /** Yayılma süresi, tick. */
    private static final double GROW = 26;
    /** Dağılma süresi, tick. */
    private static final double FADE = 66;
    private static final double WIDE = 12.4 / SmokeCloud.DEFAULT_RADIUS;
    private static final double TALL = 8.2 / SmokeCloud.DEFAULT_RADIUS;

    /** Yumak başına: x, y, z, yarıçap, örtme, ton (0 gölge .. 1 aydınlık), doku (0..7). */
    public static final int STRIDE = 7;

    private record Puff(float x, float y, float z, float size, float phase, float tone, int look) {
    }

    private static final Map<Long, Puff[]> SHAPES = new LinkedHashMap<>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, Puff[]> eldest) {
            return size() > 24;
        }
    };

    private SmokePuffs() {
    }

    /** Küçük, her makinede aynı sonucu veren üreteç. */
    private static final class Dice {
        private long state;

        Dice(long seed) {
            state = seed;
        }

        double next() {
            state += 0x9E3779B97F4A7C15L;
            long z = state;
            z = (z ^ z >>> 30) * 0xBF58476D1CE4E5B9L;
            z = (z ^ z >>> 27) * 0x94D049BB133111EBL;
            return ((z ^ z >>> 31) >>> 11) * 0x1.0p-53;
        }
    }

    private static Puff[] shape(SmokeCloud cloud) {
        long seed = Math.round(cloud.x() * 16) * 73856093L ^ Math.round(cloud.y() * 16) * 19349663L ^ Math.round(cloud.z() * 16) * 83492791L;
        synchronized (SHAPES) {
            return SHAPES.computeIfAbsent(seed, SmokePuffs::build);
        }
    }

    private static Puff[] build(long seed) {
        Dice dice = new Dice(seed);
        Puff[] puffs = new Puff[COUNT];
        double[] bump = new double[6];
        for (int i = 0; i < bump.length; i++) {
            bump[i] = dice.next() * Math.PI * 2;
        }
        for (int i = 0; i < COUNT; i++) {
            float bestX = 0;
            float bestY = 0;
            float bestZ = 0;
            double best = -1;
            // En boş yeri seç: ne delik ne topak kalır.
            for (int attempt = 0; attempt < 9; attempt++) {
                double angle = dice.next() * Math.PI * 2;
                double high = dice.next();
                double flat = Math.sqrt(1 - high * high);
                double out = Math.cbrt(dice.next());
                double edge = 1 + 0.10 * Math.sin(angle * 3 + bump[0]) + 0.07 * Math.sin(angle * 5 + high * 4 + bump[1]) + 0.06 * Math.sin(high * 9 + bump[2]);
                float x = (float) (Math.cos(angle) * flat * out * edge * WIDE);
                float z = (float) (Math.sin(angle) * flat * out * edge * WIDE);
                float y = (float) (0.05 + high * out * edge * TALL);
                double near = Double.MAX_VALUE;
                for (int k = 0; k < i; k++) {
                    double dx = puffs[k].x - x;
                    double dy = puffs[k].y - y;
                    double dz = puffs[k].z - z;
                    near = Math.min(near, dx * dx + dy * dy + dz * dz);
                }
                if (near > best) {
                    best = near;
                    bestX = x;
                    bestY = y;
                    bestZ = z;
                }
            }
            double lift = bestY / TALL;
            double side = Math.sqrt(bestX * bestX + bestZ * bestZ) / WIDE;
            // Üst ve dış yumaklar ışık alır, dip ve orta gölgede kalır. Bakılan yöne bağlı değildir.
            double tone = Math.clamp(0.28 + 0.55 * lift + 0.22 * side * side + (dice.next() - 0.5) * 0.16, 0, 1);
            puffs[i] = new Puff(bestX, bestY, bestZ, (float) (0.175 + 0.075 * dice.next()), (float) dice.next(), (float) tone, (int) (dice.next() * 8) & 7);
        }
        return puffs;
    }

    /** Dokunun ortadan kenara sönüşü; at 0 orta, 1 kenar. Doku da aynı eğriyle üretilir. */
    public static double falloff(double at) {
        if (at >= 1) {
            return 0;
        }
        double t = 1 - at * at;
        return t * t * (3 - 2 * t);
    }

    public static double near(double distance) {
        double t = Math.clamp((distance - NEAR_START) / (NEAR_FULL - NEAR_START), 0, 1);
        return t * t * (3 - 2 * t);
    }

    /**
     * Bulutun yumaklarını yazar.
     *
     * @param age tick olarak yaş, kare arası dahil
     * @param out en az COUNT * STRIDE uzunlukta
     * @param at  yazmaya başlanacak yumak sırası
     * @return yazılan yumak sayısı
     */
    public static int fill(SmokeCloud cloud, double age, float[] out, int at) {
        double left = cloud.maxTicks() - age;
        if (left <= 0 || age < 0) {
            return 0;
        }
        double r = cloud.radius();
        double open = 1 - Math.pow(1 - Math.min(1, age / GROW), 3);
        double spread = 0.10 + 0.90 * open;
        double appear = Math.min(1, (age + 1) / 4);
        int count = 0;
        for (Puff puff : shape(cloud)) {
            double gone = 1 - Math.clamp((left - puff.phase * FADE * 0.4) / (FADE * 0.6), 0, 1);
            if (gone >= 1) {
                continue;
            }
            double turn = age * 0.0016 * (1.25 - puff.y * 0.8) + Math.sin(age * 0.021 + puff.phase * 6.28) * 0.018;
            double cos = Math.cos(turn);
            double sin = Math.sin(turn);
            double px = (puff.x * cos - puff.z * sin) * spread * r;
            double pz = (puff.x * sin + puff.z * cos) * spread * r;
            double py = puff.y * spread * r + Math.sin(age * 0.035 + puff.phase * 9) * 0.16 + gone * 1.6;
            int i = (at + count++) * STRIDE;
            out[i] = (float) (cloud.x() + px);
            out[i + 1] = (float) (cloud.y() + py);
            out[i + 2] = (float) (cloud.z() + pz);
            out[i + 3] = (float) (puff.size * r * (0.50 + 0.50 * open) * (1 + gone * 0.30));
            out[i + 4] = (float) (ALPHA * appear * (1 - gone) * (1 - gone));
            out[i + 5] = puff.tone;
            out[i + 6] = puff.look;
        }
        return count;
    }

    /** Göz ile yumak arasında bulutun içinde kalan yol, blok. */
    public static double inside(SmokeCloud cloud, double age, double ex, double ey, double ez, double px, double py, double pz) {
        double open = 1 - Math.pow(1 - Math.min(1, age / GROW), 3);
        double wide = Math.max(0.5, WIDE * cloud.radius() * (0.10 + 0.90 * open));
        double tall = Math.max(0.5, TALL * cloud.radius() * (0.10 + 0.90 * open));
        // Küreye çevrilmiş uzayda ışın ile küre kesişimi.
        double ax = (ex - cloud.x()) / wide;
        double ay = (ey - cloud.y()) / tall;
        double az = (ez - cloud.z()) / wide;
        double dx = (px - ex) / wide;
        double dy = (py - ey) / tall;
        double dz = (pz - ez) / wide;
        double a = dx * dx + dy * dy + dz * dz;
        double length = Math.sqrt((px - ex) * (px - ex) + (py - ey) * (py - ey) + (pz - ez) * (pz - ez));
        if (a < 1e-9) {
            return 0;
        }
        double b = ax * dx + ay * dy + az * dz;
        double c = ax * ax + ay * ay + az * az - 1;
        double root = b * b - a * c;
        if (root <= 0) {
            return 0;
        }
        double sqrt = Math.sqrt(root);
        double from = Math.clamp((-b - sqrt) / a, 0, 1);
        double to = Math.clamp((-b + sqrt) / a, 0, 1);
        return Math.max(0, to - from) * length;
    }

    /** İki nokta arasında bulutun geçirdiği görüş: 1 açık, 0 kapalı. Çizimle aynı yumaklardan hesaplanır. */
    public static double clarity(SmokeCloud cloud, double age, double ax, double ay, double az, double bx, double by, double bz) {
        float[] puffs = new float[COUNT * STRIDE];
        int count = fill(cloud, age, puffs, 0);
        double dx = bx - ax;
        double dy = by - ay;
        double dz = bz - az;
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < 1e-6) {
            return 1;
        }
        dx /= length;
        dy /= length;
        dz /= length;
        double clear = 1;
        for (int k = 0; k < count; k++) {
            int i = k * STRIDE;
            double x = puffs[i] - ax;
            double y = puffs[i + 1] - ay;
            double z = puffs[i + 2] - az;
            double along = x * dx + y * dy + z * dz;
            if (along <= 0 || along >= length) {
                continue;
            }
            double miss = Math.sqrt(Math.max(0, x * x + y * y + z * z - along * along));
            clear *= 1 - puffs[i + 4] * falloff(miss / puffs[i + 3]) * near(along);
        }
        return clear;
    }
}
