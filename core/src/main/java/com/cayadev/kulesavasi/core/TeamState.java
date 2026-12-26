package com.cayadev.kulesavasi.core;

import com.cayadev.kulesavasi.core.shop.Good;
import com.cayadev.kulesavasi.core.shop.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Bir takımın maçtaki durumu. */
public final class TeamState {
    private TeamColor color;
    private String name;
    private int slot;
    int lives;
    boolean eliminated;
    /** Ayakta kimse yokken geçen süre. */
    int emptyTicks;
    int[] spawn;
    /** Havuzun tavanı: raundun başındaki hak sayısı. */
    int cap;
    int wins;
    /** Dönmediği için çekilmiş sayıldı; sonraki rauntlarda da oynamaz. */
    boolean withdrawn;
    boolean lastStandUsed;
    /** Durdurmadan sonra devam etmeye hazır mı. */
    boolean resumeReady;
    /** Jeneratörün kapalı kalacağı süre; çalışıyorsa 0. */
    int generatorDown;
    /** Yeniden bozulamayacağı süre. */
    int generatorSafe;
    int generatorWork;
    /** Atölye kasası, yolu ve bu rauntta alınan tek seferlikler. */
    int points;
    Path path;
    int tier;
    private List<Good> bought = new ArrayList<>();
    /** Bozulunca jeneratörü hemen açan yedekler. */
    int spares;
    /** Kuleyi patlamadan koruyan süre. */
    int fortress;
    /** Bu rauntta ikili ateşkes yaptı mı. */
    boolean pairTruce;
    /** Bu rauntta kalan özel patlayıcılar. */
    private Map<Blast, Integer> blasts = new EnumMap<>(Blast.class);
    private Map<PostKind, int[]> posts = new EnumMap<>(PostKind.class);

    @SuppressWarnings("unused")
    private TeamState() {
    }

    TeamState(TeamColor color, String name, int slot) {
        this.color = color;
        this.name = name;
        this.slot = slot;
    }

    public TeamColor color() {
        return color;
    }

    public String name() {
        return name;
    }

    public int slot() {
        return slot;
    }

    public int lives() {
        return lives;
    }

    public boolean eliminated() {
        return eliminated;
    }

    public int cap() {
        return cap;
    }

    public int wins() {
        return wins;
    }

    public boolean withdrawn() {
        return withdrawn;
    }

    public boolean resumeReady() {
        return resumeReady;
    }

    /** Görev bloğunun yeri; konmadıysa null. */
    public int[] post(PostKind kind) {
        return posts.get(kind);
    }

    public void setPost(PostKind kind, int[] pos) {
        if (pos == null) {
            posts.remove(kind);
        } else {
            posts.put(kind, pos);
        }
    }

    public int points() {
        return points;
    }

    public Path path() {
        return path;
    }

    public int tier() {
        return tier;
    }

    /** Takım bu yolun verilen basamağını açtı mı. */
    public boolean has(Path wanted, int step) {
        return path == wanted && tier >= step;
    }

    public boolean bought(Good good) {
        return bought.contains(good);
    }

    void buy(Good good) {
        if (good.once()) {
            bought.add(good);
        }
    }

    public int spares() {
        return spares;
    }

    public void addSpare() {
        spares++;
    }

    public int fortress() {
        return fortress;
    }

    public void fortify(int ticks) {
        fortress = ticks;
    }

    public int generatorDown() {
        return generatorDown;
    }

    public int generatorSafe() {
        return generatorSafe;
    }

    /** Bozma veya onarma ilerlemesi (tick). */
    public int generatorWork() {
        return generatorWork;
    }

    void startRound(Rules rules) {
        generatorDown = 0;
        generatorSafe = 0;
        generatorWork = 0;
        spares = 0;
        fortress = 0;
        blasts.put(Blast.BIG, rules.bigBlasts);
        blasts.put(Blast.FIRE, rules.fireBlasts);
    }

    /** Raunt arası: kasanın azı geçer, yol sıfırlanır. */
    void closeShop(int carry) {
        points = Math.min(points, carry);
        path = null;
        tier = 0;
        bought.clear();
        pairTruce = false;
    }

    /** Sayılı patlayıcıdan bir hak düşer; sayılı değilse hep true. */
    public boolean useBlast(Blast kind, Rules rules) {
        if (kind != Blast.BIG && kind != Blast.FIRE) {
            return true;
        }
        int left = blastsLeft(kind, rules);
        if (left <= 0) {
            return false;
        }
        blasts.put(kind, left - 1);
        return true;
    }

    public int blastsLeft(Blast kind, Rules rules) {
        return blasts.getOrDefault(kind, kind == Blast.BIG ? rules.bigBlasts : rules.fireBlasts);
    }

    public void addBlasts(Blast kind, int amount, Rules rules) {
        blasts.put(kind, blastsLeft(kind, rules) + amount);
    }

    void gain(int amount) {
        lives = Math.max(lives, Math.min(cap, lives + amount));
    }

    /** Yapımda seçilen doğma yeri; seçilmediyse null. */
    public int[] spawn() {
        return spawn;
    }

    public void setSpawn(int x, int y, int z) {
        spawn = new int[] {x, y, z};
    }
}
