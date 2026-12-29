package com.cayadev.kulesavasi.mixin;

import com.cayadev.kulesavasi.rules.CommandGuard;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.server.commands.SummonCommand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SummonCommand.class)
abstract class SummonCommandMixin {
    @Inject(method = "createEntity", at = @At("HEAD"))
    private static void kulesavasi$guard(CallbackInfoReturnable<Entity> cir, @Local(argsOnly = true) CommandSourceStack source, @Local(argsOnly = true) Vec3 pos) throws CommandSyntaxException {
        CommandGuard.summoning(source.getLevel(), BlockPos.containing(pos));
    }
}
