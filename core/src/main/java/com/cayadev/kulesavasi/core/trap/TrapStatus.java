package com.cayadev.kulesavasi.core.trap;

/**
 * Bir tuzak çekirdeğinin sahibine gösterilen durumu: hazır mı, bekliyor mu, dolumu mu bitti, patlayıcısı mı
 * yok, jeneratör mü kapalı. Yalnız tuzağın kendi takımına gösterilir.
 */
public final class TrapStatus {
    public enum State {
        READY("ready"),
        COOLDOWN("cooldown"),
        EMPTY("empty"),
        NO_EXPLOSIVE("no_explosive"),
        GENERATOR_OFF("generator_off");

        private final String key;

        State(String key) {
            this.key = key;
        }

        /** Dil dosyasındaki ad: {@code kulesavasi.trap.status.<key>}. */
        public String key() {
            return key;
        }
    }

    private TrapStatus() {
    }

    /**
     * Durumu hesaplar. Öncelik: jeneratör kapalı, dolum bitti, patlayıcı yok, bekleme, hazır.
     *
     * @param powered       takımın tuzakları çalışıyor mu (jeneratör)
     * @param charges       kalan dolum; eksi ise sınırsız
     * @param cooldownTicks kalan bekleme (tick)
     * @param usesExplosive çekirdekte patlayıcı etkisi var mı
     * @param explosives    yuvadaki patlayıcı sayısı
     */
    public static State of(boolean powered, int charges, int cooldownTicks, boolean usesExplosive, int explosives) {
        if (!powered) {
            return State.GENERATOR_OFF;
        }
        if (charges == 0) {
            return State.EMPTY;
        }
        if (usesExplosive && explosives <= 0) {
            return State.NO_EXPLOSIVE;
        }
        if (cooldownTicks > 0) {
            return State.COOLDOWN;
        }
        return State.READY;
    }

    /** Kalan bekleme, yukarı yuvarlanmış saniye; beklemiyorsa 0. */
    public static int seconds(int cooldownTicks) {
        return cooldownTicks <= 0 ? 0 : (cooldownTicks + 19) / 20;
    }

    public static boolean unlimited(int charges) {
        return charges < 0;
    }
}
