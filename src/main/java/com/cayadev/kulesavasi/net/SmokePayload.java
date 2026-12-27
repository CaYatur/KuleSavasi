package com.cayadev.kulesavasi.net;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.SmokeCloud;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Aktif hacimsel beyaz sis bulutlarını istemciye bildirir (içeride beyaz sis filtresi için). */
public record SmokePayload(List<SmokeCloud> clouds) implements CustomPacketPayload {
    public static final SmokePayload EMPTY = new SmokePayload(List.of());
    public static final Type<SmokePayload> TYPE = new Type<>(KuleSavasi.id("smoke"));
    public static final StreamCodec<FriendlyByteBuf, SmokePayload> CODEC = StreamCodec.ofMember((payload, buf) -> {
        buf.writeVarInt(payload.clouds.size());
        for (SmokeCloud c : payload.clouds) {
            buf.writeDouble(c.x());
            buf.writeDouble(c.y());
            buf.writeDouble(c.z());
            buf.writeDouble(c.radius());
            buf.writeVarInt(c.ageTicks());
            buf.writeVarInt(c.maxTicks());
        }
    }, buf -> {
        int n = buf.readVarInt();
        List<SmokeCloud> list = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            list.add(new SmokeCloud(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readVarInt(), buf.readVarInt()));
        }
        return new SmokePayload(List.copyOf(list));
    });

    @Override
    public Type<SmokePayload> type() {
        return TYPE;
    }
}
