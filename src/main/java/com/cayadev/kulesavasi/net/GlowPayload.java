package com.cayadev.kulesavasi.net;

import com.cayadev.kulesavasi.KuleSavasi;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Yalnız bu oyuncunun duvar arkasından parlak göreceği varlıklar. */
public record GlowPayload(List<Integer> ids) implements CustomPacketPayload {
    public static final Type<GlowPayload> TYPE = new Type<>(KuleSavasi.id("glow"));
    public static final StreamCodec<ByteBuf, GlowPayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), GlowPayload::ids, GlowPayload::new);

    @Override
    public Type<GlowPayload> type() {
        return TYPE;
    }
}
