package com.cayadev.kulesavasi.mixin;

import com.cayadev.kulesavasi.game.Veil;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Yapımda rakip alanın parçası, oradaki değişiklikler ve varlıklar oyuncuya hiç gitmez. */
@Mixin(ChunkMap.class)
abstract class ChunkMapMixin {
    @Inject(method = "isChunkTracked", at = @At("HEAD"), cancellable = true)
    private void kulesavasi$hideTracked(ServerPlayer player, int x, int z, CallbackInfoReturnable<Boolean> cir) {
        if (Veil.hidden(player, x, z)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "markChunkPendingToSend(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/level/chunk/LevelChunk;)V", at = @At("HEAD"), cancellable = true)
    private static void kulesavasi$hideChunk(ServerPlayer player, LevelChunk chunk, CallbackInfo ci) {
        if (Veil.hidden(player, chunk.getPos().x(), chunk.getPos().z())) {
            ci.cancel();
        }
    }
}
