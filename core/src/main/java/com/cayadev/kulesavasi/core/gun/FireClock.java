package com.cayadev.kulesavasi.core.gun;

/**
 * Bir silahın atış saati. Küsuratı taşır: 1,82 tick aralıklı silah 2, 2, 2, 1... diye atar, yuvarlanmaz.
 * İstemci ve sunucu aynı sınıfı kullanır; sunucu ağ dalgalanması için pay bırakır.
 */
public final class FireClock {
    /** Sunucunun erken gelen atışa tanıdığı pay (tick). */
    public static final double SERVER_EARLY = 2.0;
    /**
     * Geç gelen atışların sırasını koruduğu süre (tick). Ağ yarım saniye takılınca biriken atışlar birlikte gelir;
     * hepsi kendi sırasına yazılır, hiçbiri yutulmaz. Ortalama hız yine aşılamaz.
     */
    public static final double SERVER_LATE = 14.0;

    private final double early;
    private final double late;
    private double next = Double.NEGATIVE_INFINITY;

    private FireClock(double early, double late) {
        this.early = early;
        this.late = late;
    }

    public static FireClock client() {
        return new FireClock(0.0, 1.0);
    }

    public static FireClock server() {
        return new FireClock(SERVER_EARLY, SERVER_LATE);
    }

    public boolean ready(double now) {
        return now >= next - early;
    }

    /** Hazır olmaya kalan süre; hazırsa 0. */
    public double wait(double now) {
        return Math.max(0.0, next - early - now);
    }

    public void fired(double now, double interval) {
        // Sunucuda ilk atış da gecikmiş olabilir: ardından gelenlere yer kalsın diye saat payı kadar geriden başlar.
        double base = now - next < late ? next : early > 0 ? now - late : now;
        next = base + interval;
    }

    public void delay(double now, double ticks) {
        next = Math.max(next, now + ticks);
    }

    public void reset() {
        next = Double.NEGATIVE_INFINITY;
    }
}
