package com.cayadev.kulesavasi.core.gun;

/** Saf Java balistik, isabet bölgesi, delme ve flaş bombası hesabı (birim testleriyle doğrulanır). */
public final class BallisticsMath {
    public static final double SOFT_BLOCK_PENETRATION_MULT = 0.65;
    public static final double LIMB_MULTIPLIER = 0.80;

    private BallisticsMath() {
    }

    public enum HitZone {
        HEAD,
        BODY,
        LIMB
    }

    /** Vuruş Y koordinatına göre Kafa (>=%72), Gövde (%36..%72) veya Uzuv (<%36) sınıflandırması. */
    public static HitZone classifyHitZone(double minY, double maxY, double hitY) {
        double height = Math.max(0.001, maxY - minY);
        double rel = (hitY - minY) / height;
        if (rel >= 0.72) {
            return HitZone.HEAD;
        }
        if (rel <= 0.36) {
            return HitZone.LIMB;
        }
        return HitZone.BODY;
    }

    /** İsabet bölgesine göre hasar çarpanı. */
    public static double zoneMultiplier(Gun gun, HitZone zone) {
        return switch (zone) {
            case HEAD -> gun.headshotMultiplier();
            case BODY -> 1.0;
            case LIMB -> LIMB_MULTIPLIER;
        };
    }

    /** İnce/yumuşak bloktan geçen merminin kalan hasar çarpanı (en fazla 1 blok delme). */
    public static double penetrationMultiplier(int penetratedSoftBlocks) {
        if (penetratedSoftBlocks <= 0) {
            return 1.0;
        }
        return Math.pow(SOFT_BLOCK_PENETRATION_MULT, penetratedSoftBlocks);
    }

    /** Adımlı mermi yörüngesinde t adımındaki yerçekimi düşüşü (blok). */
    public static double gravityDropAtDistance(Gun gun, double distance) {
        if (distance <= 0 || gun.muzzleVelocity() <= 0 || gun.gravityDrop() <= 0) {
            return 0.0;
        }
        double flightSeconds = distance / gun.muzzleVelocity();
        return 0.5 * gun.gravityDrop() * flightSeconds * flightSeconds;
    }

    /**
     * CS2 tarzı Flaş Bombası körlük yoğunluğu (0.0 .. 1.0).
     *
     * @param distance   bombaya uzaklık (blok)
     * @param maxRadius  maksimum etki yarıçapı (ör. 16 blok)
     * @param lookDot    oyuncunun bakış vektörü ile bombaya doğru birim vektörün nokta çarpımı (-1..1)
     * @param occluded   arada opak duvar var mı
     */
    public static float flashIntensity(double distance, double maxRadius, double lookDot, boolean occluded) {
        if (occluded || distance >= maxRadius || maxRadius <= 0) {
            return 0.0F;
        }
        double distFactor = Math.clamp(1.0 - (distance / maxRadius), 0.0, 1.0);
        // Tam bakıyorsa (lookDot >= 0.55) %100, yan bakıyorsa orta, sırtını döndüyse çok hafif (~%15).
        double angleFactor;
        if (lookDot >= 0.55) {
            angleFactor = 1.0;
        } else if (lookDot >= 0.0) {
            angleFactor = 0.35 + (lookDot / 0.55) * 0.65;
        } else {
            angleFactor = 0.15 * Math.max(0.0, 1.0 + lookDot * 0.5);
        }
        return (float) Math.clamp(distFactor * angleFactor, 0.0, 1.0);
    }
}
