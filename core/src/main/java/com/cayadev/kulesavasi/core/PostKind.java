package com.cayadev.kulesavasi.core;

import java.util.Locale;

/** Üste bir tane bulunan görev blokları. */
public enum PostKind {
    /** Zırh tezgâhı. */
    BENCH,
    /** Zindan işareti. */
    DUNGEON,
    /** Sancak yeri. */
    BANNER;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
