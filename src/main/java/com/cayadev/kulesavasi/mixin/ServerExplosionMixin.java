package com.cayadev.kulesavasi.mixin;

import com.cayadev.kulesavasi.rules.Context;
import com.cayadev.kulesavasi.rules.RuleEvents;
import com.cayadev.kulesavasi.rules.WorldGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.level.ServerExplosion;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ServerExplosion.class)
abstract class ServerExplosionMixin {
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
