package com.cayadev.kulesavasi.gun;

import com.cayadev.kulesavasi.item.ModSounds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Fırlatılabilir bomba eşyası: sağ tıkla pim çekip fırlatır. */
public final class ThrowableItem extends Item {
    private final ThrownGrenadeEntity.Kind kind;

    public ThrowableItem(ThrownGrenadeEntity.Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    public ThrownGrenadeEntity.Kind kind() {
        return kind;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide() && level instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
            sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), ModSounds.GRENADE_PIN.get(), SoundSource.PLAYERS, 0.9F, 1.0F);
            ThrownGrenadeEntity.spawn(sl, sp, kind, kind.defaultFuse);
            if (com.cayadev.kulesavasi.core.gun.AmmoRules.consumesThrowable(sp.getAbilities().instabuild, Guns.hasInfiniteAmmo(sp))) {
                stack.shrink(1);
            }
            sp.getCooldowns().addCooldown(stack, 14);
        }
        return InteractionResult.SUCCESS;
    }
}
