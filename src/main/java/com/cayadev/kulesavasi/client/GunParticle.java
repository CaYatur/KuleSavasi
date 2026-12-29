package com.cayadev.kulesavasi.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;

/** Namlu dumanı, çarpma tozu ve kıvılcım. */
public final class GunParticle extends SingleQuadParticle {
    private enum Kind { SMOKE, DUST, SPARK }

    private final Kind kind;
    private final float size;
    private final float opacity;
    private final float spin;

    private GunParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites, RandomSource random, Kind kind) {
        super(level, x, y, z, sprites.get(random));
        this.kind = kind;
        this.xd = vx;
        this.yd = vy;
        this.zd = vz;
        this.roll = random.nextFloat() * 6.28F;
        this.oRoll = this.roll;
        switch (kind) {
            case SMOKE -> {
                this.lifetime = 14 + random.nextInt(12);
                this.size = 0.10F + random.nextFloat() * 0.07F;
                this.opacity = 0.34F;
                this.gravity = -0.015F;
                this.hasPhysics = false;
                float shade = 0.78F + random.nextFloat() * 0.12F;
                this.rCol = this.gCol = this.bCol = shade;
            }
            case DUST -> {
                this.lifetime = 12 + random.nextInt(10);
                this.size = 0.12F + random.nextFloat() * 0.08F;
                this.opacity = 0.55F;
                this.gravity = 0.03F;
                this.hasPhysics = false;
                float shade = 0.70F + random.nextFloat() * 0.14F;
                this.rCol = shade;
                this.gCol = shade * 0.97F;
                this.bCol = shade * 0.92F;
            }
            default -> {
                this.lifetime = 4 + random.nextInt(6);
                this.size = 0.022F + random.nextFloat() * 0.018F;
                this.opacity = 1F;
                this.gravity = 0.8F;
                this.hasPhysics = true;
            }
        }
        this.spin = (random.nextFloat() - 0.5F) * 0.12F;
        this.quadSize = kind == Kind.SPARK ? this.size : this.size * 0.4F;
        this.alpha = this.opacity;
    }

    @Override
    public void tick() {
        super.tick();
        float life = Math.min(1F, (float) this.age / Math.max(1, this.lifetime));
        this.oRoll = this.roll;
        if (kind == Kind.SPARK) {
            this.quadSize = size * (1F - life * 0.7F);
            return;
        }
        this.roll += spin;
        double drag = kind == Kind.SMOKE ? 0.82 : 0.78;
        this.xd *= drag;
        this.yd *= drag;
        this.zd *= drag;
        this.quadSize = size * (0.4F + 1.9F * (1F - (1F - life) * (1F - life)));
        this.alpha = opacity * (1F - life);
    }

    @Override
    protected Layer getLayer() {
        return Layer.TRANSLUCENT;
    }

    private record Provider(SpriteSet sprites, Kind kind) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                       double vx, double vy, double vz, RandomSource random) {
            return new GunParticle(level, x, y, z, vx, vy, vz, sprites, random, kind);
        }
    }

    static ParticleProvider<SimpleParticleType> smoke(SpriteSet sprites) {
        return new Provider(sprites, Kind.SMOKE);
    }

    static ParticleProvider<SimpleParticleType> dust(SpriteSet sprites) {
        return new Provider(sprites, Kind.DUST);
    }

    static ParticleProvider<SimpleParticleType> spark(SpriteSet sprites) {
        return new Provider(sprites, Kind.SPARK);
    }
}
