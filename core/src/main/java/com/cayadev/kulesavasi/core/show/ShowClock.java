package com.cayadev.kulesavasi.core.show;

/** Raunt sonu gösterisinin saati: önce bomba, sonra kazananların sahnesi. Süreler tick cinsindendir. */
public final class ShowClock {
    public enum Scene {
        BOMB, STAGE, OVER
    }

    private final int bombTicks;
    private final int stageTicks;
    private int elapsed;

    public ShowClock(int bombTicks, int stageTicks) {
        this(bombTicks, stageTicks, 0);
    }

    /** Sonradan gelen oyuncu gösteriye kaldığı yerden katılır. */
    public ShowClock(int bombTicks, int stageTicks, int elapsed) {
        this.bombTicks = Math.max(0, bombTicks);
        this.stageTicks = Math.max(0, stageTicks);
        this.elapsed = Math.max(0, elapsed);
    }

    public int bombTicks() {
        return bombTicks;
    }

    public int stageTicks() {
        return stageTicks;
    }

    public int total() {
        return bombTicks + stageTicks;
    }

    public int elapsed() {
        return elapsed;
    }

    public Scene scene() {
        return elapsed < bombTicks ? Scene.BOMB : elapsed < total() ? Scene.STAGE : Scene.OVER;
    }

    /** İçinde bulunulan sahnenin başından beri geçen süre. */
    public int inScene() {
        return scene() == Scene.BOMB ? elapsed : elapsed - bombTicks;
    }

    public void tick() {
        elapsed = Math.min(total(), elapsed + 1);
    }

    /** Bulunulan sahneyi atlar. */
    public void skip() {
        elapsed = elapsed < bombTicks ? bombTicks : total();
    }

    /** Sunucunun saatine uyar. */
    public void set(int now) {
        elapsed = Math.clamp(now, 0, total());
    }

    /** Atlamak için gereken oy: izleyenlerin hepsi. */
    public static boolean skips(int votes, int viewers) {
        return viewers > 0 && votes >= viewers;
    }
}
