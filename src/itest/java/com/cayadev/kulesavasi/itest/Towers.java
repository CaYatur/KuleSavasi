package com.cayadev.kulesavasi.itest;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * README resimlerindeki maçın iki kulesi. Yalnız blok adları üretir, oyuna bağlı değildir; bloklar sunucuda
 * {@code setblock} ile konur. Konum: x ileri (şeride doğru artı), z yana, y zeminin üstü (1 ilk kat).
 */
final class Towers {
    /** Bir kulenin malzemeleri. */
    record Look(String wall, String wallAlt, String wallAlt2, String stairs, String slab, String fence, String pillar, String base, String wood, String woodStairs,
                String woodSlab, String log, String glass, String color, String door, int radius, int floors, boolean pointed) {
    }

    static final Look RED = new Look("stone_bricks", "cracked_stone_bricks", "mossy_stone_bricks", "stone_brick_stairs", "stone_brick_slab", "stone_brick_wall",
            "polished_andesite", "deepslate_bricks", "spruce_planks", "spruce_stairs", "spruce_slab", "spruce_log", "red_stained_glass", "red_concrete", "spruce_door", 8, 4, false);
    static final Look BLUE = new Look("deepslate_bricks", "cracked_deepslate_bricks", "deepslate_tiles", "deepslate_brick_stairs", "deepslate_brick_slab", "deepslate_brick_wall",
            "polished_diorite", "polished_blackstone_bricks", "birch_planks", "dark_oak_stairs", "birch_slab", "dark_oak_log", "blue_stained_glass", "blue_concrete", "dark_oak_door", 7, 5, true);

    private static final int FLOOR = 6;

    private final Look look;
    /** Dünyada ileri yönün işareti: kırmızı kule batıya (-1), mavi doğuya (+1) bakar. */
    private final int front;
    final Map<Long, String> blocks = new LinkedHashMap<>();

    private Towers(Look look, int front) {
        this.look = look;
        this.front = front;
    }

    static long pack(int x, int y, int z) {
        return (long) (x + 512) << 40 | (long) (y + 512) << 20 | z + 512;
    }

    static int[] unpack(long at) {
        return new int[] {(int) (at >> 40) - 512, (int) (at >> 20 & 0xFFFFF) - 512, (int) (at & 0xFFFFF) - 512};
    }

    /** @return kulenin ortasına göre dünya yönünde bloklar */
    static Map<Long, String> build(Look look, int front) {
        Towers tower = new Towers(look, front);
        tower.yard();
        tower.body();
        tower.top();
        tower.inside();
        return tower.blocks;
    }

    private void set(int x, int y, int z, String block) {
        blocks.put(pack(x * front, y, z), block);
    }

    private void set(int x, int y, int z, String block, String state) {
        set(x, y, z, block + "[" + state + "]");
    }

    /** İleri yöne göre verilen yönün dünyadaki adı. */
    private String side(int x, int z) {
        return x != 0 ? x * front > 0 ? "east" : "west" : z > 0 ? "south" : "north";
    }

    private String wall(int x, int y, int z) {
        int n = Math.floorMod(x * 7349 + y * 9151 + z * 6151 + x * z * 31 + y * z * 17, 100);
        return n < 72 ? look.wall : n < 87 ? look.wallAlt : look.wallAlt2;
    }

    private int height() {
        return look.floors * FLOOR + 1;
    }

    private void body() {
        int r = look.radius;
        for (int x = -r - 1; x <= r + 1; x++) {
            for (int z = -r - 1; z <= r + 1; z++) {
                int far = Math.max(Math.abs(x), Math.abs(z));
                boolean corner = Math.abs(x) >= r - 1 && Math.abs(z) >= r - 1;
                if (far == r + 1 && !corner) {
                    // Etek
                    set(x, 1, z, look.base);
                    set(x, 2, z, look.stairs, "facing=" + (Math.abs(x) > Math.abs(z) ? side(-Integer.signum(x), 0) : side(0, -Integer.signum(z))));
                }
                for (int y = 1; y <= height(); y++) {
                    if (corner) {
                        set(x, y, z, y <= 3 ? look.base : y % FLOOR == 1 ? look.pillar : wall(x, y, z));
                    } else if (far == r) {
                        set(x, y, z, y <= 3 ? look.base : y % FLOOR == 1 ? look.pillar : wall(x, y, z));
                    } else if (far < r) {
                        set(x, y, z, y > 1 && y % FLOOR == 1 ? look.wood : "air");
                    }
                }
                if (far < r) {
                    set(x, 0, z, look.wood);
                }
            }
        }
        // Pencereler
        for (int floor = 0; floor < look.floors; floor++) {
            int y = floor * FLOOR + 3;
            for (int along : new int[] {-4, 0, 4}) {
                for (int face = 0; face < 4; face++) {
                    int fx = face == 0 ? 1 : face == 1 ? -1 : 0;
                    int fz = face == 2 ? 1 : face == 3 ? -1 : 0;
                    if (floor == 0 && (face == 0 && along == 0)) {
                        continue;
                    }
                    int x = fx != 0 ? fx * r : along;
                    int z = fz != 0 ? fz * r : along;
                    int sx = fx == 0 ? 1 : 0;
                    int sz = fz == 0 ? 1 : 0;
                    for (int up = 1; up <= 2; up++) {
                        set(x, y + up, z, look.glass);
                    }
                    set(x + fx, y, z + fz, look.woodStairs, "half=top,facing=" + side(-fx, -fz));
                    set(x + fx, y + 3, z + fz, look.slab, "type=bottom");
                    for (int s : new int[] {-1, 1}) {
                        set(x + sx * s, y + 1, z + sz * s, look.log);
                        set(x + sx * s, y + 2, z + sz * s, look.log);
                    }
                }
            }
        }
        // Takım rengi flamalar
        for (int face = 0; face < 4; face++) {
            for (int along : new int[] {-2, 2}) {
                int fx = face == 0 ? 1 : face == 1 ? -1 : 0;
                int fz = face == 2 ? 1 : face == 3 ? -1 : 0;
                int from = height() - 8;
                for (int y = from; y < height() - 1; y++) {
                    set(fx != 0 ? fx * (r + 1) : along, y, fz != 0 ? fz * (r + 1) : along, y == from ? look.color.replace("concrete", "stained_glass_pane") : look.color.replace("concrete", "wool"));
                }
            }
        }
        // Kapı
        for (int z = -2; z <= 2; z++) {
            for (int y = 1; y <= 5; y++) {
                boolean hole = Math.abs(z) <= 1 && y <= 4 && !(y == 4 && Math.abs(z) == 1);
                set(r, y, z, hole ? "air" : look.pillar);
                set(r + 1, y, z, hole ? "air" : Math.abs(z) == 2 ? look.log : look.base);
            }
        }
        set(r, 4, 1, look.stairs, "half=top,facing=" + side(0, 1));
        set(r, 4, -1, look.stairs, "half=top,facing=" + side(0, -1));
        for (int z : new int[] {-3, 3}) {
            set(r + 2, 3, z, "wall_torch", "facing=" + side(1, 0));
            set(r + 1, 3, z, look.base);
        }
    }

    private void top() {
        int r = look.radius;
        int h = height();
        for (int x = -r - 2; x <= r + 2; x++) {
            for (int z = -r - 2; z <= r + 2; z++) {
                int ax = Math.abs(x);
                int az = Math.abs(z);
                int far = Math.max(ax, az);
                if (far == r + 2 && ax + az < 2 * r + 4) {
                    String in = ax >= az ? side(-Integer.signum(x), 0) : side(0, -Integer.signum(z));
                    set(x, h, z, look.stairs, "half=top,facing=" + in);
                    set(x, h + 1, z, look.wall);
                    set(x, h + 2, z, look.wall);
                    if (Math.floorMod(ax >= az ? z : x, 3) != 1) {
                        set(x, h + 3, z, look.wall);
                    }
                } else if (far <= r + 1) {
                    set(x, h + 1, z, far >= r ? look.pillar : look.wood);
                }
            }
        }
        for (int x : new int[] {-r - 1, r + 1}) {
            for (int z : new int[] {-r - 1, r + 1}) {
                set(x, h + 2, z, look.fence);
                set(x, h + 3, z, "lantern");
            }
        }
        // Çatı odası
        int c = 3;
        for (int y = h + 2; y <= h + 5; y++) {
            for (int x = -c; x <= c; x++) {
                for (int z = -c; z <= c; z++) {
                    int far = Math.max(Math.abs(x), Math.abs(z));
                    if (far == c) {
                        boolean corner = Math.abs(x) == c && Math.abs(z) == c;
                        boolean hole = Math.abs(z) <= 1 && x == c && y <= h + 4 || Math.min(Math.abs(x), Math.abs(z)) <= 1 && y == h + 4;
                        set(x, y, z, corner ? look.log : hole ? "air" : look.wood);
                    } else {
                        set(x, y, z, "air");
                    }
                }
            }
        }
        int steps = look.pointed ? 9 : 5;
        for (int step = 0; step < steps; step++) {
            int size = look.pointed ? c + 1 - step / 2 : c + 1 - step;
            for (int x = -size; x <= size; x++) {
                for (int z = -size; z <= size; z++) {
                    int far = Math.max(Math.abs(x), Math.abs(z));
                    if (far == size && size > 0) {
                        boolean edge = !look.pointed || step % 2 == 1;
                        String in = Math.abs(x) >= Math.abs(z) ? side(-Integer.signum(x), 0) : side(0, -Integer.signum(z));
                        set(x, h + 6 + step, z, edge ? look.woodStairs + "[facing=" + in + "]" : look.color.replace("concrete", "terracotta"));
                    } else if (size == 0) {
                        set(x, h + 6 + step, z, look.log);
                    }
                }
            }
        }
        int pole = h + 6 + steps;
        for (int y = 0; y < 6; y++) {
            set(0, pole + y, 0, look.fence);
        }
        for (int z = 1; z <= 4; z++) {
            for (int y = 3; y <= 5; y++) {
                set(0, pole + y, z, z == 4 && y == 4 ? "air" : look.color.replace("concrete", "wool"));
            }
        }
        set(0, h + 5, 0, "lantern", "hanging=true");
    }

    private void inside() {
        int r = look.radius;
        // Merdiven boşluğu
        for (int y = 1; y <= height() + 1; y++) {
            set(-r + 1, y, 0, "ladder", "facing=" + side(1, 0));
        }
        for (int floor = 0; floor < look.floors; floor++) {
            int y = floor * FLOOR + 1;
            for (int x : new int[] {-3, 3}) {
                for (int z : new int[] {-3, 3}) {
                    set(x, y + 5, z, "lantern", "hanging=true");
                }
            }
            if (floor > 0) {
                for (int z = -r + 2; z <= -r + 5; z++) {
                    set(-r + 1, y + 1, z, "bookshelf");
                    set(-r + 1, y + 2, z, "bookshelf");
                }
                set(r - 1, y + 1, -r + 1, "barrel", "facing=up");
                set(r - 1, y + 1, r - 1, "crafting_table");
            }
        }
        for (int x = -2; x <= r - 1; x++) {
            for (int z = -1; z <= 1; z++) {
                set(x, 1, z, look.color.replace("concrete", "carpet"));
            }
        }
        set(-3, 1, -r + 1, "chest", "facing=" + side(0, 1) + ",type=single");
        set(-1, 1, -r + 1, "chest", "facing=" + side(0, 1) + ",type=single");
        set(1, 1, -r + 1, "chest", "facing=" + side(0, 1) + ",type=single");
        // Zindan: arka köşede demir parmaklıklı oda
        for (int y = 1; y <= 4; y++) {
            for (int x = -r + 2; x <= -r + 6; x++) {
                set(x, y, r - 5, y == 4 ? look.log : "iron_bars");
            }
            for (int z = r - 5; z <= r - 1; z++) {
                set(-r + 6, y, z, y == 4 || z == r - 5 ? look.log : "iron_bars");
            }
        }
        set(-r + 2, 1, r - 5, look.base);
        set(-r + 3, 6, r - 3, "lantern", "hanging=true");
        set(-r + 5, 6, r - 1, "lantern", "hanging=true");
        set(-r + 2, 1, r - 1, "hay_block");
        set(-r + 2, 2, r - 1, "lantern");
    }

    private void yard() {
        int r = look.radius;
        int halfX = 15;
        int halfZ = 20;
        for (int x = -halfX; x <= halfX; x++) {
            for (int z = -halfZ; z <= halfZ; z++) {
                boolean edge = Math.abs(x) == halfX || Math.abs(z) == halfZ;
                if (edge) {
                    boolean gate = x == halfX && Math.abs(z) <= 2;
                    for (int y = 1; y <= 5; y++) {
                        if (!gate) {
                            set(x, y, z, y == 1 ? look.base : wall(x, y, z));
                        }
                    }
                    if (!gate && Math.floorMod(Math.abs(x) == halfX ? z : x, 2) == 0) {
                        set(x, 6, z, look.fence);
                    }
                } else if (Math.max(Math.abs(x), Math.abs(z)) > r + 1) {
                    int n = Math.floorMod(x * 5417 + z * 3571 + x * z * 13, 100);
                    if (Math.abs(z) <= 2 && x > 0) {
                        set(x, 0, z, n < 45 ? "gravel" : n < 75 ? "cobblestone" : "dirt_path");
                    } else if (n < 14) {
                        set(x, 1, z, "short_grass");
                    } else if (n < 17) {
                        set(x, 1, z, look == RED ? "poppy" : "cornflower");
                    }
                }
            }
        }
        // Kapı kuleleri ve köşe kuleleri
        for (int z : new int[] {-5, 5}) {
            turret(halfX, z, 2, 9);
        }
        for (int x : new int[] {-halfX, halfX}) {
            for (int z : new int[] {-halfZ, halfZ}) {
                turret(x, z, 2, 11);
            }
        }
        for (int z = -3; z <= 3; z++) {
            set(halfX, 6, z, look.log);
            set(halfX, 7, z, look.slab);
        }
        for (int z : new int[] {-10, 10}) {
            for (int y = 1; y <= 3; y++) {
                set(12, y, z, look.fence);
            }
            set(12, 4, z, "lantern");
        }
        for (int[] at : new int[][] {{12, -15}, {11, -15}, {12, -14}}) {
            set(at[0], 1, at[1], "hay_block");
        }
        set(12, 2, -15, "hay_block");
        tree(-12, 14);
        tree(-11, -14);
    }

    private void turret(int cx, int cz, int size, int top) {
        for (int x = -size; x <= size; x++) {
            for (int z = -size; z <= size; z++) {
                if (Math.abs(cx + x) > 17 || Math.abs(x) == size && Math.abs(z) == size) {
                    continue;
                }
                boolean rim = Math.max(Math.abs(x), Math.abs(z)) == size || Math.abs(x) + Math.abs(z) >= 2 * size - 1;
                for (int y = 1; y <= top; y++) {
                    set(cx + x, y, cz + z, y <= 2 ? look.base : y == top ? look.pillar : wall(cx + x, y, cz + z));
                }
                if (rim) {
                    set(cx + x, top + 1, cz + z, Math.floorMod(x + z, 2) == 0 ? look.wall : look.slab);
                }
            }
        }
        for (int y = 1; y <= 4; y++) {
            set(cx, top + y, cz, look.fence);
        }
        for (int z = 1; z <= 2; z++) {
            set(cx, top + 4, cz + z, look.color.replace("concrete", "wool"));
            set(cx, top + 3, cz + z, look.color.replace("concrete", "wool"));
        }
    }

    private void tree(int cx, int cz) {
        for (int y = 1; y <= 5; y++) {
            set(cx, y, cz, "oak_log");
        }
        for (int y = 4; y <= 7; y++) {
            int size = y <= 5 ? 2 : 1;
            for (int x = -size; x <= size; x++) {
                for (int z = -size; z <= size; z++) {
                    if ((x != 0 || z != 0 || y > 5) && !(Math.abs(x) == size && Math.abs(z) == size && (y + x) % 2 == 0)) {
                        set(cx + x, y, cz + z, "oak_leaves", "persistent=true");
                    }
                }
            }
        }
    }
}
