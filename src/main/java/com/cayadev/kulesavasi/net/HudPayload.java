package com.cayadev.kulesavasi.net;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.TeamColor;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Ekranda ve menüde gösterilenler. İstemci yalnız gösterir, karar vermez.
 *
 * @param active    kurulmuş bir maç var mı
 * @param building  arena kurulum yüzdesi, iş yoksa -1
 * @param own       oyuncunun takımı, yoksa null
 * @param inMatch   oyuncu bu maçta mı
 * @param organizer kurucu düğmelerini görebilir mi
 * @param mates     takım arkadaşlarının kimlikleri (isimlikleri göstermek için)
 */
public record HudPayload(boolean active, boolean arenaReady, int building, Phase phase, int round, int seconds, TeamColor own,
                         boolean inMatch, boolean alive, boolean ready, boolean canRespawn, boolean organizer,
                         List<TeamLine> teams, List<UUID> mates) implements CustomPacketPayload {
    public record TeamLine(TeamColor color, String name, int members, int alive, int lives, boolean ready, boolean eliminated) {
    }

    public static final HudPayload EMPTY = new HudPayload(false, false, -1, Phase.LOBBY, 1, 0, null, false, false, false, false, false, List.of(), List.of());
    public static final Type<HudPayload> TYPE = new Type<>(KuleSavasi.id("hud"));
    public static final StreamCodec<ByteBuf, HudPayload> CODEC = StreamCodec.of((buf, value) -> value.write(new FriendlyByteBuf(buf)), buf -> read(new FriendlyByteBuf(buf)));

    private void write(FriendlyByteBuf buf) {
        buf.writeBoolean(active);
        buf.writeBoolean(arenaReady);
        buf.writeVarInt(building + 1);
        buf.writeEnum(phase);
        buf.writeVarInt(round);
        buf.writeVarInt(seconds);
        buf.writeVarInt(own == null ? 0 : own.ordinal() + 1);
        buf.writeBoolean(inMatch);
        buf.writeBoolean(alive);
        buf.writeBoolean(ready);
        buf.writeBoolean(canRespawn);
        buf.writeBoolean(organizer);
        buf.writeVarInt(teams.size());
        for (TeamLine team : teams) {
            buf.writeEnum(team.color());
            buf.writeUtf(team.name());
            buf.writeVarInt(team.members());
            buf.writeVarInt(team.alive());
            buf.writeVarInt(team.lives());
            buf.writeBoolean(team.ready());
            buf.writeBoolean(team.eliminated());
        }
        buf.writeVarInt(mates.size());
        mates.forEach(buf::writeUUID);
    }

    private static HudPayload read(FriendlyByteBuf buf) {
        boolean active = buf.readBoolean();
        boolean arenaReady = buf.readBoolean();
        int building = buf.readVarInt() - 1;
        Phase phase = buf.readEnum(Phase.class);
        int round = buf.readVarInt();
        int seconds = buf.readVarInt();
        int own = buf.readVarInt();
        boolean inMatch = buf.readBoolean();
        boolean alive = buf.readBoolean();
        boolean ready = buf.readBoolean();
        boolean canRespawn = buf.readBoolean();
        boolean organizer = buf.readBoolean();
        List<TeamLine> teams = new ArrayList<>();
        for (int i = buf.readVarInt(); i > 0; i--) {
            teams.add(new TeamLine(buf.readEnum(TeamColor.class), buf.readUtf(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                    buf.readBoolean(), buf.readBoolean()));
        }
        List<UUID> mates = new ArrayList<>();
        for (int i = buf.readVarInt(); i > 0; i--) {
            mates.add(buf.readUUID());
        }
        return new HudPayload(active, arenaReady, building, phase, round, seconds, own == 0 ? null : TeamColor.values()[own - 1], inMatch, alive,
                ready, canRespawn, organizer, List.copyOf(teams), List.copyOf(mates));
    }

    @Override
    public Type<HudPayload> type() {
        return TYPE;
    }
}
