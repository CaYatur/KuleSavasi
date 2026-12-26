package com.cayadev.kulesavasi.core;

import java.util.Locale;

/** Bir işlemin sonucu. İzin dışındaki her değer oyuncuya nedeni olarak gösterilir. */
public enum Reason {
    ALLOWED,
    NOT_IN_MATCH,
    NOT_IN_TEAM,
    DEAD,
    MATCH_NOT_STARTED,
    MATCH_ENDED,
    COUNTDOWN,
    ONLY_OWN_AREA,
    ENEMY_AREA,
    ENEMY_BUFFER,
    MIDDLE_WALL,
    OUTER_WALL,
    TOO_HIGH,
    ARENA_FLOOR,
    OUTSIDE_ARENA,
    KIT_CHEST,
    /** Yerde veya esir. */
    DOWN,
    PAUSED,
    ONE_PER_TEAM,
    POST_IN_BUILD,
    TOO_MANY_CORES,
    TRUCE,
    /** Kule koruması açık. */
    FORTRESS,
    OWN_AREA_ONLY,
    /** Arşivde yalnız gezilir. */
    MUSEUM,
    /** Eşya kilidi tuzağı. */
    ITEM_LOCKED,
    BANNED,
    BANNED_EXPLOSION,
    BANNED_TELEPORT,
    BANNED_COMMAND,
    /** Yedek geri yükleniyor. */
    RESTORING;

    public boolean allowed() {
        return this == ALLOWED;
    }

    public String key() {
        return "kulesavasi.reason." + name().toLowerCase(Locale.ROOT);
    }
}
