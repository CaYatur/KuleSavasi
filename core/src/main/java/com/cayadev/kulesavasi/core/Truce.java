package com.cayadev.kulesavasi.core;

import java.util.ArrayList;
import java.util.List;

/** Takımlar arasında süreli barış. */
public final class Truce {
    private List<TeamColor> teams = new ArrayList<>();
    int left;

    @SuppressWarnings("unused")
    private Truce() {
    }

    Truce(List<TeamColor> teams, int left) {
        this.teams = new ArrayList<>(teams);
        this.left = left;
    }

    public List<TeamColor> teams() {
        return teams;
    }

    public int left() {
        return left;
    }

    boolean binds(TeamColor one, TeamColor other) {
        return one != other && teams.contains(one) && teams.contains(other);
    }
}
