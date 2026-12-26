package com.cayadev.kulesavasi.net;

import com.cayadev.kulesavasi.KuleSavasi;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Keşif haritasının bir katı.
 *
 * @param floors çizilmiş katlar
 * @param width  satır uzunluğu
 * @param cells  hücreler, satır satır
 */
public record MapPayload(int floor, List<Integer> floors, int width, byte[] cells, int x, int z) implements CustomPacketPayload {
    public static final Type<MapPayload> TYPE = new Type<>(KuleSavasi.id("map"));
    public static final StreamCodec<ByteBuf, MapPayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, MapPayload::floor, ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), MapPayload::floors,
            ByteBufCodecs.VAR_INT, MapPayload::width, ByteBufCodecs.BYTE_ARRAY, MapPayload::cells, ByteBufCodecs.VAR_INT, MapPayload::x, ByteBufCodecs.VAR_INT, MapPayload::z, MapPayload::new);

    @Override
    public Type<MapPayload> type() {
        return TYPE;
    }
}
