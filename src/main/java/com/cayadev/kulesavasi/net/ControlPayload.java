package com.cayadev.kulesavasi.net;

import com.cayadev.kulesavasi.KuleSavasi;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Klon kontrolü başladı veya bitti (kimlik -1). Açılar, bitince bedenin bakacağı yöndür. */
public record ControlPayload(int entity, float yaw, float pitch) implements CustomPacketPayload {
    public static final Type<ControlPayload> TYPE = new Type<>(KuleSavasi.id("control"));
    public static final StreamCodec<ByteBuf, ControlPayload> CODEC = StreamCodec.composite(ByteBufCodecs.INT, ControlPayload::entity, ByteBufCodecs.FLOAT, ControlPayload::yaw,
            ByteBufCodecs.FLOAT, ControlPayload::pitch, ControlPayload::new);

    @Override
    public Type<ControlPayload> type() {
        return TYPE;
    }
}
