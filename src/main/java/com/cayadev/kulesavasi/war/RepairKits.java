package com.cayadev.kulesavasi.war;

import com.cayadev.kulesavasi.item.ModItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Savaşta atölyeden alınan onarım kitlerini {@code ks_war_kit} işaretiyle ayırır. */
public final class RepairKits {
    public static final String WAR_KEY = "ks_war_kit";

    private RepairKits() {
    }

    public static boolean isKit(ItemStack stack) {
        return !stack.isEmpty() && stack.is(ModItems.REPAIR_KIT.get());
    }

    /** Savaşta alınmış (ya da önceki rauntlardan saklanmış) kit mi. */
    public static boolean isWarKit(ItemStack stack) {
        if (!isKit(stack)) {
            return false;
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBooleanOr(WAR_KEY, false);
    }

    public static ItemStack markWarKit(ItemStack stack) {
        if (isKit(stack)) {
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(WAR_KEY, true));
        }
        return stack;
    }
}
