package com.cayadev.kulesavasi.core.shop;

import java.util.Locale;

/** Satın almanın sonucu. */
public enum Deal {
    DONE, CLOSED, POOR, SOLD_OUT, NOT_YET, OTHER_PATH;

    public String key() {
        return "kulesavasi.shop.deal." + name().toLowerCase(Locale.ROOT);
    }
}
