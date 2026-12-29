package com.cayadev.kulesavasi.gun;

import com.cayadev.kulesavasi.core.gun.ArmorWear;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.ArmorHurtEvent;

/**
 * Silahların zırhı ne kadar yıprattığı ({@link ArmorWear}). Yalnız dayanıklılığa bakar; zırhın hasarı azaltması değişmez.
 */
public final class GunWear {
    private static final List<EquipmentSlot> PIECES = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    /** Bir patlamanın zırhını yıprattığı varlıklar; aynı roket hem patlaması hem parçasıyla iki kez yıpratmaz. */
    private static final Map<Entity, Set<Integer>> WORN = new WeakHashMap<>();

    private GunWear() {
    }

    @SubscribeEvent
    public static void onArmorHurt(ArmorHurtEvent event) {
        if (event.getDamageSource().is(Guns.BULLET)) {
            event.setCanceled(true);
            return;
        }
        Entity blast = event.getDamageSource().getDirectEntity();
        if (blast instanceof RpgRocketEntity || blast instanceof ThrownGrenadeEntity) {
            boolean first = WORN.computeIfAbsent(blast, key -> new HashSet<>()).add(event.getEntity().getId());
            for (EquipmentSlot slot : new ArrayList<>(event.getArmorMap().keySet())) {
                int max = event.getArmorItemStack(slot).getMaxDamage();
                event.setNewDamage(slot, first ? ArmorWear.blast(max, event.getNewDamage(slot)) : 0);
            }
        }
    }

    /** Kalkanı kırılanın giydiği her parça yüzde 1 yıpranır. */
    static void shieldBroken(LivingEntity victim) {
        for (EquipmentSlot slot : PIECES) {
            ItemStack armor = victim.getItemBySlot(slot);
            if (armor.isDamageableItem()) {
                armor.setDamageValue(ArmorWear.afterBreak(armor.getMaxDamage(), armor.getDamageValue()));
            }
        }
    }
}
