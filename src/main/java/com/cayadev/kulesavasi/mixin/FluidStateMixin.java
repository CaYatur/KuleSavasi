package com.cayadev.kulesavasi.mixin;

import com.cayadev.kulesavasi.rules.Context;
import com.cayadev.kulesavasi.rules.WorldGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(FluidState.class)
abstract class FluidStateMixin {
    @WrapMethod(method = "tick")
    private void kulesavasi$tick(ServerLevel level, BlockPos pos, BlockState state, Operation<Void> original) {
        if (!WorldGuard.guarded(level)) {
            original.call(level, pos, state);
            return;
        }
        Context.push(WorldGuard.machineAt(level, pos));
        try {
            original.call(level, pos, state);
        } finally {
            Context.pop();
        }
    }

    @WrapMethod(method = "randomTick")
    private void kulesavasi$randomTick(ServerLevel level, BlockPos pos, RandomSource random, Operation<Void> original) {
        if (!WorldGuard.guarded(level)) {
            original.call(level, pos, random);
            return;
        }
        Context.push(WorldGuard.machineAt(level, pos));
        try {
            original.call(level, pos, random);
        } finally {
            Context.pop();
        }
    }
}
