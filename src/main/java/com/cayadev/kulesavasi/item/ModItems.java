package com.cayadev.kulesavasi.item;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.gun.GunItem;
import com.cayadev.kulesavasi.trap.LinkerItem;
import com.cayadev.kulesavasi.trap.RemoteItem;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorMaterials;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Takım seti: elmasla aynı güçte, giyenin takım renginde, üretilemez. Yaratıcı menüde bilerek yoktur. */
public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(KuleSavasi.ID);

    private static final ArmorMaterial MATERIAL = material();

    public static final DeferredItem<Item> HELMET = armor("team_helmet", ArmorType.HELMET);
    public static final DeferredItem<Item> CHESTPLATE = armor("team_chestplate", ArmorType.CHESTPLATE);
    public static final DeferredItem<Item> LEGGINGS = armor("team_leggings", ArmorType.LEGGINGS);
    public static final DeferredItem<Item> BOOTS = armor("team_boots", ArmorType.BOOTS);
    public static final List<DeferredItem<Item>> ARMOR = List.of(HELMET, CHESTPLATE, LEGGINGS, BOOTS);

    /** Yere düşen künyenin ve sancağın görüntüsü; envantere girmez. */
    public static final DeferredItem<Item> DOG_TAG = ITEMS.registerItem("dog_tag", Item::new);
    public static final DeferredItem<Item> TEAM_BANNER = ITEMS.registerItem("team_banner", Item::new);

    public static final DeferredItem<LinkerItem> LINKER = ITEMS.registerItem("trap_linker", properties -> new LinkerItem(properties.stacksTo(1)));
    public static final DeferredItem<RemoteItem> REMOTE = ITEMS.registerItem("trap_remote", properties -> new RemoteItem(properties.stacksTo(1)));

    private static final Map<Gun, DeferredItem<GunItem>> GUNS = guns();
    /** Her silaha uyan şarjör. */
    public static final DeferredItem<Item> CLIP = ITEMS.registerItem("gun_clip", properties -> new Item(properties.stacksTo(16)));

    private ModItems() {
    }

    private static Map<Gun, DeferredItem<GunItem>> guns() {
        Map<Gun, DeferredItem<GunItem>> guns = new EnumMap<>(Gun.class);
        for (Gun gun : Gun.values()) {
            guns.put(gun, ITEMS.registerItem("gun_" + gun.key(), properties -> new GunItem(gun, properties.stacksTo(1))));
        }
        return guns;
    }

    public static Item gun(Gun gun) {
        return GUNS.get(gun).get();
    }

    private static ArmorMaterial material() {
        ArmorMaterial diamond = ArmorMaterials.DIAMOND;
        return new ArmorMaterial(diamond.durability(), diamond.defense(), diamond.enchantmentValue(), diamond.equipSound(),
                diamond.toughness(), diamond.knockbackResistance(), diamond.repairIngredient(),
                ResourceKey.create(EquipmentAssets.ROOT_ID, KuleSavasi.id("team")));
    }

    private static DeferredItem<Item> armor(String name, ArmorType type) {
        return ITEMS.registerItem(name, properties -> new Item(properties.humanoidArmor(MATERIAL, type)));
    }

    /** Sahte silah sesi de gerçek silahla aynı sesi çalar. */
    public static net.minecraft.sounds.SoundEvent gunSound() {
        return ModSounds.RIFLE.get();
    }

    public static boolean isTeamArmor(ItemStack stack) {
        for (DeferredItem<Item> item : ARMOR) {
            if (stack.is(item.get())) {
                return true;
            }
        }
        return false;
    }

    /** Takım parçasını giyenin rengine boyar; başka eşyaya dokunmaz. */
    public static void paint(ItemStack stack, TeamColor color) {
        if (isTeamArmor(stack)) {
            DyedItemColor wanted = new DyedItemColor(color.rgb());
            if (!wanted.equals(stack.get(DataComponents.DYED_COLOR))) {
                stack.set(DataComponents.DYED_COLOR, wanted);
            }
        }
    }
}
