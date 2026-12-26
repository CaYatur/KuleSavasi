package com.cayadev.kulesavasi.trap;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/** Çekirdeğin gerçek biçimi. Rakibin gördüğü blokla aynı çarpışmayı verir, yoksa oyuncu takılırdı. */
public enum Form implements StringRepresentable {
    CUBE, OPEN, CHEST, DOOR;

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
