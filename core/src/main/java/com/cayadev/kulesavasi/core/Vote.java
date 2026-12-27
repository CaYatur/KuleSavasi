package com.cayadev.kulesavasi.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Takımların birlikte verdiği karar. Her takımın bir oyu vardır, sorulan bütün takımlar isterse geçer. */
public final class Vote {
    public enum Kind {
        /** Yasak bir eşyayı bu maçta serbest bırakmak. */
        ITEM,
        /** Serbest bir eşyayı bu maçta oylamayla yasaklamak. */
        BAN_ITEM,
        /** Yedeğe dönmek. */
        RESTORE,
        PAUSE,
        TRUCE,
        /** Uzatma. */
        TRUCE_LONGER,
        /** Dönmeyen takımı çekilmiş saymak. */
        FORFEIT,
        MOVE_PLAYER,
        /** Dışarıdan izleyiciye izin. */
        OUTSIDERS,
        /** Rakip takım onayıyla puan isteme (test/özel). */
        POINTS
    }

    private int id;
    private Kind kind;
    private TeamColor starter;
    private String payload;
    private int left;
    private Map<TeamColor, Boolean> answers = new LinkedHashMap<>();
    private List<TeamColor> asked = new ArrayList<>();

    @SuppressWarnings("unused")
    private Vote() {
    }

    Vote(int id, Kind kind, TeamColor starter, String payload, int ticks, List<TeamColor> asked) {
        this.id = id;
        this.kind = kind;
        this.starter = starter;
        this.payload = payload;
        this.left = ticks;
        this.asked = new ArrayList<>(asked);
        this.asked.remove(starter);
    }

    public int id() {
        return id;
    }

    public Kind kind() {
        return kind;
    }

    /** Oyu başlatan takım; sunucu başlattıysa null. */
    public TeamColor starter() {
        return starter;
    }

    public String payload() {
        return payload;
    }

    /** Kalan süre (tick). */
    public int left() {
        return left;
    }

    public List<TeamColor> asked() {
        return asked;
    }

    public Boolean answer(TeamColor team) {
        return answers.get(team);
    }

    boolean give(TeamColor team, boolean yes) {
        if (!asked.contains(team)) {
            return false;
        }
        answers.put(team, yes);
        return true;
    }

    boolean tick() {
        return --left <= 0;
    }

    boolean passed() {
        if (kind == Kind.POINTS) {
            return asked.isEmpty() || answers.containsValue(true);
        }
        for (TeamColor team : asked) {
            if (!Boolean.TRUE.equals(answers.get(team))) {
                return false;
            }
        }
        return true;
    }

    boolean rejected() {
        if (kind == Kind.POINTS) {
            return !asked.isEmpty() && asked.stream().allMatch(team -> Boolean.FALSE.equals(answers.get(team)));
        }
        return answers.containsValue(false);
    }
}
