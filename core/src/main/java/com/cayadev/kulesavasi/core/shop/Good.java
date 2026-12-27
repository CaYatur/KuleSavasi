package com.cayadev.kulesavasi.core.shop;

import java.util.Locale;

/** Savaş atölyesinin ürünleri. */
public enum Good {
    CLIP(Shelf.AMMO, 3, false, "kulesavasi:gun_clip"),
    ARROWS(Shelf.AMMO, 2, false, "minecraft:arrow"),
    MARK_ARROWS(Shelf.AMMO, 4, false, "minecraft:spectral_arrow"),
    SLOW_ARROWS(Shelf.AMMO, 4, false, "minecraft:tipped_arrow"),
    FRAG_GRENADE(Shelf.AMMO, 8, false, "kulesavasi:frag_grenade"),
    SMOKE_GRENADE(Shelf.AMMO, 6, false, "kulesavasi:smoke_grenade"),
    FLASHBANG(Shelf.AMMO, 6, false, "kulesavasi:flashbang"),
    MOLOTOV(Shelf.AMMO, 8, false, "kulesavasi:molotov"),
    RPG_ROCKET(Shelf.AMMO, 18, false, "kulesavasi:rpg_rocket"),
    TNT(Shelf.AMMO, 4, false, "minecraft:tnt"),
    PUSH_TNT(Shelf.AMMO, 5, false, "kulesavasi:push_tnt"),
    SMOKE_TNT(Shelf.AMMO, 5, false, "kulesavasi:smoke_tnt"),
    FIRE_TNT(Shelf.AMMO, 6, false, "kulesavasi:fire_tnt"),
    BIG_TNT(Shelf.AMMO, 12, false, "kulesavasi:big_tnt"),
    BREACH_TNT(Shelf.AMMO, 150, false, "kulesavasi:breach_tnt"),

    APPLES(Shelf.SUPPORT, 6, false, "minecraft:golden_apple"),
    ARMOR_PLATE(Shelf.SUPPORT, 6, false, "kulesavasi:armor_plate"),
    COVER(Shelf.SUPPORT, 5, false, "kulesavasi:pop_cover"),
    IRON_SET(Shelf.SUPPORT, 8, false, "minecraft:iron_chestplate"),
    SHIELD_REFILL(Shelf.SUPPORT, 4, false, "minecraft:shield"),
    REPAIR_KIT(Shelf.SUPPORT, 10, false, "kulesavasi:repair_kit"),
    QUICK_REVIVE(Shelf.SUPPORT, 8, false, "minecraft:glistering_melon_slice"),
    ARMOR_FIX(Shelf.SUPPORT, 10, false, "minecraft:anvil"),
    TARGET_DUMMY(Shelf.SUPPORT, 10, false, "kulesavasi:target_dummy"),

    CLONE(Shelf.TACTIC, 8, false, "kulesavasi:clone_device"),
    TRAP_CORE(Shelf.TACTIC, 4, false, "kulesavasi:trap_core"),
    TRAP_CHARGE(Shelf.TACTIC, 6, false, "minecraft:redstone"),
    FAKE_STEPS(Shelf.TACTIC, 5, false, "minecraft:leather_boots"),
    GENERATOR_SPARE(Shelf.TACTIC, 12, false, "kulesavasi:generator"),
    FAKE_CRATE(Shelf.TACTIC, 10, false, "kulesavasi:supply_crate"),
    REVEAL(Shelf.TACTIC, 15, false, "minecraft:spyglass"),
    GUN_DEAGLE(Shelf.TACTIC, 25, false, "kulesavasi:gun_deagle"),
    GUN_MP5(Shelf.TACTIC, 35, false, "kulesavasi:gun_mp5"),
    GUN_VECTOR(Shelf.TACTIC, 45, false, "kulesavasi:gun_vector"),
    GUN_AK47(Shelf.TACTIC, 50, false, "kulesavasi:gun_ak47"),
    GUN_MK14(Shelf.TACTIC, 55, false, "kulesavasi:gun_mk14"),

    GUN_M249(Shelf.BIG, 75, false, "kulesavasi:gun_m249"),
    GUN_RPG7(Shelf.BIG, 100, true, "kulesavasi:gun_rpg7"),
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
