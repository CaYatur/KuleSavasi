package com.cayadev.kulesavasi.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/** Diske yazılan her şey. */
public final class GameState {
    public static final int VERSION = 1;

    private int version = VERSION;
    private Roster roster = Roster.withDefaults();
    private RegionBook regions = new RegionBook();
    private Match match;
    private int nextArena;
    private BanList bans = new BanList();
    private Map<String, BanList> profiles = new TreeMap<>();
    /** Çevrimdışıyken geri yüklenen oyuncular: kimlik ve yedeğin adı. */
    private Map<UUID, String> waitingRestore = new HashMap<>();
    /** Tuzakların geçici olarak değiştirdiği bloklar. */
    private List<TempBlock> temps = new ArrayList<>();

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

    public BanList bans() {
        return bans;
    }

    public void setBans(BanList next) {
        bans = next;
    }

    public Map<String, BanList> profiles() {
        return profiles;
    }

    public Map<UUID, String> waitingRestore() {
        return waitingRestore;
    }

    public List<TempBlock> temps() {
        return temps;
    }

    public int arenaCount() {
        return nextArena;
    }

    /** Her yeni arena boş bir yere kurulur, eskisi dünyada kalır. */
    public int takeArenaIndex() {
        return nextArena++;
    }
}
