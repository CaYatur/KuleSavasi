package com.cayadev.kulesavasi.item;

import com.cayadev.kulesavasi.KuleSavasi;
import java.util.function.Supplier;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Özel mod parçacıkları (CS2 tarzı hacimsel beyaz sis bulutu). */
public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> TYPES = DeferredRegister.create(Registries.PARTICLE_TYPE, KuleSavasi.ID);

    public static final Supplier<SimpleParticleType> WHITE_SMOKE = TYPES.register("white_smoke", () -> new SimpleParticleType(true));
    public static final Supplier<SimpleParticleType> INFERNO_FLAME = TYPES.register("inferno_flame", () -> new SimpleParticleType(true));

    private ModParticles() {
    }
}
