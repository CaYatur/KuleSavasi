package com.cayadev.kulesavasi.core.gun;

import com.cayadev.kulesavasi.core.OldIds;
import java.util.Locale;

/** 4 yuvalı fiziksel 3B silah eklenti sistemi. */
public final class Attachment {
    private Attachment() {
    }

    public enum Slot {
        OPTIC,
        MUZZLE,
        MAG,
        UNDERBARREL;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Optic {
        IRON(1.0F, 1.0F, false, 0.24F, 0xFFE8E8E8),
        RED_DOT(0.86F, 1.05F, false, 0.22F, 0xFFFF2E2E),
        HOLO(0.80F, 1.0F, false, 0.22F, 0xFFFF3B30),
        SCOPE_2X(0.54F, 0.90F, false, 0.18F, 0xFF34FF6B),
        SCOPE_4X(0.32F, 0.80F, true, 0.20F, 0xFF101010),
        SCOPE_8X(0.18F, 0.72F, true, 0.22F, 0xFF101010);

        private final float fovFactor;
        private final float adsSpeedMult;
        private final boolean scopeOverlay;
        private final float eyeRelief;
        private final int reticleColor;

        Optic(float fovFactor, float adsSpeedMult, boolean scopeOverlay, float eyeRelief, int reticleColor) {
            this.fovFactor = fovFactor;
            this.adsSpeedMult = adsSpeedMult;
            this.scopeOverlay = scopeOverlay;
            this.eyeRelief = eyeRelief;
            this.reticleColor = reticleColor;
        }

        public float fovFactor() {
            return fovFactor;
        }

        public float adsSpeedMult() {
            return adsSpeedMult;
        }

        public boolean scopeOverlay() {
            return scopeOverlay;
        }

        public float eyeRelief() {
            return eyeRelief;
        }

        public int reticleColor() {
            return reticleColor;
        }

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Optic parse(String text) {
            text = OldIds.optic(text);
            if (text != null) {
                for (Optic o : values()) {
                    if (o.key().equalsIgnoreCase(text)) {
                        return o;
                    }
                }
            }
            return IRON;
        }
    }

    public enum Muzzle {
        NONE(1.0, 1.0, 1.0F, false),
        SUPPRESSOR(0.92, 0.95, 0.30F, true),
        COMPENSATOR(0.72, 0.90, 1.08F, false);

        private final double verticalRecoilMult;
        private final double horizontalRecoilMult;
        private final float soundRangeMult;
        private final boolean hidesFlash;

        Muzzle(double verticalRecoilMult, double horizontalRecoilMult, float soundRangeMult, boolean hidesFlash) {
            this.verticalRecoilMult = verticalRecoilMult;
            this.horizontalRecoilMult = horizontalRecoilMult;
            this.soundRangeMult = soundRangeMult;
            this.hidesFlash = hidesFlash;
        }

        public double verticalRecoilMult() {
            return verticalRecoilMult;
        }

        public double horizontalRecoilMult() {
            return horizontalRecoilMult;
        }

        public float soundRangeMult() {
            return soundRangeMult;
        }

        public boolean hidesFlash() {
            return hidesFlash;
        }

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Muzzle parse(String text) {
            if (text != null) {
                for (Muzzle m : values()) {
                    if (m.key().equalsIgnoreCase(text)) {
                        return m;
                    }
                }
            }
            return NONE;
        }
    }

    public enum Mag {
        STANDARD(1.0, 1.0),
        EXTENDED(1.40, 1.12),
        QUICK_DRAW(1.0, 0.72);

        private final double capacityMult;
        private final double reloadTimeMult;

        Mag(double capacityMult, double reloadTimeMult) {
            this.capacityMult = capacityMult;
            this.reloadTimeMult = reloadTimeMult;
        }

        public double capacityMult() {
            return capacityMult;
        }

        public double reloadTimeMult() {
            return reloadTimeMult;
        }

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Mag parse(String text) {
            if (text != null) {
                for (Mag m : values()) {
                    if (m.key().equalsIgnoreCase(text)) {
                        return m;
                    }
                }
            }
            return STANDARD;
        }
    }

    public enum Underbarrel {
        NONE(1.0, 1.0, 1.0, false),
        VERTICAL_GRIP(0.78, 1.0, 0.90, false),
        LASER_SIGHT(0.95, 0.60, 0.95, true);

        private final double recoilMult;
        private final double hipSpreadMult;
        private final double adsSpreadMult;
        private final boolean laserBeam;

        Underbarrel(double recoilMult, double hipSpreadMult, double adsSpreadMult, boolean laserBeam) {
            this.recoilMult = recoilMult;
            this.hipSpreadMult = hipSpreadMult;
            this.adsSpreadMult = adsSpreadMult;
            this.laserBeam = laserBeam;
        }

        public double recoilMult() {
            return recoilMult;
        }

        public double hipSpreadMult() {
            return hipSpreadMult;
        }

        public double adsSpreadMult() {
            return adsSpreadMult;
        }

        public boolean laserBeam() {
            return laserBeam;
        }

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Underbarrel parse(String text) {
            if (text != null) {
                for (Underbarrel u : values()) {
                    if (u.key().equalsIgnoreCase(text)) {
                        return u;
                    }
                }
            }
            return NONE;
        }
    }
}
