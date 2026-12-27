package com.cayadev.kulesavasi.core.gun;

import java.util.List;
import java.util.Locale;

/** Silah ateş modu: Tekli, Seri (2/3 mermi) veya Tam Otomatik. */
public enum FireMode {
    SEMI,
    BURST,
    AUTO;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public FireMode next(List<FireMode> supported) {
        if (supported == null || supported.isEmpty()) {
            return this;
        }
        int idx = supported.indexOf(this);
        if (idx < 0) {
            return supported.get(0);
        }
        return supported.get((idx + 1) % supported.size());
    }

    public static FireMode parse(String text) {
        if (text == null) {
            return SEMI;
        }
        for (FireMode mode : values()) {
            if (mode.key().equalsIgnoreCase(text)) {
                return mode;
            }
        }
        return SEMI;
    }
}
