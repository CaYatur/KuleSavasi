package com.cayadev.kulesavasi.core;

import java.util.Locale;

/** Maç özetinde sayılanlar. */
public enum Stat {
    KILLS, DEATHS, DOWNS, REVIVES, CAPTURES, RESCUES, TAGS, BANNERS, TNT, TRAPS, SHIELDS, SABOTAGES, VIOLATIONS,
    /** Rakibe verilen hasar, onda bir can puanı olarak birikir; küçük hasarlar yuvarlanıp kaybolmaz. */
    DAMAGE;

    public String key() {
        return "kulesavasi.stat." + name().toLowerCase(Locale.ROOT);
    }

    /** Kayıttaki sayının ekranda görünen hâli. */
    public int shown(int raw) {
        return this == DAMAGE ? raw / 10 : raw;
    }
}
