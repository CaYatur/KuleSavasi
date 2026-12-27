package com.cayadev.kulesavasi.net;

import com.cayadev.kulesavasi.KuleSavasi;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Seçili çekirdek için ad verme ekranını açar; şu anki adı taşır. */
public record TrapRenamePayload(String current) implements CustomPacketPayload {
    public static final Type<TrapRenamePayload> TYPE = new Type<>(KuleSavasi.id("trap_rename"));
    public static final StreamCodec<FriendlyByteBuf, TrapRenamePayload> CODEC = StreamCodec.ofMember(
            (p, buf) -> buf.writeUtf(p.current, 64), buf -> new TrapRenamePayload(buf.readUtf(64)));

    @Override
    public Type<TrapRenamePayload> type() {
        return TYPE;
    }
}
