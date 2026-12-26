package com.cayadev.kulesavasi.net;

import com.cayadev.kulesavasi.KuleSavasi;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** /kule komutu menüyü açtırır. */
public record OpenMenuPayload() implements CustomPacketPayload {
    public static final OpenMenuPayload INSTANCE = new OpenMenuPayload();
    public static final Type<OpenMenuPayload> TYPE = new Type<>(KuleSavasi.id("menu"));
    public static final StreamCodec<ByteBuf, OpenMenuPayload> CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<OpenMenuPayload> type() {
        return TYPE;
    }
}
