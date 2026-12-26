package com.cayadev.kulesavasi.clone;

import com.cayadev.kulesavasi.KuleSavasi;
import java.util.function.Supplier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister.Entities TYPES = DeferredRegister.createEntities(KuleSavasi.ID);

    /** Ölçüsü oyuncununkiyle aynıdır. */
    public static final Supplier<EntityType<CloneEntity>> CLONE = TYPES.registerEntityType("clone", CloneEntity::new, MobCategory.MISC,
            builder -> builder.sized(0.6F, 1.8F).eyeHeight(1.62F).clientTrackingRange(32).updateInterval(2).noSummon().noSave());

    private ModEntities() {
    }

    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(CLONE.get(), CloneEntity.attributes().build());
    }
}
