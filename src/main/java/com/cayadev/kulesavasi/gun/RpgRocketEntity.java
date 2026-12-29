package com.cayadev.kulesavasi.gun;

import com.cayadev.kulesavasi.clone.ModEntities;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.gun.BallisticsMath;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.item.ModItems;
import com.cayadev.kulesavasi.item.ModParticles;
import com.cayadev.kulesavasi.net.CombatEventPayload;
import com.cayadev.kulesavasi.rules.Context;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** RPG-7 Roketi: kalın duman izli hızlı kuşatma roketi, duvar yıkımı ve tam kaos (WorldGuard saygılı). */
public final class RpgRocketEntity extends Entity implements ItemSupplier {
    /** Tam merkezdeki patlamanın götürdüğü can; uzaklaştıkça düzgün azalır ve {@link #BLAST_REACH} blokta biter. */
    public static final double DIRECT_DAMAGE = 20.0;
    public static final double BLAST_REACH = 9.0;

    private UUID ownerId;
    private TeamColor ownerTeam;
    private int life = 100;

    public RpgRocketEntity(EntityType<? extends RpgRocketEntity> type, Level level) {
        super(type, level);
    }

    public static RpgRocketEntity spawn(ServerLevel level, ServerPlayer shooter) {
        RpgRocketEntity rocket = new RpgRocketEntity(ModEntities.RPG_ROCKET.get(), level);
        rocket.ownerId = shooter.getUUID();
        Match match = GameService.get() != null ? GameService.get().match() : null;
        PlayerState st = match != null ? match.player(shooter.getUUID()) : null;
        rocket.ownerTeam = st != null ? st.team() : null;
        Vec3 eye = shooter.getEyePosition();
        Vec3 look = shooter.getLookAngle().normalize();
        rocket.setPos(eye.x + look.x * 1.1, eye.y - 0.08 + look.y * 1.1, eye.z + look.z * 1.1);
        rocket.setDeltaMovement(look.scale(2.15));
        rocket.setYRot(shooter.getYRot());
        rocket.setXRot(shooter.getXRot());
        level.addFreshEntity(rocket);
        return rocket;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public ItemStack getItem() {
        return new ItemStack(ModItems.RPG_ROCKET.get());
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.life = input.getIntOr("Life", 80);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("Life", this.life);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 start = position();
        Vec3 vel = getDeltaMovement().add(0, -0.012, 0);
        Vec3 end = start.add(vel);

        if (level().isClientSide()) {
            level().addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, start.x, start.y, start.z, 0, 0.02, 0);
            level().addParticle(ParticleTypes.FLAME, start.x, start.y, start.z, 0, 0, 0);
            setPos(end);
            setDeltaMovement(vel);
            return;
        }

        ServerLevel serverLevel = (ServerLevel) level();
        serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE, start.x, start.y, start.z, 2, 0.06, 0.06, 0.06, 0.01);
        serverLevel.sendParticles(ParticleTypes.FLAME, start.x, start.y, start.z, 2, 0.04, 0.04, 0.04, 0.01);

        // Blok veya canlı çarpışma kontrolü
        HitResult blockHit = serverLevel.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        Vec3 hitPos = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation() : null;

        AABB sweep = getBoundingBox().expandTowards(vel).inflate(0.5);
        for (LivingEntity e : serverLevel.getEntitiesOfClass(LivingEntity.class, sweep)) {
            if (e.getUUID().equals(ownerId) && tickCount < 4) {
                continue;
            }
            if (e.getBoundingBox().inflate(0.3).clip(start, end).isPresent()) {
                hitPos = e.position().add(0, 0.9, 0);
                break;
            }
        }

        if (hitPos != null || --life <= 0) {
            explode(serverLevel, hitPos != null ? hitPos : end);
            discard();
            return;
        }
        setPos(end);
        setDeltaMovement(vel);
    }

    private void explode(ServerLevel level, Vec3 at) {
        ServerPlayer shooter = ownerId == null ? null : level.getServer().getPlayerList().getPlayer(ownerId);
        Context.push(com.cayadev.kulesavasi.core.Actor.explosion(ownerTeam));
        try {
            level.explode(this, null, null, at.x, at.y, at.z, 5.2F, true, Level.ExplosionInteraction.TNT);
        } finally {
            Context.pop();
        }
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 5.0F, 0.72F);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y + 0.4, at.z, 3, 1.0, 0.8, 1.0, 0);
        level.sendParticles(ModParticles.INFERNO_FLAME.get(), at.x, at.y + 0.5, at.z, 36, 2.2, 1.4, 2.2, 0.14);
        level.sendParticles(new DustParticleOptions(0xFF6A1A, 1.8F), at.x, at.y + 0.4, at.z, 30, 2.4, 1.4, 2.4, 0.08);

        double radius = BLAST_REACH;
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius))) {
            double dist = target.position().add(0, 0.9, 0).distanceTo(at);
            if (dist >= radius) {
                continue;
            }
            float dmg = (float) (DIRECT_DAMAGE * (1.0 - dist / radius));
            if (target instanceof TargetDummyEntity dummy) {
                dummy.recordGunDamage(shooter, dmg, BallisticsMath.HitZone.BODY, "rpg7");
                continue;
            }
            if (target instanceof ServerPlayer sp) {
                if (shooter != null && GameService.get() != null) {
                    GameService.get().guns().noteLastWeapon(sp.getUUID(), shooter.getUUID(), "rpg7", false);
                }
                if (sp.connection.hasChannel(CombatEventPayload.TYPE) && shooter != null && sp != shooter) {
                    PacketDistributor.sendToPlayer(sp, CombatEventPayload.damageDir(at.x, at.z, dmg));
                }
            }
            target.hurtServer(level, level.damageSources().explosion(this, shooter), dmg);
        }
    }
}
