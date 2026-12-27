package com.cayadev.kulesavasi.gun;

import com.cayadev.kulesavasi.core.gun.BulletShield;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.item.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

/** Warzone tarzı Zırh Plakası: sağ tık basılı tutarak siperde hızla +50 mermi kalkanı takar. */
public final class ArmorPlateItem extends Item {
    public static final int USE_TICKS = 28;

    public ArmorPlateItem(Properties properties) {
        super(properties);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return USE_TICKS;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.BOW;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide() && player instanceof ServerPlayer sp && GameService.get() != null) {
            BulletShield shield = GameService.get().guns().shield(sp.getUUID());
            long clock = GameService.get().match() != null ? GameService.get().match().clock() : level.getGameTime();
            if (shield.points() >= BulletShield.FULL - 0.01 && !shield.down(clock)) {
                sp.sendOverlayMessage(Component.translatable("kulesavasi.armor_plate.full").withStyle(ChatFormatting.YELLOW));
                return InteractionResult.FAIL;
            }
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), ModSounds.ARMOR_PLATE.get(), SoundSource.PLAYERS, 0.85F, 1.0F);
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide() && entity instanceof ServerPlayer sp && GameService.get() != null) {
            long clock = GameService.get().match() != null ? GameService.get().match().clock() : level.getGameTime();
            boolean applied = GameService.get().guns().shield(sp.getUUID()).addPoints(BulletShield.ARMOR_PLATE_RESTORE, clock);
            if (applied) {
                level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), ModSounds.ARMOR_PLATE.get(), SoundSource.PLAYERS, 1.0F, 1.25F);
                sp.sendOverlayMessage(Component.translatable("kulesavasi.armor_plate.applied").withStyle(ChatFormatting.AQUA));
                if (!sp.getAbilities().instabuild) {
                    stack.shrink(1);
                }
            }
        }
        return stack;
    }
}
