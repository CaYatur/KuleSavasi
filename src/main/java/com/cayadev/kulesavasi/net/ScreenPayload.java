package com.cayadev.kulesavasi.net;

import com.cayadev.kulesavasi.KuleSavasi;
import java.util.Locale;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** Yalnız oyuncunun kendi ekranında olan etkiler. */
public record ScreenPayload(Kind kind, int ticks) implements CustomPacketPayload {
    public enum Kind {
        FLASH, SHAKE, REVERSE, DEAFEN;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final Type<ScreenPayload> TYPE = new Type<>(KuleSavasi.id("screen"));
    public static final StreamCodec<FriendlyByteBuf, ScreenPayload> CODEC = StreamCodec.of((buf, value) -> {
        buf.writeEnum(value.kind);
        buf.writeVarInt(value.ticks);
    }, buf -> new ScreenPayload(buf.readEnum(Kind.class), buf.readVarInt()));

    public static void send(ServerPlayer player, Kind kind, int ticks) {
        if (ticks > 0 && player.connection.hasChannel(TYPE)) {
            PacketDistributor.sendToPlayer(player, new ScreenPayload(kind, ticks));
        }
    }

    @Override
    public Type<ScreenPayload> type() {
        return TYPE;
    }
}
