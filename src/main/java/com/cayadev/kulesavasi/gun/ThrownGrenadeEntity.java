package com.cayadev.kulesavasi.gun;

import com.cayadev.kulesavasi.clone.ModEntities;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.gun.BallisticsMath;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.item.ModItems;
import com.cayadev.kulesavasi.item.ModParticles;
import com.cayadev.kulesavasi.item.ModSounds;
import com.cayadev.kulesavasi.net.CombatEventPayload;
import com.cayadev.kulesavasi.rules.Context;
import com.cayadev.kulesavasi.rules.WorldGuard;
import com.cayadev.kulesavasi.trap.Blasts;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Fırlatılabilir 4 taktik bomba: El Bombası (parça tesirli + blok patlatan), Sis Bombası (CS2 beyaz sis),
 * Flaş Bombası (bakış açısına göre körlük + çınlama) ve Molotof Kokteyli (temasta kırılıp yangın yayar).
 */
public final class ThrownGrenadeEntity extends Entity implements ItemSupplier {
    public enum Kind {
        FRAG(50),
        SMOKE(42),
        FLASH(32),
        MOLOTOV(100);

        public final int defaultFuse;

        Kind(int defaultFuse) {
            this.defaultFuse = defaultFuse;
        }
    }

    private static final EntityDataAccessor<Integer> DATA_KIND = SynchedEntityData.defineId(ThrownGrenadeEntity.class, EntityDataSerializers.INT);

    private UUID ownerId;
    private TeamColor ownerTeam;
    private int fuse = 50;
    private int bounces = 0;

    public ThrownGrenadeEntity(EntityType<? extends ThrownGrenadeEntity> type, Level level) {
        super(type, level);
    }

    public static ThrownGrenadeEntity spawn(ServerLevel level, ServerPlayer thrower, Kind kind, int fuseTicks) {
        ThrownGrenadeEntity entity = new ThrownGrenadeEntity(ModEntities.THROWN_GRENADE.get(), level);
        entity.setKind(kind);
        entity.ownerId = thrower.getUUID();
        Match match = GameService.get() != null ? GameService.get().match() : null;
        PlayerState st = match != null ? match.player(thrower.getUUID()) : null;
        entity.ownerTeam = st != null ? st.team() : null;
        entity.fuse = Math.max(8, fuseTicks);
        Vec3 eye = thrower.getEyePosition();
        Vec3 look = thrower.getLookAngle();
        entity.setPos(eye.x + look.x * 0.4, eye.y - 0.1 + look.y * 0.4, eye.z + look.z * 0.4);
        double speed = kind == Kind.MOLOTOV ? 1.15 : 1.05;
        entity.setDeltaMovement(look.scale(speed).add(thrower.getDeltaMovement().scale(0.35)).add(0, 0.14, 0));
        level.addFreshEntity(entity);
        return entity;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_KIND, 0);
    }

    public Kind kind() {
        int idx = this.entityData.get(DATA_KIND);
        Kind[] vals = Kind.values();
        return vals[Math.clamp(idx, 0, vals.length - 1)];
    }

    public void setKind(Kind kind) {
        this.entityData.set(DATA_KIND, kind.ordinal());
    }

    @Override
    public ItemStack getItem() {
        return switch (kind()) {
            case FRAG -> new ItemStack(ModItems.FRAG_GRENADE.get());
            case SMOKE -> new ItemStack(ModItems.SMOKE_GRENADE.get());
            case FLASH -> new ItemStack(ModItems.FLASHBANG.get());
            case MOLOTOV -> new ItemStack(ModItems.MOLOTOV.get());
        };
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        setKind(Kind.values()[Math.clamp(input.getIntOr("Kind", 0), 0, Kind.values().length - 1)]);
        this.fuse = input.getIntOr("Fuse", 40);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("Kind", kind().ordinal());
        output.putInt("Fuse", this.fuse);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 prevVel = getDeltaMovement();
        Vec3 vel = prevVel.add(0, -0.048, 0);
        setDeltaMovement(vel);
        move(MoverType.SELF, getDeltaMovement());

        boolean hitAny = this.horizontalCollision || this.verticalCollision;
        if (hitAny && kind() == Kind.MOLOTOV) {
            if (!level().isClientSide()) {
                detonate((ServerLevel) level());
                discard();
            }
            return;
        }

        if (hitAny) {
            Vec3 cur = getDeltaMovement();
            double nx = this.horizontalCollision ? -prevVel.x * 0.48 : cur.x * 0.78;
            double ny = this.verticalCollision ? -prevVel.y * 0.42 : cur.y;
            double nz = this.horizontalCollision ? -prevVel.z * 0.48 : cur.z * 0.78;
            if (Math.abs(ny) < 0.08) {
                ny = 0;
                nx *= 0.72;
                nz *= 0.72;
            }
            setDeltaMovement(nx, ny, nz);
            if (!level().isClientSide() && bounces < 4 && prevVel.lengthSqr() > 0.02) {
                bounces++;
                level().playSound(null, getX(), getY(), getZ(), ModSounds.GRENADE_BOUNCE.get(), SoundSource.PLAYERS, 0.9F, 0.95F + random.nextFloat() * 0.15F);
            }
        } else {
            setDeltaMovement(getDeltaMovement().scale(0.99));
        }

        if (level().isClientSide()) {
            if (kind() == Kind.MOLOTOV) {
                level().addParticle(ParticleTypes.FLAME, getX(), getY() + 0.15, getZ(), 0, 0.02, 0);
            } else {
                level().addParticle(ParticleTypes.SMOKE, getX(), getY() + 0.15, getZ(), 0, 0.01, 0);
            }
            return;
        }

        fuse--;
        if (fuse <= 0) {
            detonate((ServerLevel) level());
            discard();
        }
    }

    private void detonate(ServerLevel level) {
        Vec3 at = position().add(0, 0.25, 0);
        ServerPlayer thrower = ownerId == null ? null : level.getServer().getPlayerList().getPlayer(ownerId);
        switch (kind()) {
            case FRAG -> detonateFrag(level, thrower, at);
            case SMOKE -> detonateSmoke(level, at);
            case FLASH -> detonateFlash(level, at);
            case MOLOTOV -> detonateMolotov(level, thrower, at);
        }
    }

    private void detonateFrag(ServerLevel level, ServerPlayer thrower, Vec3 at) {
        // Gerçek blok patlatan kaos el bombası (WorldGuard koruma sınırlarına saygılı!)
        Context.push(com.cayadev.kulesavasi.core.Actor.explosion(ownerTeam));
        try {
            level.explode(this, null, null, at.x, at.y, at.z, 3.6F, false, Level.ExplosionInteraction.TNT);
        } finally {
            Context.pop();
        }
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 3.8F, 1.05F);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y + 0.2, at.z, 2, 0.4, 0.4, 0.4, 0);
        level.sendParticles(ParticleTypes.FLAME, at.x, at.y + 0.3, at.z, 28, 1.4, 0.9, 1.4, 0.15);
        level.sendParticles(new DustParticleOptions(0xFF9830, 1.4F), at.x, at.y + 0.3, at.z, 22, 1.6, 1.0, 1.6, 0.08);
        // Parça tesirli şarapnel hasarı + ekran sarsıntısı
        double radius = 7.5;
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius))) {
            double dist = target.position().add(0, 0.9, 0).distanceTo(at);
            if (dist >= radius) {
                continue;
            }
            float dmg = (float) (15.0 * (1.0 - dist / radius));
            if (target instanceof TargetDummyEntity dummy) {
                dummy.recordGunDamage(thrower, dmg, BallisticsMath.HitZone.BODY, "frag_grenade");
                continue;
            }
            if (target instanceof ServerPlayer sp) {
                if (thrower != null && GameService.get() != null) {
                    GameService.get().guns().noteLastWeapon(sp.getUUID(), thrower.getUUID(), "frag_grenade", false);
                }
                if (sp.connection.hasChannel(CombatEventPayload.TYPE) && thrower != null && sp != thrower) {
                    PacketDistributor.sendToPlayer(sp, CombatEventPayload.damageDir(at.x, at.z, dmg));
                }
            }
            target.hurtServer(level, level.damageSources().explosion(this, thrower), dmg);
        }
    }

    private void detonateSmoke(ServerLevel level, Vec3 at) {
        level.playSound(null, at.x, at.y, at.z, ModSounds.SMOKE_HISS.get(), SoundSource.PLAYERS, 2.2F, 1.0F);
        Blasts.spawnSmokeCloud(level, at);
    }

    private void detonateFlash(ServerLevel level, Vec3 at) {
        level.playSound(null, at.x, at.y, at.z, ModSounds.FLASH_BANG.get(), SoundSource.PLAYERS, 3.2F, 1.0F);
        level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.3, at.z, 2, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 0.3, at.z, 24, 0.6, 0.6, 0.6, 0.25);
        double maxRadius = 18.0;
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) {
                continue;
            }
            Vec3 eye = player.getEyePosition();
            double dist = eye.distanceTo(at);
            if (dist >= maxRadius) {
                continue;
            }
            Vec3 toFlash = at.subtract(eye).normalize();
            double lookDot = player.getLookAngle().normalize().dot(toFlash);
            HitResult blockHit = level.clip(new ClipContext(eye, at, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
            boolean occluded = blockHit.getType() != HitResult.Type.MISS;
            float intensity = BallisticsMath.flashIntensity(dist, maxRadius, lookDot, occluded);
            if (intensity > 0.05F && player.connection.hasChannel(CombatEventPayload.TYPE)) {
                int ticks = Math.max(20, (int) (intensity * 95));
                PacketDistributor.sendToPlayer(player, CombatEventPayload.flash(intensity, ticks));
                if (intensity > 0.35F) {
                    level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.FLASH_RING.get(), SoundSource.PLAYERS, intensity * 0.9F, 1.0F);
                }
            }
        }
    }

    private void detonateMolotov(ServerLevel level, ServerPlayer thrower, Vec3 at) {
        level.playSound(null, at.x, at.y, at.z, ModSounds.MOLOTOV_SHATTER.get(), SoundSource.PLAYERS, 2.4F, 1.0F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.8F, 0.85F);
        level.sendParticles(ModParticles.INFERNO_FLAME.get(), at.x, at.y + 0.3, at.z, 36, 2.2, 0.4, 2.2, 0.06);
        level.sendParticles(ParticleTypes.FLAME, at.x, at.y + 0.25, at.z, 40, 2.4, 0.3, 2.4, 0.08);
        BlockPos center = BlockPos.containing(at);
        Context.push(com.cayadev.kulesavasi.core.Actor.explosion(ownerTeam));
        try {
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    if (dx * dx + dz * dz > 10) {
                        continue;
                    }
                    for (int dy = 1; dy >= -2; dy--) {
                        BlockPos pos = center.offset(dx, dy, dz);
                        BlockState below = level.getBlockState(pos.below());
                        BlockState cur = level.getBlockState(pos);
                        if (cur.isAir() && below.isSolidRender() && BaseFireBlock.canBePlacedAt(level, pos, net.minecraft.core.Direction.UP)) {
                            if (!WorldGuard.isArena(level) || WorldGuard.check(level, pos, com.cayadev.kulesavasi.core.Actor.explosion(ownerTeam), com.cayadev.kulesavasi.core.ActionType.PLACE).allowed()) {
                                level.setBlockAndUpdate(pos, BaseFireBlock.getState(level, pos));
                            }
                            break;
                        }
                    }
                }
            }
        } finally {
            Context.pop();
        }
        // Anlık ateş hasarı
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(3.8))) {
            target.igniteForSeconds(5);
            if (target instanceof TargetDummyEntity dummy) {
                dummy.recordGunDamage(thrower, 6.0F, BallisticsMath.HitZone.BODY, "molotov");
            } else {
                target.hurtServer(level, level.damageSources().inFire(), 4.5F);
            }
        }
    }
}
