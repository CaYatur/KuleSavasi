package com.cayadev.kulesavasi.net;

import com.cayadev.kulesavasi.KuleSavasi;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Oyuncunun kalkanı ve elindeki silah.
 *
 * @param down      kırık kalkanın dolmasına kalan saniye
 * @param loaded    silahtaki mermi, elde silah yoksa -1
 * @param reload    1 mermisi varken, 0 boşken dolduruyor, doldurmuyorsa -1; ilerlemeyi istemci sayar
 * @param rest      özel atışa kalan saniye
 * @param hits      isabet sayacı; artınca nişan işareti yanar
 * @param headshots kafa vuruşu sayacı; artınca altın-kırmızı kafa isabet işareti yanar
 * @param rapid     hızlı ateş özelliği açık
 * @param ready     sunucu şu an atış kabul eder; istemci alevi ve sesi yalnız o zaman beklemeden üretir
 */
public record GunPayload(boolean on, int shield, int down, int loaded, int clip, int clips, int reload, int rest, int hits, int headshots, boolean rapid, boolean ready) implements CustomPacketPayload {
    public static final GunPayload OFF = new GunPayload(false, 0, 0, -1, 0, 0, -1, 0, 0, 0, false, false);
    /** Elde silah yok ama çekilirse ateş eder. */
    public static final GunPayload IDLE = new GunPayload(false, 0, 0, -1, 0, 0, -1, 0, 0, 0, false, true);
    public static final Type<GunPayload> TYPE = new Type<>(KuleSavasi.id("gun"));
    public static final StreamCodec<FriendlyByteBuf, GunPayload> CODEC = StreamCodec.ofMember((payload, buffer) -> {
        buffer.writeBoolean(payload.on);
        for (int value : new int[] {payload.shield, payload.down, payload.loaded, payload.clip, payload.clips, payload.reload, payload.rest, payload.hits, payload.headshots}) {
            buffer.writeVarInt(value + 1);
        }
        buffer.writeBoolean(payload.rapid);
        buffer.writeBoolean(payload.ready);
    }, buffer -> new GunPayload(buffer.readBoolean(), read(buffer), read(buffer), read(buffer), read(buffer), read(buffer), read(buffer), read(buffer), read(buffer), read(buffer), buffer.readBoolean(), buffer.readBoolean()));

    private static int read(FriendlyByteBuf buffer) {
        return buffer.readVarInt() - 1;
    }

    @Override
    public Type<GunPayload> type() {
        return TYPE;
    }
}
