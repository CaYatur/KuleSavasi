package com.cayadev.kulesavasi.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;

/** CS2 tarzı yoğun, yumuşak kenarlı beyaz-gri hacimsel sis bulutu parçacığı. */
public final class InfernoFlameParticle extends SingleQuadParticle {
    private final float targetSize;
    private final float spin;

    private InfernoFlameParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites, RandomSource random) {
        super(level, x, y, z, sprites.get(random));
        this.xd = vx * 0.35 + (random.nextDouble() - 0.5) * 0.03;
        this.yd = Math.max(0.005, vy * 0.25 + random.nextDouble() * 0.018);
        this.zd = vz * 0.35 + (random.nextDouble() - 0.5) * 0.03;
        this.lifetime = 26 + this.random.nextInt(22);
        this.targetSize = 2.2F + random.nextFloat() * 1.4F;
        this.quadSize = 1.35F + this.random.nextFloat() * 1.15F;
        float shade = 0.88F + random.nextFloat() * 0.10F;
        this.rCol = 1.0F;
        this.gCol = 0.88F + this.random.nextFloat() * 0.12F;
        this.bCol = 0.55F + this.random.nextFloat() * 0.25F;
        this.alpha = 0.05F;
        this.gravity = -0.045F;
        this.hasPhysics = false;
        this.roll = random.nextFloat() * (float) (Math.PI * 2);
        this.oRoll = this.roll;
        this.spin = (random.nextFloat() - 0.5F) * 0.02F;
    }

    @Override
    public void tick() {
        super.tick();
        this.oRoll = this.roll;
        this.roll += this.spin;
        this.xd *= 0.96;
        this.yd *= 0.95;
        this.zd *= 0.96;
        float life = (float) this.age / Math.max(1, this.lifetime);
        // Yumuşak şişme ve son %25'te doğal dağılma.
        this.quadSize = this.targetSize * (0.45F + 0.55F * Math.min(1.0F, life * 4.0F));
        if (life < 0.15F) {
            this.alpha = (life / 0.15F) * 0.82F;
        } else if (life > 0.72F) {
            this.alpha = Math.max(0.0F, (1.0F - (life - 0.72F) / 0.28F) * 0.82F);
        } else {
            this.alpha = 0.82F;
        }
    }

    @Override
    protected Layer getLayer() {
        return Layer.TRANSLUCENT;
    }

    @Override
    protected int getLightCoords(float partialTick) {
        return 0xF000F0;
    }

    public static final class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                       double vx, double vy, double vz, RandomSource random) {
            return new InfernoFlameParticle(level, x, y, z, vx, vy, vz, sprites, random);
        }
    }
}
