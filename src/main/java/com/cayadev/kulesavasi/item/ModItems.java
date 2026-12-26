package com.cayadev.kulesavasi.item;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.block.ModBlocks;
import com.cayadev.kulesavasi.clone.CloneItem;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.gun.GunItem;
import com.cayadev.kulesavasi.trap.LinkerItem;
import com.cayadev.kulesavasi.trap.RemoteItem;
import com.cayadev.kulesavasi.war.CoverItem;
import com.cayadev.kulesavasi.war.GrappleItem;
import com.cayadev.kulesavasi.war.RepairKitItem;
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

    public static final DeferredItem<RepairKitItem> REPAIR_KIT = ITEMS.registerItem("repair_kit", properties -> new RepairKitItem(properties.stacksTo(4)));
    public static final DeferredItem<CoverItem> COVER = ITEMS.registerItem("pop_cover", properties -> new CoverItem(properties.stacksTo(8)));
    public static final DeferredItem<Item> SHELL = ITEMS.registerItem("siege_shell", properties -> new Item(properties.stacksTo(8)));
    public static final DeferredItem<GrappleItem> GRAPPLE = ITEMS.registerItem("grapple", properties -> new GrappleItem(properties.durability(3)));
    public static final DeferredItem<CloneItem> CLONE = ITEMS.registerItem("clone_device", properties -> new CloneItem(properties.stacksTo(8)));
    /** Yalnız savaşta dağıtılan veya atölyeden alınan eşyalar; yapımda üstte durmaz. */
    private static final List<DeferredItem<? extends Item>> WAR = List.of(REPAIR_KIT, COVER, SHELL, GRAPPLE, CLONE);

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

    public static boolean isWarGear(ItemStack stack) {
        return stack.getItem() instanceof GunItem || stack.is(CLIP.get()) || stack.is(ModBlocks.CANNON.get().asItem()) || WAR.stream().anyMatch(item -> stack.is(item.get()));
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
