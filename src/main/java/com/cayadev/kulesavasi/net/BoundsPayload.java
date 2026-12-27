package com.cayadev.kulesavasi.net;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.ArenaLayout;
import com.cayadev.kulesavasi.core.ArenaSettings;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.TeamColor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jspecify.annotations.Nullable;

/**
 * İstemci tarafı ön blok koyma denetimi (hayalet blok / block-glitch tırmanma engeli) için
 * arena geometrisi ve oyuncu kural bağlamı.
 */
public record BoundsPayload(boolean active, Phase phase, int round, @Nullable TeamColor team, boolean alive, boolean editor,
                            boolean wallStanding, int originX, int originZ, ArenaSettings settings,
                            List<@Nullable TeamColor> slots) implements CustomPacketPayload {
    public static final BoundsPayload OFF = new BoundsPayload(false, Phase.LOBBY, 1, null, false, false, false, 0, 0,
            ArenaSettings.defaults(2), List.of());
    public static final Type<BoundsPayload> TYPE = new Type<>(KuleSavasi.id("bounds"));
    public static final StreamCodec<FriendlyByteBuf, BoundsPayload> CODEC = StreamCodec.ofMember((p, buf) -> {
        buf.writeBoolean(p.active);
        if (!p.active) {
            return;
        }
        buf.writeVarInt(p.phase.ordinal());
        buf.writeVarInt(p.round);
        buf.writeVarInt(p.team == null ? -1 : p.team.ordinal());
        buf.writeBoolean(p.alive);
        buf.writeBoolean(p.editor);
        buf.writeBoolean(p.wallStanding);
        buf.writeVarInt(p.originX);
        buf.writeVarInt(p.originZ);
        ArenaSettings s = p.settings;
        buf.writeVarInt(s.teams());
        buf.writeVarInt(s.length());
        buf.writeVarInt(s.width());
        buf.writeVarInt(s.strip());
        buf.writeVarInt(s.buffer());
        buf.writeVarInt(s.outerWall());
        buf.writeVarInt(s.middleWall());
        buf.writeVarInt(s.flightCeiling());
        buf.writeVarInt(s.underground());
        buf.writeVarInt(s.groundY());
        buf.writeVarInt(p.slots.size());
        for (TeamColor c : p.slots) {
            buf.writeVarInt(c == null ? -1 : c.ordinal());
        }
    }, buf -> {
        if (!buf.readBoolean()) {
            return OFF;
        }
        Phase[] phases = Phase.values();
        TeamColor[] colors = TeamColor.values();
        Phase phase = phases[Math.clamp(buf.readVarInt(), 0, phases.length - 1)];
        int round = Math.max(1, buf.readVarInt());
        int tOrd = buf.readVarInt();
        TeamColor team = tOrd >= 0 && tOrd < colors.length ? colors[tOrd] : null;
        boolean alive = buf.readBoolean();
        boolean editor = buf.readBoolean();
        boolean wallStanding = buf.readBoolean();
        int ox = buf.readVarInt();
        int oz = buf.readVarInt();
        ArenaSettings s = new ArenaSettings(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
        int n = buf.readVarInt();
        List<TeamColor> slots = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            int ord = buf.readVarInt();
            slots.add(ord >= 0 && ord < colors.length ? colors[ord] : null);
        }
        return new BoundsPayload(true, phase, round, team, alive, editor, wallStanding, ox, oz, s, slots);
    });

    public ArenaLayout layout() {
        return new ArenaLayout(settings, originX, originZ, slots);
    }

    @Override
    public Type<BoundsPayload> type() {
        return TYPE;
    }
}
