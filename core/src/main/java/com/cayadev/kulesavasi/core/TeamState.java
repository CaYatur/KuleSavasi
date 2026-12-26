package com.cayadev.kulesavasi.core;

import java.util.EnumMap;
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
