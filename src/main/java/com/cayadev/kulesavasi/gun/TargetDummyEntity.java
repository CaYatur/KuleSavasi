package com.cayadev.kulesavasi.gun;

import com.cayadev.kulesavasi.core.gun.BallisticsMath.HitZone;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.Level;

/**
 * Canlı Hasar Gösteren Poligon Hedef Kuklası:
 * İnsan boyunda, isabet kutusu ve bölgeleri oyuncununkiyle aynıdır. Silah, eklenti ve bomba hasarını kafa/gövde/uzuv ayrımıyla anlık gösterir, ölmez (eğilip vurunca kalkar).
 */
public final class TargetDummyEntity extends ArmorStand {
    /** Sayaç (üst bitler) | güç 0..15 | bölge; her isabette değişir ki istemci sallanmayı baştan oynatsın. */
    private static final EntityDataAccessor<Integer> HIT = SynchedEntityData.defineId(TargetDummyEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> HIT_YAW = SynchedEntityData.defineId(TargetDummyEntity.class, EntityDataSerializers.FLOAT);

    private int hitSeen;
    private int hitAt = -1000;
    private float recentDps = 0F;
    private int dpsResetTicks = 0;

    public TargetDummyEntity(EntityType<? extends TargetDummyEntity> type, Level level) {
        super(type, level);
        this.setCustomNameVisible(true);
        this.setCustomName(Component.translatable("entity.kulesavasi.target_dummy").withStyle(ChatFormatting.GOLD));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(HIT, 0);
        builder.define(HIT_YAW, 0F);
    }

    /** Son isabetten beri geçen süre, tick; hiç vurulmadıysa -1. */
    public float sinceHit(float partial) {
        return hitSeen == 0 ? -1 : tickCount - hitAt + partial;
    }

    public HitZone hitZone() {
        return HitZone.values()[entityData.get(HIT) & 3];
    }

    /** Yatma açısı, derece. */
    public float hitPower() {
        return 6 + (entityData.get(HIT) >> 2 & 15) * 1.1F;
    }

    /** Merminin gittiği yön. */
    public float hitYaw() {
        return entityData.get(HIT_YAW);
    }

    private void react(ServerPlayer shooter, float damage, HitZone zone) {
        if (shooter != null) {
            entityData.set(HIT_YAW, (float) Math.toDegrees(Math.atan2(shooter.getX() - getX(), getZ() - shooter.getZ())));
        }
        int power = Math.clamp(Math.round(damage * (zone == HitZone.HEAD ? 1.6F : 1.2F)), 0, 15);
        int count = (entityData.get(HIT) >> 6) + 1 & 0xFFFF;
        entityData.set(HIT, Math.max(1, count) << 6 | power << 2 | zone.ordinal());
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide() && entityData.get(HIT) != hitSeen) {
            // İlk görüşte eski isabet oynatılmaz.
            hitAt = tickCount < 3 ? -1000 : tickCount;
            hitSeen = entityData.get(HIT);
        }
        if (!level().isClientSide() && dpsResetTicks > 0) {
            dpsResetTicks--;
            if (dpsResetTicks == 0) {
                recentDps = 0F;
                setCustomName(Component.translatable("entity.kulesavasi.target_dummy").withStyle(ChatFormatting.GOLD));
            }
        }
    }

    /** Silah veya patlayıcı isabetini anlık olarak baş üstünde + ateş edenin aksiyon çubuğunda gösterir. */
    public void recordGunDamage(ServerPlayer shooter, float damage, HitZone zone, String weaponKey) {
        react(shooter, damage, zone);
        recentDps += damage;
        dpsResetTicks = 60;
        String zoneKey = switch (zone) {
            case HEAD -> "kulesavasi.dummy.head";
            case BODY -> "kulesavasi.dummy.body";
            case LIMB -> "kulesavasi.dummy.limb";
        };
        ChatFormatting color = zone == HitZone.HEAD ? ChatFormatting.RED : zone == HitZone.BODY ? ChatFormatting.YELLOW : ChatFormatting.GRAY;
        String dmgStr = String.format(Locale.ROOT, "%.1f", damage);
        String totStr = String.format(Locale.ROOT, "%.1f", recentDps);
        Component label = Component.translatable("kulesavasi.dummy.hit",
                Component.translatable(zoneKey), dmgStr, totStr).withStyle(color, ChatFormatting.BOLD);
        setCustomName(label);
        setCustomNameVisible(true);
        if (shooter != null) {
            shooter.sendOverlayMessage(label);
        }
        if (level() instanceof ServerLevel sl) {
            double yOff = zone == HitZone.HEAD ? 1.58 : zone == HitZone.BODY ? 0.98 : 0.35;
            sl.sendParticles(zone == HitZone.HEAD ? ParticleTypes.CRIT : ParticleTypes.ENCHANTED_HIT,
                    getX(), getY() + yOff, getZ(), zone == HitZone.HEAD ? 10 : 5, 0.2, 0.2, 0.2, 0.12);
            sl.playSound(null, getX(), getY(), getZ(), SoundEvents.ARMOR_STAND_HIT, SoundSource.PLAYERS, 1.0F, zone == HitZone.HEAD ? 1.5F : 1.0F);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.getEntity() instanceof ServerPlayer player) {
            if (player.isShiftKeyDown()) {
                discard();
                return true;
            }
            recordGunDamage(player, amount, HitZone.BODY, "melee");
            return false;
        }
        return false;
    }
}
