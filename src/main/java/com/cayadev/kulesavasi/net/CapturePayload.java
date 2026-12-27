package com.cayadev.kulesavasi.net;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.TeamColor;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jspecify.annotations.Nullable;

/**
 * Hedef Karakolu, Gözetleme Kulesi ve İkmal Sandığı için grafiksel ele geçirme çubuğu verisi.
 */
public record CapturePayload(boolean active, int kind, int percent, @Nullable TeamColor team, String teamName,
                             boolean contested, boolean locked, int unlockSeconds, boolean owned) implements CustomPacketPayload {
    public static final int OBJECTIVE = 0;
    public static final int WATCHTOWER = 1;
    public static final int CRATE = 2;

    public static final CapturePayload OFF = new CapturePayload(false, 0, 0, null, "", false, false, 0, false);
    public static final Type<CapturePayload> TYPE = new Type<>(KuleSavasi.id("capture"));
    public static final StreamCodec<FriendlyByteBuf, CapturePayload> CODEC = StreamCodec.ofMember((p, buf) -> {
        buf.writeBoolean(p.active);
        if (!p.active) {
            return;
        }
        buf.writeVarInt(p.kind);
        buf.writeVarInt(p.percent);
        buf.writeVarInt(p.team == null ? -1 : p.team.ordinal());
        buf.writeUtf(p.teamName, 48);
        buf.writeBoolean(p.contested);
        buf.writeBoolean(p.locked);
        buf.writeVarInt(p.unlockSeconds);
        buf.writeBoolean(p.owned);
    }, buf -> {
        if (!buf.readBoolean()) {
            return OFF;
        }
        int kind = buf.readVarInt();
        int percent = Math.clamp(buf.readVarInt(), 0, 100);
        int ord = buf.readVarInt();
        TeamColor[] colors = TeamColor.values();
        TeamColor team = ord >= 0 && ord < colors.length ? colors[ord] : null;
        String teamName = buf.readUtf(48);
        boolean contested = buf.readBoolean();
        boolean locked = buf.readBoolean();
        int unlockSeconds = Math.max(0, buf.readVarInt());
        boolean owned = buf.readBoolean();
        return new CapturePayload(true, kind, percent, team, teamName, contested, locked, unlockSeconds, owned);
    });

    @Override
    public Type<CapturePayload> type() {
        return TYPE;
    }
}
