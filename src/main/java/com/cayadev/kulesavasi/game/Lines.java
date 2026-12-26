package com.cayadev.kulesavasi.game;

import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.Vote;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Panonun altındaki oyuncuya özel satırlar. */
public final class Lines {
    private Lines() {
    }

    public static List<Component> of(GameService game, ServerPlayer player) {
        List<Component> lines = new ArrayList<>();
        Match match = game.match();
        if (match == null) {
            return lines;
        }
        if (game.backups().percent() >= 0) {
            lines.add(Component.translatable("kulesavasi.lines.restoring", game.backups().percent()).withStyle(ChatFormatting.GOLD));
        }
        PlayerState self = match.player(player.getUUID());
        if (self == null) {
            return lines;
        }
        for (Vote vote : match.votes()) {
            if (vote.asked().contains(self.team()) && vote.answer(self.team()) == null) {
                lines.add(Component.translatable("kulesavasi.lines.vote", (vote.left() + 19) / 20).withStyle(ChatFormatting.AQUA));
            }
        }
        return lines;
    }
}
