package com.cayadev.kulesavasi.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.UUID;

/** Bütün takımlar. Her rengin en çok bir takımı olur. */
public final class Roster {
    private List<Team> teams = new ArrayList<>();

    public static Roster withDefaults() {
        Roster roster = new Roster();
        roster.ensureTeams(2);
        return roster;
    }

    /** En az count (2..8) farklı renkte takım olmasını sağlar; eksik renkleri sırayla açar. */
    public int ensureTeams(int count) {
        int target = Math.clamp(count, 2, TeamColor.values().length);
        int added = 0;
        for (TeamColor color : TeamColor.values()) {
            if (teams.size() >= target) {
                break;
            }
            if (byColor(color) == null) {
                String name = color.defaultName();
                int suffix = 2;
                while (byName(name) != null) {
                    name = color.defaultName() + " " + suffix++;
                }
                if (create(name, color) != null) {
                    added++;
                }
            }
        }
        return added;
    }

    public List<Team> teams() {
        return teams;
    }

    /** Ad veya renk kullanılıyorsa null döner. */
    public Team create(String name, TeamColor color) {
        if (name.isBlank() || byColor(color) != null || byName(name) != null) {
            return null;
        }
        Team team = new Team(color, name.strip());
        teams.add(team);
        return team;
    }

    public boolean delete(TeamColor color) {
        return teams.removeIf(team -> team.color() == color);
    }

    public Team byColor(TeamColor color) {
        for (Team team : teams) {
            if (team.color() == color) {
                return team;
            }
        }
        return null;
    }

    public Team byName(String name) {
        String wanted = fold(name);
        for (Team team : teams) {
            if (fold(team.name()).equals(wanted)) {
                return team;
            }
        }
        return null;
    }

    /** Takım adını, renk anahtarını veya eski İngilizce renk adını kabul eder. */
    public Team find(String text) {
        Team byName = byName(text);
        return byName != null ? byName : TeamColor.parse(text).map(this::byColor).orElse(null);
    }

    public Team teamOf(UUID player) {
        for (Team team : teams) {
            if (team.members().containsKey(player)) {
                return team;
            }
        }
        return null;
    }

    public void join(UUID player, String playerName, Team team) {
        leave(player);
        team.members().put(player, playerName);
    }

    public Team leave(UUID player) {
        Team team = teamOf(player);
        if (team != null) {
            team.members().remove(player);
        }
        return team;
    }

    /**
     * Kayıtlı üyeyi adı (büyük-küçük harf önemsiz) veya UUID metniyle bulur; çevrimdışı üyeler de bulunur.
     * Yoksa null döner.
     */
    public UUID memberId(String text) {
        String wanted = text.strip();
        UUID byId = null;
        try {
            byId = UUID.fromString(wanted);
        } catch (IllegalArgumentException ignored) {
            // ad verilmiş
        }
        for (Team team : teams) {
            for (Map.Entry<UUID, String> member : team.members().entrySet()) {
                if (member.getKey().equals(byId) || member.getValue().equalsIgnoreCase(wanted)) {
                    return member.getKey();
                }
            }
        }
        return null;
    }

    /** Bütün takımlardaki kayıtlı üye adları, çevrimdışılar dahil. */
    public List<String> memberNames() {
        List<String> names = new ArrayList<>();
        for (Team team : teams) {
            names.addAll(team.members().values());
        }
        return names;
    }

    /** Türkçe büyük-küçük harfleri ve noktasız ı'yı eşitler. */
    static String fold(String text) {
        return text.strip().toLowerCase(Locale.forLanguageTag("tr"))
                .replace('ı', 'i').replace('ş', 's').replace('ğ', 'g')
                .replace('ü', 'u').replace('ö', 'o').replace('ç', 'c');
    }
}
