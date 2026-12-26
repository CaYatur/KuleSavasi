package com.cayadev.kulesavasi.core;

/** Bir süreliğine değişen bloğun eski ve yeni hâli. */
public final class TempBlock {
    public int x;
    public int y;
    public int z;
    public String old;
    public String now;
    /** Sunucunun geri koyacağı tick. */
    public int until;
    /** Geri kondu; dünya diske yazılana kadar kaydı durur. */
    public boolean done;

    @SuppressWarnings("unused")
    private TempBlock() {
    }

    public TempBlock(int x, int y, int z, String old, String now, int until) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.old = old;
        this.now = now;
        this.until = until;
    }
}
