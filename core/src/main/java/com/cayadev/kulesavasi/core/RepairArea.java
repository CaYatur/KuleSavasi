package com.cayadev.kulesavasi.core;

/** Onarım kiti 10x10x10 hacim hesabı. */
public final class RepairArea {
    public static final int SIZE = 10;
    public static final int MIN_OFFSET = -4;
    public static final int MAX_OFFSET = 5;
    public static final double AIR_REACH = 8.0;

    private RepairArea() {
    }

    /** Verilen merkez etrafında tam 10x10x10 blokluk kutu (sizeX == sizeY == sizeZ == 10). */
    public static Box cube(int cx, int cy, int cz) {
        return new Box(cx + MIN_OFFSET, cy + MIN_OFFSET, cz + MIN_OFFSET,
                cx + MAX_OFFSET, cy + MAX_OFFSET, cz + MAX_OFFSET);
    }

    /** Onarım yüzdesi (0..100). */
    public static int percent(int done, int total) {
        if (total <= 0) {
            return 0;
        }
        return Math.clamp((int) Math.round(done * 100.0 / total), 0, 100);
    }
}
