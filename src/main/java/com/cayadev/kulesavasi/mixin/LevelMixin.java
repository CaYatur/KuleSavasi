package com.cayadev.kulesavasi.mixin;

import com.cayadev.kulesavasi.game.Posts;
import com.cayadev.kulesavasi.game.Veil;
import com.cayadev.kulesavasi.rules.WorldGuard;
import com.cayadev.kulesavasi.trap.Traps;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Bütün blok değişikliklerinin geçtiği tek kapı. */
@Mixin(Level.class)
abstract class LevelMixin {
    @WrapMethod(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z")
    private boolean kulesavasi$guardChange(BlockPos pos, BlockState state, int flags, int limit, Operation<Boolean> original) {
        Level level = (Level) (Object) this;
        if (!WorldGuard.allowChange(level, pos, state)) {
            return false;
        }
        if (level.isClientSide() || !WorldGuard.isArena(level)) {
            return original.call(pos, state, flags, limit);
        }
        BlockState old = level.getBlockState(pos);
        boolean changed = original.call(pos, state, flags, limit);
        if (changed) {
            Veil.changed(level, pos, old, state);
            Posts.changed(level, pos, old, state);
            Traps.changed(level, pos, old, state);
        }
        return changed;
    }

    /** Eşya düşürmeden önce bakılır, yoksa engellenen kırma eşya çoğaltırdı. */
    @Inject(method = "destroyBlock", at = @At("HEAD"), cancellable = true)
    private void kulesavasi$guardDestroy(BlockPos pos, boolean drop, @Nullable Entity breaker, int limit, CallbackInfoReturnable<Boolean> cir) {
        Level level = (Level) (Object) this;
        BlockState after = level.getFluidState(pos).createLegacyBlock();
        if (!WorldGuard.allowChange(level, pos, after)) {
            cir.setReturnValue(false);
        }
    }
}
