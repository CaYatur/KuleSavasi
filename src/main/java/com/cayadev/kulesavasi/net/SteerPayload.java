package com.cayadev.kulesavasi.net;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.game.GameService;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Kontrol edilen klonun tuşları, her tick bir kez. */
public record SteerPayload(float forward, float strafe, float yaw, float pitch, boolean jump, boolean sprint, boolean sneak, boolean swing, boolean use, boolean leave) implements CustomPacketPayload {
    public static final Type<SteerPayload> TYPE = new Type<>(KuleSavasi.id("steer"));
    public static final StreamCodec<ByteBuf, SteerPayload> CODEC = StreamCodec.ofMember((payload, buffer) -> {
        buffer.writeFloat(payload.forward).writeFloat(payload.strafe).writeFloat(payload.yaw).writeFloat(payload.pitch);
        buffer.writeByte((payload.jump ? 1 : 0) | (payload.sprint ? 2 : 0) | (payload.swing ? 4 : 0)
                | (payload.use ? 8 : 0) | (payload.leave ? 16 : 0) | (payload.sneak ? 32 : 0));
    }, buffer -> {
        float forward = buffer.readFloat();
        float strafe = buffer.readFloat();
        float yaw = buffer.readFloat();
        float pitch = buffer.readFloat();
        int keys = buffer.readByte();
        return new SteerPayload(forward, strafe, yaw, pitch, (keys & 1) != 0, (keys & 2) != 0,
                (keys & 32) != 0, (keys & 4) != 0, (keys & 8) != 0, (keys & 16) != 0);
    });

    @Override
    public Type<SteerPayload> type() {
        return TYPE;
    }

    static void handle(SteerPayload payload, IPayloadContext context) {
        boolean sane = Float.isFinite(payload.forward) && Float.isFinite(payload.strafe) && Float.isFinite(payload.yaw) && Float.isFinite(payload.pitch);
        if (sane && GameService.get() != null && context.player() instanceof ServerPlayer player) {
            GameService.get().clones().steer(player, payload);
        }
    }
}
