package com.cayadev.kulesavasi.gun;

import com.cayadev.kulesavasi.core.gun.BallisticsMath.HitZone;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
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
 * Silah, eklenti ve bomba hasarını kafa/gövde/uzuv ayrımıyla anlık gösterir, ölmez (eğilip vurunca kalkar).
 */
public final class TargetDummyEntity extends ArmorStand {
    private float recentDps = 0F;
    private int dpsResetTicks = 0;

    public TargetDummyEntity(EntityType<? extends TargetDummyEntity> type, Level level) {
        super(type, level);
        this.setCustomNameVisible(true);
        this.setCustomName(Component.translatable("entity.kulesavasi.target_dummy").withStyle(ChatFormatting.GOLD));
    }

    @Override
    public void tick() {
        super.tick();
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
            double yOff = zone == HitZone.HEAD ? 1.65 : zone == HitZone.BODY ? 1.05 : 0.45;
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
