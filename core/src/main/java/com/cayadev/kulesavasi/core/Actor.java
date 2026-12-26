package com.cayadev.kulesavasi.core;

/**
 * Bir işlemi yapan taraf.
 *
 * @param kind   türü
 * @param team   takımı; yoksa null
 * @param alive  oyuncuysa maçta yaşıyor mu
 * @param editor maç dışında arena dünyasını düzenleyebilen kurucu mu
 */
public record Actor(Kind kind, TeamColor team, boolean alive, boolean editor) {
    public enum Kind {
        PLAYER,
        /** Piston, sıvı, fırlatıcı, ateş, blok saati gibi bir yerden çalışan düzenek. */
        MACHINE,
        /** Ok, ateş topu gibi atılan şeyler. */
        PROJECTILE,
        EXPLOSION,
        /** Kaynağı bilinmeyen değişiklik, örneğin sunucu komutu. */
        UNKNOWN,
        /** Modun kendi işleri. */
        SYSTEM
    }

    public static final Actor SYSTEM = new Actor(Kind.SYSTEM, null, true, false);
    public static final Actor UNKNOWN = new Actor(Kind.UNKNOWN, null, true, false);

    public static Actor player(TeamColor team, boolean alive) {
        return new Actor(Kind.PLAYER, team, alive, false);
    }

    public static Actor arenaEditor() {
        return new Actor(Kind.PLAYER, null, true, true);
    }

    public static Actor machine(TeamColor team) {
        return new Actor(Kind.MACHINE, team, true, false);
    }

    public static Actor projectile(TeamColor team) {
        return new Actor(Kind.PROJECTILE, team, true, false);
    }

    public static Actor explosion(TeamColor team) {
        return new Actor(Kind.EXPLOSION, team, true, false);
    }
}
