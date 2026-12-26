package com.cayadev.kulesavasi.mixin;

import com.cayadev.kulesavasi.rules.Context;
import com.cayadev.kulesavasi.rules.RuleEvents;
import com.cayadev.kulesavasi.rules.WorldGuard;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerExplosion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerExplosion.class)
abstract class ServerExplosionMixin {
    /** Arenada patlamadan blok eşyası düşmez: yüzlerce eşya hem sunucuyu yorar hem malzeme çoğaltır. */
    @WrapWithCondition(method = "interactWithBlocks", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/Block;popResource(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/item/ItemStack;)V"), require = 0)
    private boolean kulesavasi$noDrops(Level level, BlockPos pos, ItemStack stack) {
        return !WorldGuard.isArena(level);
    }

    @WrapMethod(method = "explode")
    private int kulesavasi$explode(Operation<Integer> original) {
        ServerExplosion self = (ServerExplosion) (Object) this;
        if (!WorldGuard.guarded(self.level())) {
            return original.call();
        }
        Context.push(RuleEvents.actorOf(self));
        try {
            return original.call();
        } finally {
            Context.pop();
        }
    }
}
