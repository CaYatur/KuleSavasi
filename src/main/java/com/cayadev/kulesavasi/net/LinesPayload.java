package com.cayadev.kulesavasi.net;

import com.cayadev.kulesavasi.KuleSavasi;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Panonun altına eklenen, oyuncuya özel satırlar: açık oylama, süreler, uyarılar. */
public record LinesPayload(List<Component> lines) implements CustomPacketPayload {
    public static final Type<LinesPayload> TYPE = new Type<>(KuleSavasi.id("lines"));
    public static final StreamCodec<RegistryFriendlyByteBuf, LinesPayload> CODEC = ComponentSerialization.STREAM_CODEC
            .apply(ByteBufCodecs.list()).map(LinesPayload::new, LinesPayload::lines);

    @Override
    public Type<LinesPayload> type() {
        return TYPE;
    }
}
