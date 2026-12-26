package com.cayadev.kulesavasi.mixin;

import com.cayadev.kulesavasi.rules.Context;
import com.cayadev.kulesavasi.rules.WorldGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ServerPlayerGameMode.class)
abstract class ServerPlayerGameModeMixin {
    @Shadow
    @Final
    protected ServerPlayer player;

    @WrapMethod(method = "destroyBlock")
    private boolean kulesavasi$destroy(BlockPos pos, Operation<Boolean> original) {
        return kulesavasi$as(player, () -> original.call(pos));
    }

    @WrapMethod(method = "useItem")
    private InteractionResult kulesavasi$use(ServerPlayer user, Level level, ItemStack stack, InteractionHand hand, Operation<InteractionResult> original) {
        return kulesavasi$as(user, () -> original.call(user, level, stack, hand));
    }

    @WrapMethod(method = "useItemOn")
    private InteractionResult kulesavasi$useOn(ServerPlayer user, Level level, ItemStack stack, InteractionHand hand, BlockHitResult hit, Operation<InteractionResult> original) {
        return kulesavasi$as(user, () -> original.call(user, level, stack, hand, hit));
    }

    private static <T> T kulesavasi$as(ServerPlayer player, Supplier<T> work) {
        if (!WorldGuard.guarded(player.level())) {
            return work.get();
        }
        Context.push(WorldGuard.actorOf(player));
        try {
            return work.get();
        } finally {
            Context.pop();
        }
    }
}
