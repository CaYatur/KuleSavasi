package com.cayadev.kulesavasi.gun;

import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.item.ModComponents;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** Sağ tuşla ateş eder. Bütün hesap sunucudadır. */
public final class GunItem extends Item {
    private final Gun gun;

    public GunItem(Gun gun, Properties properties) {
        super(properties);
        this.gun = gun;
    }

    public Gun gun() {
        return gun;
    }

    public static Gun of(ItemStack stack) {
        return stack.getItem() instanceof GunItem item ? item.gun : null;
    }

    public static int loaded(ItemStack stack) {
        return stack.getOrDefault(ModComponents.LOADED.get(), 0);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer shooter && GameService.get() != null) {
            GameService.get().guns().shoot(shooter);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack old, ItemStack next, boolean slotChanged) {
        return slotChanged || !old.is(next.getItem());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(Component.translatable("kulesavasi.gun.loaded", loaded(stack), gun.clip()).withStyle(ChatFormatting.GRAY));
        lines.accept(Component.translatable("kulesavasi.gun." + gun.key() + ".special").withStyle(ChatFormatting.DARK_AQUA));
    }
}
