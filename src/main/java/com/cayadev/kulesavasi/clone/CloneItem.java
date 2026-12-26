package com.cayadev.kulesavasi.clone;

import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.net.ModPayloads;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Klon cihazı. Kısa sağ tık klonu bakılan yere gönderir, basılı tutma menüyü açar. */
public final class CloneItem extends Item {
    private static final int LONG = 72000;
    private static final int HOLD = 8;

    public CloneItem(Properties properties) {
        super(properties);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return LONG;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int left) {
        if (LONG - left == HOLD && user instanceof ServerPlayer player && GameService.get() != null) {
            var page = Clones.page(GameService.get(), player, true);
            if (page != null) {
                ModPayloads.sendPage(player, page);
            }
        }
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity user, int left) {
        if (LONG - left < HOLD && user instanceof ServerPlayer player && GameService.get() != null) {
            GameService.get().clones().click(player, stack);
        }
        return true;
    }
}
