package com.cayadev.kulesavasi.core.gun;

/**
 * Bir silahın atış saati. Küsuratı taşır: 1,82 tick aralıklı silah 2, 2, 2, 1... diye atar, yuvarlanmaz.
 * İstemci ve sunucu aynı sınıfı kullanır; sunucu ağ dalgalanması için pay bırakır.
 */
public final class FireClock {
    /** Sunucunun erken gelen atışa tanıdığı pay (tick). */
    public static final double SERVER_EARLY = 2.0;
    public static final double SERVER_LATE = 3.0;
    /**
     * Ağ yarım saniye takılınca biriken atışlar birlikte gelir. Sırası gelmemiş olanlar yutulmaz, bu süre kadar bekletilip
     * silahın kendi hızında atılır; hız hiçbir durumda aşılamaz.
     */
    public static final double HOLD = 14.0;

    private final double early;
    private final double late;
    private double next = Double.NEGATIVE_INFINITY;
    private int held;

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
        double base = now - next < late ? next : now;
        next = base + interval;
    }

    /** Sırası gelmemiş atışı bekletir. Çok erkense veya sıra doluysa almaz. */
    public boolean hold(double now, double interval) {
        if (wait(now) + held * interval > HOLD) {
            return false;
        }
        held++;
        return true;
    }

    /** Bekleyen atışın sırası geldiyse onu düşer. */
    public boolean release(double now) {
        if (held <= 0 || !ready(now)) {
            return false;
        }
        held--;
        return true;
    }

    public void drop() {
        held = 0;
    }

    public void delay(double now, double ticks) {
        next = Math.max(next, now + ticks);
    }

    public void reset() {
        held = 0;
        next = Double.NEGATIVE_INFINITY;
    }
}
