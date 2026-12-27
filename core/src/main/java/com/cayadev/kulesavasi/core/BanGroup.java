package com.cayadev.kulesavasi.core;

import java.util.List;
import java.util.Locale;

/** Birlikte açılıp kapanan yasak eşya grupları. Eşyalar oyundaki kimlikleriyle yazılır, sonu * olan ada göre eşler. */
public enum BanGroup {
    TELEPORT(true, "minecraft:ender_pearl", "minecraft:ender_eye", "minecraft:chorus_fruit", "minecraft:end_portal_frame"),
    UNBREAKABLE(true, "minecraft:bedrock", "minecraft:barrier", "minecraft:command_block", "minecraft:chain_command_block",
            "minecraft:repeating_command_block", "minecraft:command_block_minecart", "minecraft:structure_block", "minecraft:structure_void",
            "minecraft:jigsaw", "minecraft:test_block", "minecraft:test_instance_block", "minecraft:debug_stick", "minecraft:light",
            "minecraft:spawner", "minecraft:trial_spawner", "minecraft:vault"),
    OP_EXPLOSION(true, "minecraft:end_crystal", "minecraft:wither_skeleton_skull", "minecraft:wither_spawn_egg", "minecraft:ender_dragon_spawn_egg"),
    ELYTRA_TOTEM(true, "minecraft:elytra", "minecraft:totem_of_undying"),
    MACE(true, "minecraft:mace"),
    WIND_CHARGE(true, "minecraft:wind_charge"),
    ENCHANTED_APPLE(true, "minecraft:enchanted_golden_apple"),
    ENDER_CHEST(true, "minecraft:ender_chest"),
    /** İksirler (normal, fırlatılan, kalıcı): varsayılan olarak kapalıdır, ayarlardan açılabilir. */
    POTIONS(true, "minecraft:potion", "minecraft:splash_potion", "minecraft:lingering_potion"),
    /** Ana set yalnız başlangıç sandığından gelir; elmas ve netherit zırh ne üretilir ne yaratıcı menüden alınır. */
    DIAMOND_ARMOR(true, "minecraft:diamond_helmet", "minecraft:diamond_chestplate", "minecraft:diamond_leggings", "minecraft:diamond_boots",
            "minecraft:netherite_helmet", "minecraft:netherite_chestplate", "minecraft:netherite_leggings", "minecraft:netherite_boots"),
    STRONG_BLOCKS(false, "minecraft:obsidian", "minecraft:crying_obsidian", "minecraft:netherite_block", "minecraft:ancient_debris",
            "minecraft:reinforced_deepslate"),
    TNT(false, "minecraft:tnt", "minecraft:tnt_minecart");

    private final boolean bannedAtFirst;
    private final List<String> items;

    BanGroup(boolean bannedAtFirst, String... items) {
        this.bannedAtFirst = bannedAtFirst;
        this.items = List.of(items);
    }

    public boolean bannedAtFirst() {
        return bannedAtFirst;
    }

    public List<String> items() {
        return items;
    }

    public boolean contains(String item) {
        for (String entry : items) {
            if (entry.endsWith("*") ? item.startsWith(entry.substring(0, entry.length() - 1)) : entry.equals(item)) {
                return true;
            }
        }
        return false;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
