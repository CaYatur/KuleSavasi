package com.cayadev.kulesavasi.core;

import java.util.UUID;

/** Bir oyuncunun maçtaki durumu. Çevrimdışı olmak ayrı bir bayraktır, durumu değiştirmez. */
public final class PlayerState {
    /** Sonraki adımlar buraya yere düşmüş, taşınan ve esir durumlarını ekler. */
    public enum Status {
        ALIVE, DEAD
    }

    private UUID id;
    private String name;
    private TeamColor team;
    Status status = Status.ALIVE;
    boolean online;
    boolean ready;
    int protection;
    int kills;
    int deaths;
    /** Başlangıç sandığının yeri; yoksa null. */
    int[] kitChest;
    boolean kitGiven;
    private int buildRound;
    private int battleRound;

    @SuppressWarnings("unused")
    private PlayerState() {
    }

    PlayerState(UUID id, String name, TeamColor team) {
        this.id = id;
        this.name = name;
        this.team = team;
    }

    public UUID id() {
        return id;
    }

    public String name() {
        return name;
    }

    public TeamColor team() {
        return team;
    }

    public Status status() {
        return status;
    }

    public boolean alive() {
        return status == Status.ALIVE;
    }

    public boolean online() {
        return online;
    }

    public boolean ready() {
        return ready;
    }

    /** Kalan koruma süresi. Korunan oyuncu hasar almaz, kendisi de vuramaz. */
    public int protection() {
        return protection;
    }

    public int kills() {
        return kills;
    }

    public int deaths() {
        return deaths;
    }

    public int[] kitChest() {
        return kitChest;
    }

    public void setKitChest(int x, int y, int z) {
        kitChest = new int[] {x, y, z};
    }

    public boolean kitGiven() {
        return kitGiven;
    }

    public void markKitGiven() {
        kitGiven = true;
    }

    /** Bu raundun yapımına hazırlandı mı; değilse işaretler. Çevrimdışı kalan oyuncu dönünce hazırlanır. */
    public boolean enterBuild(int round) {
        if (buildRound >= round) {
            return false;
        }
        buildRound = round;
        return true;
    }

    /** Bu raundun savaşına hazırlandı mı; değilse işaretler. */
    public boolean enterBattle(int round) {
        if (battleRound >= round) {
            return false;
        }
        battleRound = round;
        return true;
    }
}
