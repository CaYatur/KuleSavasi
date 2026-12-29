package com.cayadev.kulesavasi.mixin;

import com.cayadev.kulesavasi.rules.CommandGuard;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.util.List;
import net.minecraft.commands.arguments.selector.EntitySelector;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntitySelector.class)
abstract class EntitySelectorMixin {
    @ModifyReturnValue(method = "findEntities(Lnet/minecraft/commands/CommandSourceStack;)Ljava/util/List;", at = @At("RETURN"))
    private List<? extends Entity> kulesavasi$reachable(List<? extends Entity> found) {
        return CommandGuard.reachable(found);
    }
}
