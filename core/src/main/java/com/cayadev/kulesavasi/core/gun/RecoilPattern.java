package com.cayadev.kulesavasi.core.gun;

/**
 * Silaha özel, her taramada aynı geri tepme deseni. Oyuncu öğrenip fareyle karşılayabilir.
 * İlk mermiler yukarı tırmanır, sonra silah yanlara gezer.
 */
public final class RecoilPattern {
    /** Bu kadar tick ateş edilmezse desen başa döner. */
    public static final int RESET_TICKS = 8;

    private static final double[] TK4 = {.10, -.15, -.30, -.45, -.55, -.35, .05, .45, .75, .85, .70, .35, -.10, -.50, -.75, -.80, -.55, -.15, .30, .65};
    private static final double[] KZ47 = {.15, .35, .20, -.10, .30, .70, .95, .85, .45, -.10, -.65, -.95, -1.0, -.70, -.20, .35, .80, .95, .60, .05};
    private static final double[] HM9 = {.05, .20, .30, .20, 0, -.25, -.40, -.35, -.10, .20, .45, .50, .30, 0, -.30, -.50};
    private static final double[] VX45 = {0, .05, .10, .05, -.05, -.12, -.10, .02, .15, .22, .15, 0, -.18, -.25, -.15, .05};
    private static final double[] LT60 = {.30, -.35, .45, -.20, .60, -.50, .25, -.70, .55, -.30, .80, -.60, .35, -.80, .65, -.45};
    private static final double[] SINGLE = {.35, -.25, .50, -.40, .20, -.55};

    private RecoilPattern() {
    }

    private static double[] of(Gun gun) {
        return switch (gun) {
            case RIFLE -> TK4;
            case KZ47 -> KZ47;
            case HM9 -> HM9;
            case VX45 -> VX45;
            case LT60 -> LT60;
            default -> SINGLE;
        };
    }

    /** Yana kayma çarpanı, -1 sol .. 1 sağ. */
    public static double yaw(Gun gun, int shot) {
        double[] table = of(gun);
        return table[Math.floorMod(shot, table.length)];
    }

    /** Yukarı kalkma çarpanı: ilk mermiler sert, tarama uzayınca plato. */
    public static double pitch(Gun gun, int shot) {
        if (!gun.fireModes().contains(FireMode.AUTO)) {
            return 1.0;
        }
        double plateau = gun == Gun.KZ47 ? 0.42 : gun == Gun.LT60 ? 0.50 : 0.36;
        return shot < 3 ? 1.12 : Math.max(plateau, 1.12 - (shot - 2) * 0.095);
    }
}
