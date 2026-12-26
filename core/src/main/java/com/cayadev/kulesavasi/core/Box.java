package com.cayadev.kulesavasi.core;

/** İki köşesi de dahil olan blok kutusu. */
public record Box(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
    public Box {
        if (minX > maxX || minY > maxY || minZ > maxZ) {
            throw new IllegalArgumentException("Köşeler ters: " + minX + "," + minY + "," + minZ + " - " + maxX + "," + maxY + "," + maxZ);
        }
    }

    public static Box ofCorners(int x1, int y1, int z1, int x2, int y2, int z2) {
        return new Box(Math.min(x1, x2), Math.min(y1, y2), Math.min(z1, z2),
                Math.max(x1, x2), Math.max(y1, y2), Math.max(z1, z2));
    }

    public boolean contains(int x, int y, int z) {
        return containsColumn(x, z) && y >= minY && y <= maxY;
    }

    public boolean containsColumn(int x, int z) {
        return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
    }

    /** Altı yönde de genişletir. */
    public Box expand(int amount) {
        return new Box(minX - amount, minY - amount, minZ - amount, maxX + amount, maxY + amount, maxZ + amount);
    }

    /** Yalnız yatayda genişletir. */
    public Box expandSides(int amount) {
        return new Box(minX - amount, minY, minZ - amount, maxX + amount, maxY, maxZ + amount);
    }

    public Box move(int dx, int dz) {
        return new Box(minX + dx, minY, minZ + dz, maxX + dx, maxY, maxZ + dz);
    }

    public boolean intersects(Box o) {
        return minX <= o.maxX && maxX >= o.minX && minY <= o.maxY && maxY >= o.minY && minZ <= o.maxZ && maxZ >= o.minZ;
    }

    public int sizeX() {
        return maxX - minX + 1;
    }

    public int sizeY() {
        return maxY - minY + 1;
    }

    public int sizeZ() {
        return maxZ - minZ + 1;
    }

    public long volume() {
        return (long) sizeX() * sizeY() * sizeZ();
    }

    public int centerX() {
        return Math.floorDiv(minX + maxX, 2);
    }

    public int centerZ() {
        return Math.floorDiv(minZ + maxZ, 2);
    }
}
