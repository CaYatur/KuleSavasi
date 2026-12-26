package com.cayadev.kulesavasi.core;

import java.util.ArrayList;
import java.util.List;

/** Eski eklentideki gibi elle tanıtılan bölgeler. */
public final class RegionBook {
    private List<Region> regions = new ArrayList<>();

    public enum Result {
        OK, NAME_TAKEN, OVERLAPS
    }

    public List<Region> regions() {
        return regions;
    }

    public Region byName(String name) {
        String wanted = Roster.fold(name);
        for (Region region : regions) {
            if (Roster.fold(region.name()).equals(wanted)) {
                return region;
            }
        }
        return null;
    }

    /** Başka takımın bölgesiyle kesişen bölge kurulamaz; yoksa sahibin kendi alanında engellenmesi mümkün olurdu. */
    public Result add(Region region) {
        if (byName(region.name()) != null) {
            return Result.NAME_TAKEN;
        }
        for (Region other : regions) {
            if (other.world().equals(region.world()) && other.owner() != region.owner() && other.box().intersects(region.box())) {
                return Result.OVERLAPS;
            }
        }
        regions.add(region);
        return Result.OK;
    }

    public boolean remove(String name) {
        Region region = byName(name);
        return region != null && regions.remove(region);
    }

    public Result transfer(String name, TeamColor owner) {
        Region region = byName(name);
        regions.remove(region);
        Result result = add(region.withOwner(owner));
        if (result != Result.OK) {
            regions.add(region);
        }
        return result;
    }

    public void removeOwnedBy(TeamColor owner) {
        regions.removeIf(region -> region.owner() == owner);
    }

    public Region at(String world, int x, int y, int z) {
        for (Region region : regions) {
            if (region.world().equals(world) && region.box().contains(x, y, z)) {
                return region;
            }
        }
        return null;
    }

    /** Önce alanın kendisine, sonra tampona bakılır. Sonuç bölgelerin eklenme sırasına bağlı değildir. */
    public Zone zoneAt(String world, int x, int y, int z, int buffer) {
        TeamColor bufferOwner = null;
        boolean contested = false;
        for (Region region : regions) {
            if (!region.world().equals(world)) {
                continue;
            }
            Box box = region.box();
            if (box.contains(x, y, z)) {
                return Zone.area(region.owner());
            }
            if (x >= box.minX() - buffer && x <= box.maxX() + buffer
                    && y >= box.minY() - buffer && y <= box.maxY() + buffer
                    && z >= box.minZ() - buffer && z <= box.maxZ() + buffer) {
                if (bufferOwner != null && bufferOwner != region.owner()) {
                    contested = true;
                }
                bufferOwner = region.owner();
            }
        }
        if (contested) {
            return Zone.CONTESTED_BUFFER;
        }
        return bufferOwner == null ? Zone.NONE : Zone.buffer(bufferOwner);
    }
}
