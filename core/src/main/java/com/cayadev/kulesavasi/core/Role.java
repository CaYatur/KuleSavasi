package com.cayadev.kulesavasi.core;

import java.util.Locale;

/** Takımda her birinden en çok bir kişi olur; rolsüz de oynanır. */
public enum Role {
    /** Kaldırma ve kurtarma 3 saniye. */
    RESCUER,
    /** Tuzak dolumu yeniler, jeneratörü 10 saniyede onarır. */
    ENGINEER,
    /** Ara ara ok alır. */
    ARCHER;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Role parse(String text) {
        for (Role role : values()) {
            if (role.key().equals(text)) {
                return role;
            }
        }
        return null;
    }
}
