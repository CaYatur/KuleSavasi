package com.cayadev.kulesavasi.net;

import com.cayadev.kulesavasi.KuleSavasi;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Oyuncunun baktığı kendi takımının tuzak çekirdeğinin canlı durumu. Yalnız çekirdeğin kendi takımına
 * gönderilir; rakibe hiçbir tuzak bilgisi gitmez.
 */
public record TrapStatusPayload(boolean active, String name, String summary, int state, int seconds, int charges, int maxCharges,
        boolean explosive, int explosives) implements CustomPacketPayload {
    public static final TrapStatusPayload OFF = new TrapStatusPayload(false, "", "", 0, 0, 0, 0, false, 0);
    public static final Type<TrapStatusPayload> TYPE = new Type<>(KuleSavasi.id("trap_status"));
    public static final StreamCodec<FriendlyByteBuf, TrapStatusPayload> CODEC = StreamCodec.ofMember((p, buf) -> {
        buf.writeBoolean(p.active);
        if (!p.active) {
            return;
        }
        buf.writeUtf(p.name, 64);
        buf.writeUtf(p.summary, 256);
        buf.writeVarInt(p.state);
        buf.writeVarInt(p.seconds);
        buf.writeVarInt(p.charges + 1);
        buf.writeVarInt(p.maxCharges);
        buf.writeBoolean(p.explosive);
        buf.writeVarInt(p.explosives);
    }, buf -> {
        if (!buf.readBoolean()) {
            return OFF;
        }
        return new TrapStatusPayload(true, buf.readUtf(64), buf.readUtf(256), buf.readVarInt(), buf.readVarInt(), buf.readVarInt() - 1,
                buf.readVarInt(), buf.readBoolean(), buf.readVarInt());
    });

    @Override
    public Type<TrapStatusPayload> type() {
        return TYPE;
    }
}
