package com.cayadev.kulesavasi.core;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BanListTest {
    @Test
    void baslangicYasaklari() {
        BanList bans = new BanList();
        for (String item : new String[] {"ender_pearl", "chorus_fruit", "bedrock", "barrier", "end_crystal", "elytra", "totem_of_undying", "mace",
                "wind_charge", "enchanted_golden_apple", "ender_chest", "diamond_chestplate", "netherite_boots"}) {
            assertTrue(bans.banned("minecraft:" + item), item);
        }
        for (String item : new String[] {"tnt", "obsidian", "netherite_block", "golden_apple", "iron_chestplate", "diamond_sword", "stone"}) {
            assertFalse(bans.banned("minecraft:" + item), item);
        }
    }

    @Test
    void tekEsyaGrubundanUstundur() {
        BanList bans = new BanList();
        bans.set(BanGroup.MACE, false);
        assertFalse(bans.banned("minecraft:mace"));
        bans.set("minecraft:mace", true);
        assertTrue(bans.banned("minecraft:mace"));
        bans.set("minecraft:mace", null);
        assertFalse(bans.banned("minecraft:mace"));
        bans.set("minecraft:elytra", false);
        assertFalse(bans.banned("minecraft:elytra"));
        assertTrue(bans.banned("minecraft:totem_of_undying"));
        BanList copy = bans.copy();
        copy.set(BanGroup.MACE, true);
        assertFalse(bans.banned("minecraft:mace"), "kopya aslını değiştirmez");
    }

    @Test
    void eskiKayittaYasaklarBaslangicAyariylaGelir() {
        GameState state = StateFile.fromJson("{\"version\":1,\"nextArena\":2}");
        assertTrue(state.bans().banned("minecraft:elytra"));
        state.bans().set(BanGroup.ELYTRA_TOTEM, false);
        GameState again = StateFile.fromJson(StateFile.toJson(state));
        assertFalse(again.bans().banned("minecraft:elytra"));
        assertTrue(again.bans().banned("minecraft:mace"));
    }
}
