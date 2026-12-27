package com.cayadev.kulesavasi.clone;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.gun.RpgRocketEntity;
import com.cayadev.kulesavasi.gun.TargetDummyEntity;
import com.cayadev.kulesavasi.gun.ThrownGrenadeEntity;
import java.util.function.Supplier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister.Entities TYPES = DeferredRegister.createEntities(KuleSavasi.ID);

    public static final Supplier<EntityType<CloneEntity>> CLONE = TYPES.registerEntityType("clone", CloneEntity::new, MobCategory.MISC,
            builder -> builder.sized(0.6F, 1.8F).eyeHeight(1.62F).clientTrackingRange(32).updateInterval(2).noSummon().noSave());

    public static final Supplier<EntityType<ThrownGrenadeEntity>> THROWN_GRENADE = TYPES.registerEntityType("thrown_grenade", ThrownGrenadeEntity::new, MobCategory.MISC,
            builder -> builder.sized(0.28F, 0.28F).clientTrackingRange(48).updateInterval(2));

    public static final Supplier<EntityType<RpgRocketEntity>> RPG_ROCKET = TYPES.registerEntityType("rpg_rocket", RpgRocketEntity::new, MobCategory.MISC,
            builder -> builder.sized(0.35F, 0.35F).clientTrackingRange(96).updateInterval(1));

    public static final Supplier<EntityType<TargetDummyEntity>> TARGET_DUMMY = TYPES.registerEntityType("target_dummy", TargetDummyEntity::new, MobCategory.MISC,
            builder -> builder.sized(0.6F, 1.975F).eyeHeight(1.7775F).clientTrackingRange(48).updateInterval(4));

    private ModEntities() {
    }

    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(CLONE.get(), CloneEntity.attributes().build());
        event.put(TARGET_DUMMY.get(), ArmorStand.createAttributes().build());
    }
}
