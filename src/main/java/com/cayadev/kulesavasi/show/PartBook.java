package com.cayadev.kulesavasi.show;

/** Parça parça gelen bir müziği toplar. Boyu baştan sınırlıdır; uymayan parça her şeyi geçersiz kılar. */
public final class PartBook {
    private final String hash;
    private final byte[][] parts;
    private int received;

    /** @return sayılar sınır dışındaysa null */
    public static PartBook open(String hash, int total) {
        return total < 1 || total > ShowPayloads.MAX_PARTS ? null : new PartBook(hash, total);
    }

    private PartBook(String hash, int total) {
        this.hash = hash;
        this.parts = new byte[total][];
    }

    public String hash() {
        return hash;
    }

    public int total() {
        return parts.length;
    }

    public int received() {
        return received;
    }

    /** @return parça geçersizse false */
    public boolean add(int index, byte[] data) {
        if (index < 0 || index >= parts.length || data.length == 0 || data.length > ShowPayloads.PART || index < parts.length - 1 && data.length != ShowPayloads.PART) {
            return false;
        }
        if (parts[index] == null) {
            parts[index] = data;
            received++;
        }
        return true;
    }

    public boolean full() {
        return received == parts.length;
    }

    public byte[] join() {
        int size = 0;
        for (byte[] part : parts) {
            size += part.length;
        }
        byte[] all = new byte[size];
        int at = 0;
        for (byte[] part : parts) {
            System.arraycopy(part, 0, all, at, part.length);
            at += part.length;
        }
        return all;
    }
}
