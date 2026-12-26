package com.cayadev.kulesavasi.core;

import java.util.Locale;

/** Maç özetinde sayılanlar. */
public enum Stat {
    KILLS, DEATHS, DOWNS, REVIVES, CAPTURES, RESCUES, TAGS, BANNERS, TNT, TRAPS, SHIELDS, SABOTAGES, VIOLATIONS;

    public String key() {
        return "kulesavasi.stat." + name().toLowerCase(Locale.ROOT);
    }
}
