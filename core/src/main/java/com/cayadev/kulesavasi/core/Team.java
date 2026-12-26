package com.cayadev.kulesavasi.core;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Kalıcı takım. Oyuncular kimlikle tutulur, sunucudan çıkan oyuncu takımda kalır. */
public final class Team {
    private TeamColor color;
    private String name;
    private Map<UUID, String> members = new LinkedHashMap<>();

    @SuppressWarnings("unused")
    private Team() {
    }

    public Team(TeamColor color, String name) {
        this.color = color;
        this.name = name;
    }

    public TeamColor color() {
        return color;
    }

    public String name() {
        return name;
    }

    /** Oyuncu kimliği ve son bilinen adı. */
    public Map<UUID, String> members() {
        return members;
    }
}
