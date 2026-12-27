package com.cayadev.kulesavasi.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;

/** Parlak, yüksek hızlı izli mermi parçacığı. */
public final class BulletTracerParticle extends SingleQuadParticle {
    private BulletTracerParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites, RandomSource random) {
        super(level, x, y, z, sprites.get(random));
        this.xd = vx;
        this.yd = vy;
        this.zd = vz;
        this.gravity = 0F;
        this.hasPhysics = false;
        this.quadSize = 0.065F;
        this.lifetime = 3 + random.nextInt(2);
        this.rCol = 1.0F;
        this.gCol = 0.90F;
        this.bCol = 0.45F;
        this.alpha = 0.95F;
    }

    @Override
    public void tick() {
        super.tick();
        this.alpha = Math.max(0F, 1F - (float) this.age / Math.max(1, this.lifetime));
    }

    @Override
    protected Layer getLayer() {
        return Layer.TRANSLUCENT;
    }

    public static final class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                       double vx, double vy, double vz, RandomSource random) {
            return new BulletTracerParticle(level, x, y, z, vx, vy, vz, sprites, random);
        }
    }
}
