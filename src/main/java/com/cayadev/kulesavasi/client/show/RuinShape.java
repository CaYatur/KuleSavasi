package com.cayadev.kulesavasi.client.show;

/**
 * Patlamanın geride bıraktığı yıkıntının biçimi: ortada krater, çevresinde kırık duvar dipleri ve yanık toprak. Yalnız
 * hesaptır, hiçbir bloğa dokunmaz; {@link Ruin} bunu oyuncunun ekranındaki kopyaya uygular.
 */
public final class RuinShape {
    /** Blok olduğu gibi kalır. */
    public static final int KEEP = 0;
    public static final int CLEAR = 1;
    /** Yanmış taş. */
    public static final int CHAR = 2;
    /** Kor hâlinde taş. */
    public static final int EMBER = 3;
    /** Yanmış toprak. */
    public static final int SOIL = 4;
    /** Alev; üstü boş kalan yere konur. */
    public static final int FLAME = 5;

    private final int seed;
    private final double crater;

    /** @param reach arenanın ortasından en yakın kenarına uzaklık */
    public RuinShape(int seed, double reach) {
        this.seed = seed;
        this.crater = Math.clamp(reach * .52, 14, 30);
    }

    public double crater() {
        return crater;
    }

    /** Bu sütunda dolu kalabilecek en üst yer; 0 zeminin üstü, eksi değer kraterin içi. */
    public int top(int x, int z) {
        double r = Math.sqrt(x * x + z * z) + (Noise.smooth(seed, x / 7.0, z / 7.0) - .5) * 7;
        if (r < crater) {
            double part = r / crater;
            return (int) Math.floor(-1 - 13 * (1 - part * part) - Noise.at(seed, x, z) * 1.6);
        }
        double out = r - crater;
        // Kraterin dudağı, sonra uzaklaştıkça yükselen kırık dipler
        double jag = Noise.smooth(seed + 1, x / 3.5, z / 3.5);
        double spike = Noise.smooth(seed + 2, x / 9.0, z / 9.0);
        double rise = Math.max(0, out - 6) * .2 + jag * Math.min(12, out * .4) + Math.max(0, spike - .5) * Math.min(56, out * 1.5);
        return (int) Math.floor(rise + Noise.at(seed + 3, x, z) * 1.8);
    }

    /**
     * @param y     zeminin üstüne göre; zemin bloğu -1'dir
     * @param top   {@link #top} sonucu
     * @param solid burada dolu bir blok var mı
     */
    public int of(int x, int y, int z, int top, boolean solid) {
        if (y > top) {
            if (y == top + 1 && Noise.at(seed + 4, x, z) < .03 * Math.max(0, Noise.smooth(seed + 6, x / 9.0, z / 9.0) - .45)) {
                return FLAME;
            }
            return solid ? CLEAR : KEEP;
        }
        if (!solid) {
            return KEEP;
        }
        double r = Math.sqrt(x * x + z * z);
        double pick = Noise.at(seed + 5, x * 31 + y, z);
        if (top < -1) {
            return y < top - 2 ? KEEP : pick < .05 + .3 * (1 - r / crater) ? EMBER : CHAR;
        }
        if (y <= -1) {
            if (y < -1) {
                return KEEP;
            }
            // Yanık, arenanın dışına doğru seyrelir.
            double edge = Math.clamp((150 - r) / 60, 0, 1);
            return pick > edge ? KEEP : pick < .002 ? EMBER : pick < .3 * edge ? CHAR : SOIL;
        }
        // Ayakta kalanların tepesi ve patlamaya bakan yanı kavrulur.
        double burnt = Math.max(0, 1 - (r - crater) / 70) * .42 + (y >= top - 1 ? .5 : 0);
        return pick < burnt ? pick < .012 ? EMBER : CHAR : KEEP;
    }
}
