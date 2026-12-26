package com.cayadev.kulesavasi.core;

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

    /** Yapımda seçilen doğma yeri; seçilmediyse null. */
    public int[] spawn() {
        return spawn;
    }

    public void setSpawn(int x, int y, int z) {
        spawn = new int[] {x, y, z};
    }
}
