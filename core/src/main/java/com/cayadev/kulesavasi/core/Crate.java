package com.cayadev.kulesavasi.core;

import java.util.UUID;

/** Şeride inen ikmal sandığı. Sahtesini bir takım koydurur. */
public final class Crate {
    public int x;
    public int y;
    public int z;
    /** İnmesine kalan süre; indiyse 0. */
    public int left;
    /** Sahteyse koyduran takım. */
    public TeamColor fake;
    public UUID opener;
    public int work;
}
