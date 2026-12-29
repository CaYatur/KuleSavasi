package com.cayadev.kulesavasi.mixin;

import com.cayadev.kulesavasi.rules.CommandGuard;
import net.minecraft.world.level.BaseCommandBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Komut bloğunun komutu konsoldan gelenden burada ayrılır. */
@Mixin(BaseCommandBlock.class)
abstract class BaseCommandBlockMixin {
    @Inject(method = "performCommand", at = @At(value = "INVOKE", target = "Lnet/minecraft/commands/Commands;performPrefixedCommand(Lnet/minecraft/commands/CommandSourceStack;Ljava/lang/String;)V"))
    private void kulesavasi$mark(CallbackInfoReturnable<Boolean> cir) {
        CommandGuard.commandBlock();
    }
}
