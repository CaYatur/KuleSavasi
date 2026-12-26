package com.cayadev.kulesavasi.core;

/** Kim, nerede, hangi aşamada, ne yapabilir. Bütün izin kararları buradan çıkar. */
public final class RuleEngine {
    private RuleEngine() {
    }

    /** Arena içindeki karar. */
    public static Reason checkArena(Phase phase, Actor actor, ActionType action, Zone zone) {
        if (actor.kind() == Actor.Kind.SYSTEM) {
            return Reason.ALLOWED;
        }
        if (actor.editor() && !phase.running()) {
            return Reason.ALLOWED;
        }
        Reason fixed = checkFixedParts(zone);
        if (!fixed.allowed()) {
            return fixed;
        }
        return switch (actor.kind()) {
            case PLAYER -> checkPlayer(phase, actor, action, zone);
            case MACHINE -> checkMachine(phase, actor, zone);
            case PROJECTILE, EXPLOSION -> checkRemote(phase, actor, zone);
            case UNKNOWN, SYSTEM -> Reason.ALLOWED;
        };
    }

    /**
     * Arena dışında, iki köşeyle tanıtılmış bölgelerdeki karar. Eski eklentinin kurallarıdır:
     * bölgede ve tamponunda yalnız sahibi koyar ve kırar, sandık ve kapı herkese açıktır.
     */
    public static Reason checkRegion(Actor actor, ActionType action, Zone zone) {
        if (zone.type() == ZoneType.NONE || actor.editor()) {
            return Reason.ALLOWED;
        }
        return switch (actor.kind()) {
            case SYSTEM, UNKNOWN, PROJECTILE, EXPLOSION -> Reason.ALLOWED;
            case PLAYER -> {
                if (action == ActionType.INTERACT || action == ActionType.FLUID_TAKE || zone.ownedBy(actor.team())) {
                    yield Reason.ALLOWED;
                }
                yield actor.team() == null ? Reason.NOT_IN_TEAM : enemy(zone);
            }
            case MACHINE -> zone.ownedBy(actor.team()) ? Reason.ALLOWED : enemy(zone);
        };
    }

    private static Reason checkFixedParts(Zone zone) {
        return switch (zone.type()) {
            case OUTSIDE, NONE -> Reason.OUTSIDE_ARENA;
            case OUTER_WALL -> Reason.OUTER_WALL;
            case ABOVE -> Reason.TOO_HIGH;
            case FLOOR -> Reason.ARENA_FLOOR;
            case MIDDLE_WALL -> Reason.MIDDLE_WALL;
            default -> Reason.ALLOWED;
        };
    }

    private static Reason checkPlayer(Phase phase, Actor actor, ActionType action, Zone zone) {
        if (actor.team() == null) {
            return Reason.NOT_IN_MATCH;
        }
        if (!actor.alive()) {
            return Reason.DEAD;
        }
        switch (phase) {
            case LOBBY:
                return Reason.MATCH_NOT_STARTED;
            case BUILD:
                if (zone.type() == ZoneType.TEAM_AREA) {
                    return zone.ownedBy(actor.team()) ? Reason.ALLOWED : Reason.ENEMY_AREA;
                }
                return Reason.ONLY_OWN_AREA;
            case COUNTDOWN:
            case OPENING:
                return Reason.COUNTDOWN;
            case BATTLE:
                if (zone.type() == ZoneType.STRIP || zone.type() == ZoneType.STRIP_UNDERGROUND || zone.ownedBy(actor.team())) {
                    return Reason.ALLOWED;
                }
                // Rakibin sandığı, kapısı ve şalteri açıktır; suyu ve lavı boş kovayla alınabilir.
                if (action == ActionType.INTERACT || action == ActionType.FLUID_TAKE) {
                    return Reason.ALLOWED;
                }
                return enemy(zone);
            case ENDED:
            default:
                return action == ActionType.INTERACT ? Reason.ALLOWED : Reason.MATCH_ENDED;
        }
    }

    /** Düzenek, çalıştığı yerin sahibi adına iş yapar. Rakip alana uzanamaz. */
    private static Reason checkMachine(Phase phase, Actor actor, Zone zone) {
        if (phase == Phase.LOBBY) {
            return Reason.MATCH_NOT_STARTED;
        }
        if (phase.confined()) {
            return zone.type() == ZoneType.TEAM_AREA && zone.ownedBy(actor.team()) ? Reason.ALLOWED : Reason.ONLY_OWN_AREA;
        }
        if (zone.type() == ZoneType.STRIP || zone.type() == ZoneType.STRIP_UNDERGROUND || zone.ownedBy(actor.team())) {
            return Reason.ALLOWED;
        }
        return enemy(zone);
    }

    /** Kendi alanından atılan TNT, ok ve benzeri savaşta rakip alanda etkilidir. */
    private static Reason checkRemote(Phase phase, Actor actor, Zone zone) {
        return switch (phase) {
            case BATTLE -> Reason.ALLOWED;
            case BUILD -> zone.type() == ZoneType.TEAM_AREA && zone.ownedBy(actor.team()) ? Reason.ALLOWED : Reason.ONLY_OWN_AREA;
            case LOBBY -> Reason.MATCH_NOT_STARTED;
            case COUNTDOWN, OPENING -> Reason.COUNTDOWN;
            case ENDED -> Reason.MATCH_ENDED;
        };
    }

    private static Reason enemy(Zone zone) {
        return zone.type() == ZoneType.BUFFER ? Reason.ENEMY_BUFFER : Reason.ENEMY_AREA;
    }

    /** Oyuncu bu blokta durabilir mi. Durmaması gerekiyorsa son geçerli yerine alınır. */
    public static boolean mayStand(Phase phase, ArenaLayout layout, TeamColor team, int x, int y, int z) {
        if (phase.confined()) {
            int slot = layout.slotOf(team);
            return slot >= 0 && layout.area(slot).containsColumn(x, z)
                    && y >= layout.bottomY() - 1 && y <= layout.flightTopY();
        }
        return layout.inner().containsColumn(x, z) && y >= layout.bottomY() - 1;
    }
}
