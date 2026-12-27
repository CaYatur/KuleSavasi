package com.cayadev.kulesavasi.net;

import com.cayadev.kulesavasi.KuleConfig;
import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.block.ImageFrameBlockEntity;
import com.cayadev.kulesavasi.core.ActionType;
import com.cayadev.kulesavasi.core.ImageFrameSpec;
import com.cayadev.kulesavasi.core.Reason;
import com.cayadev.kulesavasi.game.ImageStore;
import com.cayadev.kulesavasi.rules.WorldGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Resim Panosu istemci-sunucu paketleri. */
public final class ImagePayloads {
    private ImagePayloads() {
    }

    /** Sunucu -> İstemci: Resim Panosu yapılandırma ekranını aç. */
    public record Open(BlockPos pos, String imageId, int width, int height, String fitMode, boolean border, boolean glow, String sourceLabel) implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(KuleSavasi.id("image_open"));
        public static final StreamCodec<FriendlyByteBuf, Open> CODEC = StreamCodec.ofMember((p, buf) -> {
            buf.writeBlockPos(p.pos);
            buf.writeUtf(p.imageId, 64);
            buf.writeVarInt(p.width);
            buf.writeVarInt(p.height);
            buf.writeUtf(p.fitMode, 16);
            buf.writeBoolean(p.border);
            buf.writeBoolean(p.glow);
            buf.writeUtf(p.sourceLabel, 180);
        }, buf -> new Open(buf.readBlockPos(), buf.readUtf(64), buf.readVarInt(), buf.readVarInt(),
                buf.readUtf(16), buf.readBoolean(), buf.readBoolean(), buf.readUtf(180)));

        @Override
        public Type<Open> type() {
            return TYPE;
        }
    }

    /** İstemci -> Sunucu: Pano ayarlarını (boyut, sığdırma, çerçeve, parlaklık, görsel kimliği) kaydet. */
    public record Config(BlockPos pos, String imageId, int width, int height, String fitMode, boolean border, boolean glow, String sourceLabel) implements CustomPacketPayload {
        public static final Type<Config> TYPE = new Type<>(KuleSavasi.id("image_config"));
        public static final StreamCodec<FriendlyByteBuf, Config> CODEC = StreamCodec.ofMember((p, buf) -> {
            buf.writeBlockPos(p.pos);
            buf.writeUtf(p.imageId, 64);
            buf.writeVarInt(p.width);
            buf.writeVarInt(p.height);
            buf.writeUtf(p.fitMode, 16);
            buf.writeBoolean(p.border);
            buf.writeBoolean(p.glow);
            buf.writeUtf(p.sourceLabel, 180);
        }, buf -> new Config(buf.readBlockPos(), buf.readUtf(64), buf.readVarInt(), buf.readVarInt(),
                buf.readUtf(16), buf.readBoolean(), buf.readBoolean(), buf.readUtf(180)));

        @Override
        public Type<Config> type() {
            return TYPE;
        }

        public static void handle(Config payload, IPayloadContext context) {
            if (!(context.player() instanceof ServerPlayer player) || !KuleConfig.CUSTOM_IMAGES.get()) {
                return;
            }
            if (player.blockPosition().distSqr(payload.pos()) > 16 * 16) {
                return;
            }
            if (WorldGuard.guarded(player.level())) {
                Reason reason = WorldGuard.check(player.level(), payload.pos(), WorldGuard.actorOf(player), ActionType.PLACE);
                if (!reason.allowed()) {
                    WorldGuard.deny(player, reason, payload.pos());
                    return;
                }
            }
            if (player.level().getBlockEntity(payload.pos()) instanceof ImageFrameBlockEntity be) {
                String id = payload.imageId().isEmpty() || ImageStore.validId(payload.imageId()) ? payload.imageId() : be.imageId();
                be.configure(id, payload.width(), payload.height(), ImageFrameSpec.FitMode.parse(payload.fitMode()),
                        payload.border(), payload.glow(), payload.sourceLabel());
            }
        }
    }

    /** İstemci -> Sunucu: PNG baytlarının bir parçasını yükle. */
    public record Upload(String imageId, int chunkIndex, int totalChunks, byte[] data) implements CustomPacketPayload {
        public static final Type<Upload> TYPE = new Type<>(KuleSavasi.id("image_upload"));
        public static final StreamCodec<FriendlyByteBuf, Upload> CODEC = StreamCodec.ofMember((p, buf) -> {
            buf.writeUtf(p.imageId, 64);
            buf.writeVarInt(p.chunkIndex);
            buf.writeVarInt(p.totalChunks);
            buf.writeByteArray(p.data);
        }, buf -> new Upload(buf.readUtf(64), buf.readVarInt(), buf.readVarInt(), buf.readByteArray(ImageFrameSpec.CHUNK_BYTES + 64)));

        @Override
        public Type<Upload> type() {
            return TYPE;
        }

        public static void handle(Upload payload, IPayloadContext context) {
            if (context.player() instanceof ServerPlayer player && KuleConfig.CUSTOM_IMAGES.get()) {
                ImageStore.receiveChunk(player, payload);
            }
        }
    }

    /** Sunucu -> İstemci: Önbellekteki PNG baytlarının bir parçasını gönder. */
    public record Data(String imageId, int chunkIndex, int totalChunks, byte[] data) implements CustomPacketPayload {
        public static final Type<Data> TYPE = new Type<>(KuleSavasi.id("image_data"));
        public static final StreamCodec<FriendlyByteBuf, Data> CODEC = StreamCodec.ofMember((p, buf) -> {
            buf.writeUtf(p.imageId, 64);
            buf.writeVarInt(p.chunkIndex);
            buf.writeVarInt(p.totalChunks);
            buf.writeByteArray(p.data);
        }, buf -> new Data(buf.readUtf(64), buf.readVarInt(), buf.readVarInt(), buf.readByteArray(ImageFrameSpec.CHUNK_BYTES + 64)));

        @Override
        public Type<Data> type() {
            return TYPE;
        }
    }

    /** İstemci -> Sunucu: Belirli bir imageId'nin PNG verisini iste. */
    public record Request(String imageId) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(KuleSavasi.id("image_request"));
        public static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.ofMember(
                (p, buf) -> buf.writeUtf(p.imageId, 64),
                buf -> new Request(buf.readUtf(64))
        );

        @Override
        public Type<Request> type() {
            return TYPE;
        }

        public static void handle(Request payload, IPayloadContext context) {
            if (context.player() instanceof ServerPlayer player && ImageStore.validId(payload.imageId())) {
                byte[] bytes = ImageStore.get(player.level().getServer(), payload.imageId());
                if (bytes != null) {
                    ImageStore.sendToPlayer(player, payload.imageId(), bytes);
                }
            }
        }
    }
}
