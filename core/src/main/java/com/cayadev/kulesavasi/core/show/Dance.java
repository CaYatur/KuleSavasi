package com.cayadev.kulesavasi.core.show;

import java.util.Locale;

/** Sahnedeki hareketler. Hepsi bu mod için yazıldı; halay, zeybek ve horon halk danslarından esinlenir. */
public enum Dance {
    /** Tuşa basmayanın duruşu: müziğe uyarak alkışlar. */
    ALKIS,
    HALAY,
    ZEYBEK,
    HORON,
    /** Blok blok kule örer, sonunda üstüne çıkar. */
    KULE_DIZ,
    ZAFER,
    POZ;

    private static final Dance[] ALL = values();

    public String key() {
        return "kulesavasi.dance." + name().toLowerCase(Locale.ROOT);
    }

    /** Ağdan gelen sayı sınır dışındaysa alkış. */
    public static Dance of(int index) {
        return index < 0 || index >= ALL.length ? ALKIS : ALL[index];
    }
}
