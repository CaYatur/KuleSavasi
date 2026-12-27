package com.cayadev.kulesavasi.core;

/**
 * 3 aşamalı Jeneratör Sabotajı zamanlama (devre kesme) mini oyunu mantığı.
 * Aşamalar ilerledikçe yeşil hedef bölgesi daralır ve ibre hızlanır.
 */
public final class SabotageLogic {
    public static final int STAGES = 3;

    private SabotageLogic() {
    }

    /** Aşama (0..2) için hedef bölgenin genişliği (0..1 ölçeğinde). */
    public static double targetWidth(int stage) {
        return switch (Math.clamp(stage, 0, STAGES - 1)) {
            case 0 -> 0.26;
            case 1 -> 0.19;
            default -> 0.14;
        };
    }

    /** Aşama (0..2) için hedef bölgenin merkezi (0..1 ölçeğinde). */
    public static double targetCenter(int stage) {
        return switch (Math.clamp(stage, 0, STAGES - 1)) {
            case 0 -> 0.50;
            case 1 -> 0.62;
            default -> 0.38;
        };
    }

    public static double targetMin(int stage) {
        return targetCenter(stage) - targetWidth(stage) * 0.5;
    }

    public static double targetMax(int stage) {
        return targetCenter(stage) + targetWidth(stage) * 0.5;
    }

    /** İbre salınım hızı (saniye başına 0..1 birim). */
    public static double speed(int stage) {
        return switch (Math.clamp(stage, 0, STAGES - 1)) {
            case 0 -> 0.95;
            case 1 -> 1.28;
            default -> 1.62;
        };
    }

    /** Verilen ibre konumu (0..1) hedef bölgenin içinde mi? */
    public static boolean isHit(double needle, int stage) {
        return needle >= targetMin(stage) && needle <= targetMax(stage);
    }

    /** Sürekli salınan üçgen dalga ibre konumu (0..1). */
    public static double needleAt(double phase) {
        double p = phase % 2.0;
        if (p < 0) {
            p += 2.0;
        }
        return p <= 1.0 ? p : 2.0 - p;
    }
}
