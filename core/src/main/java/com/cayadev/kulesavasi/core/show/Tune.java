package com.cayadev.kulesavasi.core.show;

import java.util.Locale;

/** Modla gelen sahne müzikleri. Hepsini tools/gosteri/muzik.py üretir. */
public enum Tune {
    ZAFER(116), NEON(124), DOKUZLU(132), DAVUL(108), AGIR(140), PIKSEL(150);

    /** Kendi müziğini seçen oyuncunun kaydı. */
    public static final String OWN = "kendi";

    private final int bpm;

    Tune(int bpm) {
        this.bpm = bpm;
    }

    public int bpm() {
        return bpm;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String key() {
        return "kulesavasi.tune." + id();
    }

    /** Bilinmeyen ad için null. */
    public static Tune parse(String id) {
        for (Tune tune : values()) {
            if (tune.id().equals(id)) {
                return tune;
            }
        }
        return null;
    }

    /** Hiç seçmemiş oyuncunun müziği: hep aynı kalsın diye kimliğinden bulunur. */
    public static Tune usual(java.util.UUID player) {
        return values()[Math.floorMod(player.hashCode(), values().length)];
    }
}
