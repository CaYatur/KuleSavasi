package com.cayadev.kulesavasi.net;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.game.GameService;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** [Z] Hızlı Eklenti Ekranı paketi (İstemci -> Sunucu). */
public record RefitPayload(int slotOrdinal, int valueOrdinal) implements CustomPacketPayload {
    public static final Type<RefitPayload> TYPE = new Type<>(KuleSavasi.id("gun_refit"));
    public static final StreamCodec<ByteBuf, RefitPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RefitPayload::slotOrdinal,
            ByteBufCodecs.VAR_INT, RefitPayload::valueOrdinal,
            RefitPayload::new
    );

    @Override
    public Type<RefitPayload> type() {
        return TYPE;
    }

    static void handle(RefitPayload payload, IPayloadContext context) {
        if (GameService.get() != null && context.player() instanceof ServerPlayer player) {
            GameService.get().guns().refit(player, payload.slotOrdinal(), payload.valueOrdinal());
        }
    }
}
