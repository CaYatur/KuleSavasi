package com.cayadev.kulesavasi.mixin;

import com.cayadev.kulesavasi.rules.Context;
import com.cayadev.kulesavasi.rules.WorldGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.redstone.Orientation;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;

/** Bir blok kendi başına çalışırken iş, bulunduğu yerin sahibine yazılır. */
@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class BlockStateBaseMixin {
    @WrapMethod(method = "tick")
    private void kulesavasi$tick(ServerLevel level, BlockPos pos, RandomSource random, Operation<Void> original) {
        kulesavasi$as(level, pos, () -> original.call(level, pos, random));
    }

    @WrapMethod(method = "randomTick")
    private void kulesavasi$randomTick(ServerLevel level, BlockPos pos, RandomSource random, Operation<Void> original) {
        kulesavasi$as(level, pos, () -> original.call(level, pos, random));
    }

    @WrapMethod(method = "handleNeighborChanged")
    private void kulesavasi$neighbor(Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean moved, Operation<Void> original) {
        kulesavasi$as(level, pos, () -> original.call(level, pos, block, orientation, moved));
    }

    @WrapMethod(method = "triggerEvent")
    private boolean kulesavasi$event(Level level, BlockPos pos, int b0, int b1, Operation<Boolean> original) {
        if (!WorldGuard.guarded(level)) {
            return original.call(level, pos, b0, b1);
        }
        Context.push(WorldGuard.machineAt(level, pos));
        try {
            return original.call(level, pos, b0, b1);
        } finally {
            Context.pop();
        }
    }

    private static void kulesavasi$as(Level level, BlockPos pos, Runnable work) {
        if (!WorldGuard.guarded(level)) {
            work.run();
            return;
        }
        Context.push(WorldGuard.machineAt(level, pos));
        try {
            work.run();
        } finally {
            Context.pop();
        }
    }
}
