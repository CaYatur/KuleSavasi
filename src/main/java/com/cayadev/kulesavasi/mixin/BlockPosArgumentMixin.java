package com.cayadev.kulesavasi.mixin;

import com.cayadev.kulesavasi.rules.CommandGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;

/** /fill, /clone, /data gibi blok yeri alan komutlar yerlerini buradan okur. */
@Mixin(BlockPosArgument.class)
abstract class BlockPosArgumentMixin {
    @WrapMethod(method = "getLoadedBlockPos(Lcom/mojang/brigadier/context/CommandContext;Lnet/minecraft/server/level/ServerLevel;Ljava/lang/String;)Lnet/minecraft/core/BlockPos;")
    private static BlockPos kulesavasi$locate(CommandContext<CommandSourceStack> context, ServerLevel level, String name, Operation<BlockPos> original) throws CommandSyntaxException {
        return CommandGuard.located(context, level, name, original.call(context, level, name));
    }
}
