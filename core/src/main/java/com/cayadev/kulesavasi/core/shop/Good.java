package com.cayadev.kulesavasi.core.shop;

import java.util.Locale;

/** Savaş atölyesinin ürünleri. */
public enum Good {
    CLIP(Shelf.AMMO, 3, false, "kulesavasi:gun_clip"),
    ARROWS(Shelf.AMMO, 2, false, "minecraft:arrow"),
    MARK_ARROWS(Shelf.AMMO, 4, false, "minecraft:spectral_arrow"),
    SLOW_ARROWS(Shelf.AMMO, 4, false, "minecraft:tipped_arrow"),
    TNT(Shelf.AMMO, 4, false, "minecraft:tnt"),
    PUSH_TNT(Shelf.AMMO, 5, false, "kulesavasi:push_tnt"),
    SMOKE_TNT(Shelf.AMMO, 5, false, "kulesavasi:smoke_tnt"),
    FIRE_TNT(Shelf.AMMO, 6, false, "kulesavasi:fire_tnt"),
    BIG_TNT(Shelf.AMMO, 12, false, "kulesavasi:big_tnt"),
    BREACH_TNT(Shelf.AMMO, 150, false, "kulesavasi:breach_tnt"),

    APPLES(Shelf.SUPPORT, 6, false, "minecraft:golden_apple"),
    COVER(Shelf.SUPPORT, 5, false, "kulesavasi:pop_cover"),
    IRON_SET(Shelf.SUPPORT, 8, false, "minecraft:iron_chestplate"),
    SHIELD_REFILL(Shelf.SUPPORT, 4, false, "minecraft:shield"),
    REPAIR_KIT(Shelf.SUPPORT, 10, false, "kulesavasi:repair_kit"),
    QUICK_REVIVE(Shelf.SUPPORT, 8, false, "minecraft:glistering_melon_slice"),
    ARMOR_FIX(Shelf.SUPPORT, 10, false, "minecraft:anvil"),

    CLONE(Shelf.TACTIC, 8, false, "kulesavasi:clone_device"),
    TRAP_CORE(Shelf.TACTIC, 4, false, "kulesavasi:trap_core"),
    TRAP_CHARGE(Shelf.TACTIC, 6, false, "minecraft:redstone"),
    FAKE_STEPS(Shelf.TACTIC, 5, false, "minecraft:leather_boots"),
    GENERATOR_SPARE(Shelf.TACTIC, 12, false, "kulesavasi:generator"),
    FAKE_CRATE(Shelf.TACTIC, 10, false, "kulesavasi:supply_crate"),
    REVEAL(Shelf.TACTIC, 15, false, "minecraft:spyglass"),

    CANNON(Shelf.BIG, 60, true, "kulesavasi:siege_cannon"),
    SHELL(Shelf.BIG, 10, false, "minecraft:fire_charge"),
    GRAPPLE(Shelf.BIG, 40, true, "kulesavasi:grapple"),
    FORTRESS(Shelf.BIG, 70, true, "minecraft:obsidian"),
    LIFE(Shelf.BIG, 80, true, "minecraft:totem_of_undying");

    public enum Shelf {
        AMMO, SUPPORT, TACTIC, BIG;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private final Shelf shelf;
    private final int price;
    private final boolean once;
    private final String icon;

    Good(Shelf shelf, int price, boolean once, String icon) {
        this.shelf = shelf;
        this.price = price;
        this.once = once;
        this.icon = icon;
    }

    public Shelf shelf() {
        return shelf;
    }

    public int price() {
        return price;
    }

    /** Raunt başına bir kez satılır. */
    public boolean once() {
        return once;
    }

    public String icon() {
        return icon;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Good parse(String text) {
        for (Good good : values()) {
            if (good.key().equals(text)) {
                return good;
            }
        }
        return null;
    }
}
