package com.cayadev.kulesavasi.game;

import com.cayadev.kulesavasi.core.TeamColor;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;

/**
 * Bir varlığın sahibi. Oyuncu çıksa da kaybolmasın diye kimlik ve takım olarak saklanır.
 */
public record Origin(Optional<TeamColor> team, Optional<UUID> player) {
    public static final Origin NONE = new Origin(Optional.empty(), Optional.empty());
    private static final Codec<TeamColor> COLOR = Codec.STRING.xmap(TeamColor::valueOf, TeamColor::name);
    public static final Codec<Origin> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            COLOR.optionalFieldOf("team").forGetter(Origin::team),
            UUIDUtil.CODEC.optionalFieldOf("player").forGetter(Origin::player)
    ).apply(instance, Origin::new));

    public TeamColor teamOrNull() {
        return team.orElse(null);
    }

    public UUID playerOrNull() {
        return player.orElse(null);
    }
}
