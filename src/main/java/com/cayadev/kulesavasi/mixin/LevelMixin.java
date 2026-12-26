package com.cayadev.kulesavasi.mixin;

import com.cayadev.kulesavasi.rules.WorldGuard;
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
    @Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z", at = @At("HEAD"), cancellable = true)
    private void kulesavasi$guardChange(BlockPos pos, BlockState state, int flags, int limit, CallbackInfoReturnable<Boolean> cir) {
        if (!WorldGuard.allowChange((Level) (Object) this, pos, state)) {
            cir.setReturnValue(false);
        }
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
