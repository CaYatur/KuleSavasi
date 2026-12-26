package com.cayadev.kulesavasi.core;

/** İki köşeyle tanıtılmış, bir takıma ait bölge. Tampon kutunun dışındadır. */
public record Region(String name, String world, Box box, TeamColor owner) {
    public Region withOwner(TeamColor newOwner) {
        return new Region(name, world, box, newOwner);
    }
}
