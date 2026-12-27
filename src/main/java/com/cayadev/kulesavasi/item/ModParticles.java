package com.cayadev.kulesavasi.item;

import com.cayadev.kulesavasi.KuleSavasi;
import java.util.function.Supplier;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Özel mod parçacıkları (CS2 sis bulutu, alev, fiziksel kovan, izli mermi). */
public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> TYPES = DeferredRegister.create(Registries.PARTICLE_TYPE, KuleSavasi.ID);

    public static final Supplier<SimpleParticleType> WHITE_SMOKE = TYPES.register("white_smoke", () -> new SimpleParticleType(true));
    public static final Supplier<SimpleParticleType> INFERNO_FLAME = TYPES.register("inferno_flame", () -> new SimpleParticleType(true));
    public static final Supplier<SimpleParticleType> SHELL_CASING = TYPES.register("shell_casing", () -> new SimpleParticleType(false));
    public static final Supplier<SimpleParticleType> BULLET_TRACER = TYPES.register("bullet_tracer", () -> new SimpleParticleType(true));

    private ModParticles() {
    }
}
