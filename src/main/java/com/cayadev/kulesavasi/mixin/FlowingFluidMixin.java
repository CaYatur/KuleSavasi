package com.cayadev.kulesavasi.mixin;

import com.cayadev.kulesavasi.rules.WorldGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sıvı, giremeyeceği yerdeki bloğu kırıp eşyasını düşürmesin diye yayılmadan önce bakılır. */
@Mixin(FlowingFluid.class)
abstract class FlowingFluidMixin {
    @Inject(method = "spreadTo", at = @At("HEAD"), cancellable = true)
    private void kulesavasi$guardSpread(LevelAccessor level, BlockPos pos, BlockState state, Direction direction, FluidState target, CallbackInfo ci) {
        if (level instanceof Level real && !WorldGuard.allowChange(real, pos, target.createLegacyBlock())) {
            ci.cancel();
        }
    }
}
