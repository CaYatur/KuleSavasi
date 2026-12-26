package com.cayadev.kulesavasi.core;

import java.util.UUID;

/** Taşınan görev eşyası: ölenin künyesi veya takımın sancağı. Oyuncunun envanterinde yer tutmaz. */
public final class Relic {
    public enum Kind {
        TAG, BANNER
    }

    public enum State {
        /** Sancak yerinde. */
        HOME,
        CARRIED,
        /** Yerde, x y z noktasında. */
        DROPPED,
        /** Sancak rakip üsse götürüldü, bir süre yok. */
        AWAY
    }

    private Kind kind;
    private TeamColor owner;
    private UUID player;
    State state;
    UUID carrier;
    double x;
    double y;
    double z;
    int left;

    @SuppressWarnings("unused")
    private Relic() {
    }

    Relic(Kind kind, TeamColor owner, UUID player, State state) {
        this.kind = kind;
        this.owner = owner;
        this.player = player;
        this.state = state;
    }

    public Kind kind() {
        return kind;
    }

    public TeamColor owner() {
        return owner;
    }

    /** Künyenin sahibi; sancakta null. */
    public UUID player() {
        return player;
    }

    public State state() {
        return state;
    }

    public UUID carrier() {
        return carrier;
    }

    public double x() {
        return x;
    }

    public double y() {
        return y;
    }

    public double z() {
        return z;
    }

    /** Künyenin ömrü, düşen veya götürülen sancağın dönüşü (tick). */
    public int left() {
        return left;
    }

    void drop(double atX, double atY, double atZ) {
        state = State.DROPPED;
        carrier = null;
        x = atX;
        y = atY;
        z = atZ;
    }
}
