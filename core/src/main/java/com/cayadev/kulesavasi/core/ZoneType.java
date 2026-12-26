package com.cayadev.kulesavasi.core;

public enum ZoneType {
    /** Hiçbir arenaya veya bölgeye ait değil. */
    NONE,
    /** Bir takımın alanı. */
    TEAM_AREA,
    /** Alanın çevresindeki tampon. */
    BUFFER,
    /** Tarafsız şerit, yer üstü. */
    STRIP,
    /** Tarafsız şeridin altı. */
    STRIP_UNDERGROUND,
    /** Ayakta duran orta duvar. */
    MIDDLE_WALL,
    OUTER_WALL,
    /** Yapı tavanının üstü. */
    ABOVE,
    /** Yer altının katman kayası tabanı. */
    FLOOR,
    /** Arena dünyasında, arenanın dışı. */
    OUTSIDE
}
