package com.cayadev.kulesavasi.net;

import com.cayadev.kulesavasi.KuleSavasi;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Klon kontrolü durumu, kamera açıları, kalan süre ve klon canı (entity == -1 ise çıkış). */
public record ControlPayload(int entity, float yaw, float pitch, int leftTicks, int maxTicks, float health, float maxHealth) implements CustomPacketPayload {
    public static final Type<ControlPayload> TYPE = new Type<>(KuleSavasi.id("control"));
    public static final StreamCodec<FriendlyByteBuf, ControlPayload> CODEC = StreamCodec.ofMember((p, buf) -> {
        buf.writeVarInt(p.entity);
        buf.writeFloat(p.yaw);
        buf.writeFloat(p.pitch);
        buf.writeVarInt(p.leftTicks);
        buf.writeVarInt(p.maxTicks);
        buf.writeFloat(p.health);
        buf.writeFloat(p.maxHealth);
    }, buf -> new ControlPayload(buf.readVarInt(), buf.readFloat(), buf.readFloat(), buf.readVarInt(), buf.readVarInt(), buf.readFloat(), buf.readFloat()));

    @Override
    public Type<ControlPayload> type() {
        return TYPE;
    }
}
