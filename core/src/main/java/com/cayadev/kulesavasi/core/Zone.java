package com.cayadev.kulesavasi.core;

/** Bir bloğun bulunduğu bölge. Sahibi olmayan bölgelerde {@code owner} boştur. */
public record Zone(ZoneType type, TeamColor owner) {
    public static final Zone NONE = new Zone(ZoneType.NONE, null);
    public static final Zone STRIP = new Zone(ZoneType.STRIP, null);
    public static final Zone STRIP_UNDERGROUND = new Zone(ZoneType.STRIP_UNDERGROUND, null);
    public static final Zone CENTER_LINE = new Zone(ZoneType.CENTER_LINE, null);
    public static final Zone MIDDLE_WALL = new Zone(ZoneType.MIDDLE_WALL, null);
    public static final Zone OUTER_WALL = new Zone(ZoneType.OUTER_WALL, null);
    public static final Zone ABOVE = new Zone(ZoneType.ABOVE, null);
    public static final Zone FLOOR = new Zone(ZoneType.FLOOR, null);
    public static final Zone OUTSIDE = new Zone(ZoneType.OUTSIDE, null);

    private static final Zone[] AREAS = new Zone[TeamColor.values().length];
    private static final Zone[] BUFFERS = new Zone[TeamColor.values().length];
    /** İki takımın tamponunun üst üste geldiği yer: kimse koyamaz. */
    public static final Zone CONTESTED_BUFFER = new Zone(ZoneType.BUFFER, null);

    static {
        for (TeamColor color : TeamColor.values()) {
            AREAS[color.ordinal()] = new Zone(ZoneType.TEAM_AREA, color);
            BUFFERS[color.ordinal()] = new Zone(ZoneType.BUFFER, color);
        }
    }

    public static Zone area(TeamColor owner) {
        return AREAS[owner.ordinal()];
    }

    public static Zone buffer(TeamColor owner) {
        return BUFFERS[owner.ordinal()];
    }

    public boolean ownedBy(TeamColor team) {
        return team != null && owner == team;
    }
}
