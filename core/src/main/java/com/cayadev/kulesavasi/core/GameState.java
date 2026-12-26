package com.cayadev.kulesavasi.core;

/** Diske yazılan her şey. */
public final class GameState {
    public static final int VERSION = 1;

    private int version = VERSION;
    private Roster roster = Roster.withDefaults();
    private RegionBook regions = new RegionBook();
    private Match match;
    private int nextArena;

    public int version() {
        return version;
    }

    public Roster roster() {
        return roster;
    }

    public RegionBook regions() {
        return regions;
    }

    /** Şu anki maç; yoksa null. */
    public Match match() {
        return match;
    }

    public void setMatch(Match match) {
        this.match = match;
    }

    /** Her yeni arena boş bir yere kurulur, eskisi dünyada kalır. */
    public int takeArenaIndex() {
        return nextArena++;
    }
}
