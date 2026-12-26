package com.cayadev.kulesavasi.mixin;

import com.cayadev.kulesavasi.game.Veil;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.netty.channel.ChannelFutureListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;

/** Oyuncuya giden her paket buradan geçer: görmemesi gereken çıkarılır, kapalı bloklar taşa çevrilir. */
@Mixin(ServerCommonPacketListenerImpl.class)
abstract class ServerCommonPacketListenerImplMixin {
    @WrapMethod(method = "send(Lnet/minecraft/network/protocol/Packet;Lio/netty/channel/ChannelFutureListener;)V")
    private void kulesavasi$filter(Packet<?> packet, @Nullable ChannelFutureListener listener, Operation<Void> original) {
        Packet<?> shown = (Object) this instanceof ServerGamePacketListenerImpl game ? Veil.filter(game.player, packet) : packet;
        if (shown != null) {
            original.call(shown, listener);
        }
    }
}
