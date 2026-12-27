package com.cayadev.kulesavasi.net;

import com.cayadev.kulesavasi.KuleSavasi;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Aktif onarım kiti ilerlemesini ve 10x10x10 merkezini istemciye bildirir. */
public record RepairPayload(boolean active, int done, int total, int cx, int cy, int cz) implements CustomPacketPayload {
    public static final RepairPayload OFF = new RepairPayload(false, 0, 0, 0, 0, 0);
    public static final Type<RepairPayload> TYPE = new Type<>(KuleSavasi.id("repair"));
    public static final StreamCodec<FriendlyByteBuf, RepairPayload> CODEC = StreamCodec.ofMember((p, buf) -> {
        buf.writeBoolean(p.active);
        if (!p.active) {
            return;
        }
        buf.writeVarInt(p.done);
        buf.writeVarInt(p.total);
        buf.writeVarInt(p.cx);
        buf.writeVarInt(p.cy);
        buf.writeVarInt(p.cz);
    }, buf -> buf.readBoolean()
            ? new RepairPayload(true, buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt())
            : OFF);

    @Override
    public Type<RepairPayload> type() {
        return TYPE;
    }
}
