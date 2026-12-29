package com.cayadev.kulesavasi.core;

/** Kim, nerede, hangi aşamada, ne yapabilir. Bütün izin kararları buradan çıkar. */
public final class RuleEngine {
    private RuleEngine() {
    }

    /** Arena içindeki karar (varsayılan 1. raunt). */
    public static Reason checkArena(Phase phase, Actor actor, ActionType action, Zone zone) {
        return checkArena(phase, 1, actor, action, zone);
    }

    /** Arena içindeki karar (tamir raundunda tarafsız şerit düzenlemesini destekler). */
    public static Reason checkArena(Phase phase, int round, Actor actor, ActionType action, Zone zone) {
        if (actor.kind() == Actor.Kind.SYSTEM) {
            return Reason.ALLOWED;
        }
        if (actor.editor() && !phase.running()) {
            return Reason.ALLOWED;
        }
        Reason fixed = checkFixedParts(phase, zone);
        if (!fixed.allowed()) {
            return fixed;
        }
        return switch (actor.kind()) {
            case PLAYER -> checkPlayer(phase, round, actor, action, zone);
            case MACHINE -> checkMachine(phase, round, actor, zone);
            case PROJECTILE, EXPLOSION -> checkRemote(phase, actor, zone);
            case UNKNOWN, SYSTEM -> Reason.ALLOWED;
        };
    }

    /**
     * Arena dışında, iki köşeyle tanıtılmış bölgelerdeki karar.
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

    private static Reason checkFixedParts(Phase phase, Zone zone) {
        return switch (zone.type()) {
            // Yapım ve tamirde (BUILD) harita dışında deneme yapmak serbesttir.
            case OUTSIDE, NONE -> phase == Phase.BUILD ? Reason.ALLOWED : Reason.OUTSIDE_ARENA;
            case OUTER_WALL -> Reason.OUTER_WALL;
            case ABOVE -> Reason.TOO_HIGH;
            case FLOOR, CENTER_LINE -> Reason.ARENA_FLOOR;
            case MIDDLE_WALL -> Reason.MIDDLE_WALL;
            default -> Reason.ALLOWED;
        };
    }

    private static Reason checkPlayer(Phase phase, int round, Actor actor, ActionType action, Zone zone) {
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
                if (zone.type() == ZoneType.OUTSIDE || zone.type() == ZoneType.NONE) {
                    return Reason.ALLOWED;
                }
                if (zone.type() == ZoneType.TEAM_AREA) {
                    return zone.ownedBy(actor.team()) ? Reason.ALLOWED : Reason.ENEMY_AREA;
                }
                // Tamir aşamasında (round > 1) orta tarafsız şeritteki boşluklar kırılıp düzeltilebilir;
                // kırılmaz katman kayası orta çizgisi ve orta duvar checkFixedParts tarafından korunur.
                if (round > 1 && (zone.type() == ZoneType.STRIP || zone.type() == ZoneType.STRIP_UNDERGROUND)) {
                    return Reason.ALLOWED;
                }
                // Tampon rakibi uzak tutmak içindir: tamirde sahibine açık, rakibe kapalıdır. İlk yapımda alanın önü herkese kapalıdır.
                if (round > 1 && zone.type() == ZoneType.BUFFER) {
                    return zone.ownedBy(actor.team()) ? Reason.ALLOWED : Reason.ENEMY_BUFFER;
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
    private static Reason checkMachine(Phase phase, int round, Actor actor, Zone zone) {
        if (phase == Phase.LOBBY) {
            return Reason.MATCH_NOT_STARTED;
        }
        if (phase == Phase.BUILD && (zone.type() == ZoneType.OUTSIDE || zone.type() == ZoneType.NONE)) {
            return Reason.ALLOWED;
        }
        if (phase.confined()) {
            boolean open = zone.type() == ZoneType.TEAM_AREA || phase == Phase.BUILD && round > 1 && zone.type() == ZoneType.BUFFER;
            return open && zone.ownedBy(actor.team()) ? Reason.ALLOWED : Reason.ONLY_OWN_AREA;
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
            case BUILD -> zone.type() == ZoneType.OUTSIDE || zone.type() == ZoneType.NONE
                    || zone.type() == ZoneType.TEAM_AREA && zone.ownedBy(actor.team()) ? Reason.ALLOWED : Reason.ONLY_OWN_AREA;
            case LOBBY -> Reason.MATCH_NOT_STARTED;
            case COUNTDOWN, OPENING -> Reason.COUNTDOWN;
            case ENDED -> Reason.MATCH_ENDED;
        };
    }

    private static Reason enemy(Zone zone) {
        return zone.type() == ZoneType.BUFFER ? Reason.ENEMY_BUFFER : Reason.ENEMY_AREA;
    }

    /**
     * Oyuncu bu blokta durabilir mi.
     *
     * <p>0.8.0: Oyuncular arena sınırlarının dışına rahatça çıkıp yürüyebilir (blok koyma/kırma yasağı ve
     * yapımda rakip parça gizleme {@code Veil} korunur). Yalnız boşluğa düşme, yapımda uçuş tavanı üstü ve
     * yapımda doğrudan rakip takım alanının içi engellenir.
     */
    public static boolean mayStand(Phase phase, ArenaLayout layout, TeamColor team, int x, int y, int z) {
        if (y < layout.bottomY() - 1) {
            return false;
        }
        if (phase.confined()) {
            if (y > layout.flightTopY()) {
                return false;
            }
            Zone zone = layout.zoneAt(x, Math.min(y, layout.groundY() + 1), z, false);
            return zone.type() != ZoneType.TEAM_AREA || zone.ownedBy(team);
        }
        return true;
    }

    /** Yapım/tamir aşamasında özel TNT alımı/depolaması yasak mı? Savaşta her zaman serbesttir. */
    public static boolean isSpecialTntBlocked(Phase phase, boolean allowInBuild) {
        return phase == Phase.BUILD && !allowInBuild;
    }

    /** Yalnız savaş aşamalarında (OPENING / BATTLE) elle oyun modu değiştirme (F3+F4 / F3+N / /gamemode) kilitlidir; yapım ve tamirde serbesttir. */
    public static boolean isGameModeLocked(Phase phase, boolean inMatch) {
        return inMatch && (phase == Phase.OPENING || phase == Phase.BATTLE);
    }

    /** Tamir aşamasında (raunt > 1, BUILD fazı) onarım kiti anında onarım yapar. */
    public static boolean isInstantRepairPhase(Phase phase, int round) {
        return phase == Phase.BUILD && round > 1;
    }

    /** Oyuncu arena haritası dışında (OUTSIDE) mı? */
    public static boolean isOutsideMap(ArenaLayout layout, int x, int y, int z) {
        return layout.zoneAt(x, y, z, false).type() == ZoneType.OUTSIDE;
    }

    /**
     * Maç sürerken harita dışına çıkan oyuncu yere değdiğinde (veya zemin seviyesinin altına düştüğünde)
     * hasarsız biçimde kendi takımının doğma noktasına ışınlanmalıdır; havadayken geri çekilmez.
     */
    public static boolean shouldReturnOutsidePlayer(Phase phase, ArenaLayout layout, int x, double y, int z, boolean onGround) {
        return phase.running() && phase != Phase.BUILD && isOutsideMap(layout, x, (int) Math.floor(y), z) && (onGround || y < layout.groundY());
    }
}
