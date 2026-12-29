package com.cayadev.kulesavasi.mixin;

import com.cayadev.kulesavasi.rules.CommandGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.brigadier.ParseResults;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.Mixin;

/** Oyuncunun veya komut bloğunun komutu, bitene kadar onun adına çalışır. */
@Mixin(Commands.class)
abstract class CommandsMixin {
    @WrapMethod(method = "performCommand")
    private void kulesavasi$run(ParseResults<CommandSourceStack> parsed, String text, Operation<Void> original) {
        CommandGuard.run(parsed, () -> original.call(parsed, text));
    }
}
