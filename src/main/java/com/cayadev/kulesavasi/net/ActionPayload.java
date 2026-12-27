package com.cayadev.kulesavasi.net;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.game.GameService;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Tuşla yapılan iş. Bütün denetim sunucudadır, paket yalnız tuşun basıldığını söyler. */
public record ActionPayload(int action) implements CustomPacketPayload {
    public static final int RELOAD = 0;
    public static final int SPECIAL = 1;
    public static final int ADS_ON = 2;
    public static final int ADS_OFF = 3;
    public static final int FIRE = 4;
    public static final int FIRE_MODE = 5;
    public static final Type<ActionPayload> TYPE = new Type<>(KuleSavasi.id("action"));
    public static final StreamCodec<ByteBuf, ActionPayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, ActionPayload::action, ActionPayload::new);

    @Override
    public Type<ActionPayload> type() {
        return TYPE;
    }

    static void handle(ActionPayload payload, IPayloadContext context) {
        if (GameService.get() != null && context.player() instanceof ServerPlayer player) {
            switch (payload.action()) {
                case RELOAD -> GameService.get().guns().reload(player);
                case SPECIAL -> GameService.get().guns().special(player);
                case ADS_ON -> GameService.get().guns().setAds(player, true);
                case ADS_OFF -> GameService.get().guns().setAds(player, false);
                case FIRE -> GameService.get().guns().shoot(player);
                case FIRE_MODE -> GameService.get().guns().cycleFireMode(player);
                default -> {
                }
            }
        }
    }
}
