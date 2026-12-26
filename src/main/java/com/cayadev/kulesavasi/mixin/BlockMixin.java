package com.cayadev.kulesavasi.mixin;

import com.cayadev.kulesavasi.rules.Context;
import com.cayadev.kulesavasi.rules.WorldGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Block.class)
abstract class BlockMixin {
    /** Komşusu değişen blok (desteği giden meşale gibi) kendi yerinin sahibi adına değişir. */
    @WrapMethod(method = "updateOrDestroy(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;II)V")
    private static void kulesavasi$update(BlockState old, BlockState next, LevelAccessor level, BlockPos pos, int flags, int limit, Operation<Void> original) {
        if (old == next || !(level instanceof Level real) || !WorldGuard.guarded(real)) {
            original.call(old, next, level, pos, flags, limit);
            return;
        }
        Context.push(WorldGuard.machineAt(real, pos));
        try {
            original.call(old, next, level, pos, flags, limit);
        } finally {
            Context.pop();
        }
    }
}
