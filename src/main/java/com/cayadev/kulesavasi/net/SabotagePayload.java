package com.cayadev.kulesavasi.net;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.game.GameService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Jeneratör sabotajı 3 aşamalı zamanlama mini oyunu paketleri. */
public final class SabotagePayload {
    private SabotagePayload() {
    }

    /** Sunucu -> İstemci: Jeneratör sabotajı mini oyun ekranını aç. */
    public record Open(BlockPos pos, TeamColor owner) implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(KuleSavasi.id("sabotage_open"));
        public static final StreamCodec<FriendlyByteBuf, Open> CODEC = StreamCodec.ofMember((p, buf) -> {
            buf.writeBlockPos(p.pos);
            buf.writeEnum(p.owner);
        }, buf -> new Open(buf.readBlockPos(), buf.readEnum(TeamColor.class)));

        @Override
        public Type<Open> type() {
            return TYPE;
        }
    }

    /** İstemci -> Sunucu: Mini oyun sonucu (success = 3/3 tamamlandı, false = yanlış zamanlama uyarısı). */
    public record Result(BlockPos pos, boolean success) implements CustomPacketPayload {
        public static final Type<Result> TYPE = new Type<>(KuleSavasi.id("sabotage_result"));
        public static final StreamCodec<FriendlyByteBuf, Result> CODEC = StreamCodec.ofMember((p, buf) -> {
            buf.writeBlockPos(p.pos);
            buf.writeBoolean(p.success);
        }, buf -> new Result(buf.readBlockPos(), buf.readBoolean()));

        @Override
        public Type<Result> type() {
            return TYPE;
        }

        public static void handle(Result payload, IPayloadContext context) {
            if (GameService.get() != null && context.player() instanceof ServerPlayer player) {
                if (payload.success()) {
                    GameService.get().field().completeSabotage(player, payload.pos());
                } else {
                    GameService.get().field().missSabotage(player, payload.pos());
                }
            }
        }
    }
}
