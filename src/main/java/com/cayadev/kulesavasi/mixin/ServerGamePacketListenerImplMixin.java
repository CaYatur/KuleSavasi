package com.cayadev.kulesavasi.mixin;

import com.cayadev.kulesavasi.rules.CommandGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundJigsawGeneratePacket;
import net.minecraft.network.protocol.game.ServerboundSetStructureBlockPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.block.state.properties.StructureMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Yapı ve yapboz bloğunun ekranındaki düğmeler 48 blok öteye yazar ve oradan okur. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerGamePacketListenerImplMixin {
    @Shadow
    public ServerPlayer player;

    @WrapMethod(method = "handleSetStructureBlock")
    private void kulesavasi$structure(ServerboundSetStructureBlockPacket packet, Operation<Void> original) {
        if (packet.getMode() == StructureMode.SAVE && player.level().getServer().isSameThread()) {
            BlockPos from = packet.getPos().offset(packet.getOffset());
            BlockPos to = from.offset(Math.max(0, packet.getSize().getX() - 1), Math.max(0, packet.getSize().getY() - 1), Math.max(0, packet.getSize().getZ() - 1));
            if (CommandGuard.refusesReading(player, player.level(), from, to, "structure_block")) {
                return;
            }
        }
        CommandGuard.run(player, "structure_block", () -> original.call(packet));
    }

    @WrapMethod(method = "handleJigsawGenerate")
    private void kulesavasi$jigsaw(ServerboundJigsawGeneratePacket packet, Operation<Void> original) {
        CommandGuard.run(player, "jigsaw", () -> original.call(packet));
    }
}
