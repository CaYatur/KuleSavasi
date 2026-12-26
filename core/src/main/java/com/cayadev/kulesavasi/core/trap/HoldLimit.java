package com.cayadev.kulesavasi.core.trap;

/** Tutan etkilerin toplam sınırı: arka arkaya en çok 5 saniye, sonra 15 saniye hiç tutulamaz. */
public final class HoldLimit {
    public static final int MAX = 100;
    public static final int FREE = 300;

    private int used;
    private long until;
    private long freeUntil;

    /**
     * Tutma isteği.
     *
     * @return gerçekten tutulacak süre; tutulamıyorsa 0
     */
    public int take(int ticks, long now) {
        if (now < freeUntil) {
            return 0;
        }
        if (now > until) {
            // Önceki tutma bitmiş; aradan geçen süre sayımı siler.
            used = 0;
        }
        long start = Math.max(now, until);
        int allowed = Math.min(ticks, MAX - used);
        if (allowed <= 0) {
            return 0;
        }
        used += allowed;
        until = start + allowed;
        if (used >= MAX) {
            freeUntil = until + FREE;
        }
        return allowed;
    }
}
