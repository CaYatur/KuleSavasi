package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.item.ModSounds;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** Fiziksel olarak fırlayıp yerde seken pirinç / 12G kovan parçacığı. */
public final class ShellCasingParticle extends SingleQuadParticle {
    private final float spinSpeed;
    private boolean bounced = false;

    private ShellCasingParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites, RandomSource random) {
        super(level, x, y, z, sprites.get(random));
        this.xd = vx;
        this.yd = vy;
        this.zd = vz;
        this.gravity = 0.85F;
        this.hasPhysics = true;
        this.quadSize = 0.048F;
        this.lifetime = 32 + random.nextInt(16);
        this.rCol = 1.0F;
        this.gCol = 0.88F;
        this.bCol = 0.42F;
        this.spinSpeed = (random.nextBoolean() ? 1 : -1) * (0.35F + random.nextFloat() * 0.45F);
        this.roll = random.nextFloat() * 6.28F;
        this.oRoll = this.roll;
    }

    @Override
    public void tick() {
        double prevYd = this.yd;
        super.tick();
        this.oRoll = this.roll;
        if (!this.onGround) {
            this.roll += this.spinSpeed;
        } else {
            this.xd *= 0.65;
            this.zd *= 0.65;
            if (!bounced && prevYd < -0.05) {
                bounced = true;
                this.yd = -prevYd * 0.38;
                this.onGround = false;
                this.level.playLocalSound(this.x, this.y, this.z, ModSounds.SHELL_CLINK.get(), SoundSource.PLAYERS, 0.28F, 0.92F + this.random.nextFloat() * 0.2F, false);
            }
        }
        float life = (float) this.age / Math.max(1, this.lifetime);
        if (life > 0.75F) {
            this.alpha = Math.max(0F, 1F - (life - 0.75F) / 0.25F);
        }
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
            return new ShellCasingParticle(level, x, y, z, vx, vy, vz, sprites, random);
        }
    }
}
