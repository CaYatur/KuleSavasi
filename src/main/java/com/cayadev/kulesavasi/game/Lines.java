package com.cayadev.kulesavasi.game;

import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.PostKind;
import com.cayadev.kulesavasi.core.Relic;
import com.cayadev.kulesavasi.core.TeamState;
import com.cayadev.kulesavasi.core.Vote;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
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
        if (match.phase() == Phase.ENDED && match.nextRoundLeft() >= 0) {
            lines.add(text("next_round", (match.nextRoundLeft() + 19) / 20).withStyle(ChatFormatting.YELLOW));
        }
        if (match.phase() == Phase.BATTLE) {
            battle(game, match, self, player, lines);
        }
        return lines;
    }

    private static MutableComponent text(String key, Object... args) {
        return Component.translatable("kulesavasi.lines." + key, args);
    }

    private static String clock(int ticks) {
        int seconds = (ticks + 19) / 20;
        return seconds / 60 + ":" + String.format("%02d", seconds % 60);
    }

    private static int percent(int ticks, int of) {
        return Math.min(100, 100 * ticks / Math.max(1, of));
    }

    private static void battle(GameService game, Match match, PlayerState self, ServerPlayer player, List<Component> lines) {
        if (match.paused()) {
            lines.add((match.resumeLeft() >= 0 ? text("resuming", (match.resumeLeft() + 19) / 20) : text("paused")).withStyle(ChatFormatting.AQUA));
            for (TeamState team : match.teams()) {
                if (!team.eliminated()) {
                    lines.add(Component.literal("  ").append(GameService.teamName(team)).append(": ")
                            .append(Component.translatable(team.resumeReady() ? "kulesavasi.hud.ready" : "kulesavasi.hud.not_ready")));
                }
            }
        }
        switch (self.status()) {
            case DOWNED -> {
                lines.add(text("downed", clock(self.left())).withStyle(ChatFormatting.RED));
                if (self.helpTicks() > 0) {
                    lines.add(text("getting_up", percent(self.helpTicks(), match.rules().reviveTime)).withStyle(ChatFormatting.GREEN));
                } else {
                    lines.add(text("downed.hint").withStyle(ChatFormatting.GRAY));
                }
            }
            case CARRIED -> lines.add(text("carried").withStyle(ChatFormatting.RED));
            case CAPTIVE -> {
                lines.add(text("captive", clock(self.left())).withStyle(ChatFormatting.RED));
                if (self.helpTicks() > 0) {
                    lines.add(text("getting_out", percent(self.helpTicks(), match.rules().rescueTime)).withStyle(ChatFormatting.GREEN));
                }
            }
            default -> {
            }
        }
        for (PlayerState other : match.players()) {
            ServerPlayer body = game.server().getPlayerList().getPlayer(other.id());
            if (other == self || body == null || other.alive() || other.dead()) {
                continue;
            }
            if (other.team() == self.team()) {
                String key = other.status() == PlayerState.Status.DOWNED ? "mate.downed" : other.status() == PlayerState.Status.CARRIED ? "mate.carried" : "mate.captive";
                lines.add(text(key, other.name(), clock(other.left()), body.blockPosition().toShortString()).withStyle(ChatFormatting.YELLOW));
                if (self.alive() && other.helpTicks() > 0 && body.distanceToSqr(player) < 9) {
                    lines.add(text("helping", percent(other.helpTicks(), match.rules().reviveTime)).withStyle(ChatFormatting.GREEN));
                }
            } else if (self.alive() && other.status() == PlayerState.Status.DOWNED && body.distanceToSqr(player) < 9) {
                boolean capture = match.rules().captives && match.team(self.team()).post(PostKind.DUNGEON) != null;
                lines.add(text(capture ? player.isShiftKeyDown() ? "capturing" : "finishing.or" : "finishing", percent(other.enemyTicks(), match.rules().finishTime))
                        .withStyle(ChatFormatting.GOLD));
            }
        }
        if (match.carriedBy(self.id()) != null) {
            lines.add(text("carrying").withStyle(ChatFormatting.GOLD));
        }
        for (Relic relic : match.relicsOf(self.id())) {
            lines.add(text(relic.kind() == Relic.Kind.TAG ? "has.tag" : "has.banner").withStyle(ChatFormatting.GOLD));
        }
        int taking = game.field().takingPercent(match, self.id());
        if (taking >= 0) {
            lines.add(text("taking", taking).withStyle(ChatFormatting.GOLD));
        }
        for (Relic relic : match.relics()) {
            if (relic.owner() == self.team() && relic.state() == Relic.State.DROPPED) {
                String at = BlockPos.containing(relic.x(), relic.y(), relic.z()).toShortString();
                lines.add((relic.kind() == Relic.Kind.TAG ? text("tag", match.player(relic.player()).name(), clock(relic.left()), at)
                        : text("banner", clock(relic.left()), at)).withStyle(ChatFormatting.YELLOW));
            } else if (relic.owner() == self.team() && relic.kind() == Relic.Kind.BANNER && relic.state() == Relic.State.CARRIED) {
                lines.add(text("banner.stolen").withStyle(ChatFormatting.RED));
            }
        }
        com.cayadev.kulesavasi.core.Truce truce = match.truceOf(self.team());
        if (truce != null) {
            lines.add(text("truce", clock(truce.left())).withStyle(ChatFormatting.AQUA));
        }
        if (match.rules().shop) {
            lines.add(text("points", match.team(self.team()).points()).withStyle(ChatFormatting.GRAY));
        }
        for (com.cayadev.kulesavasi.core.Crate crate : match.crates()) {
            lines.add((crate.left > 0 ? text("crate.falling", crate.x, crate.z, clock(crate.left)) : text("crate", crate.x, crate.y, crate.z)).withStyle(ChatFormatting.AQUA));
        }
        if (match.watchOwner() != null) {
            lines.add(text("watch.owner", GameService.teamName(match.team(match.watchOwner()))).withColor(match.watchOwner().rgb()));
        } else if (match.watchWorker() != null) {
            lines.add(text("watch.taking", percent(match.watchWork(), match.rules().watchHold)).withStyle(ChatFormatting.GOLD));
        } else {
            lines.add(text("watch.neutral").withStyle(ChatFormatting.GRAY));
        }
        if (match.team(self.team()).fortress() > 0) {
            lines.add(text("fortress", clock(match.team(self.team()).fortress())).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        lines.addAll(game.clones().lines(self.id()));
        for (TeamState team : match.teams()) {
            BlockPos generator = Posts.pos(team, PostKind.GENERATOR);
            boolean close = generator != null && self.alive() && player.distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(generator)) < 9;
            boolean own = team.color() == self.team();
            if (own && team.generatorDown() > 0) {
                lines.add(text("generator.down", clock(team.generatorDown())).withStyle(ChatFormatting.RED));
            }
            if (close && team.generatorWork() > 0) {
                int need = own ? match.rules().generatorFix : match.rules().generatorBreak;
                lines.add(text(own ? "generator.fixing" : "generator.breaking", percent(team.generatorWork(), need)).withStyle(ChatFormatting.GOLD));
            }
        }
        for (BlockPos mark : game.traps().effects().marks(match, self.team())) {
            lines.add(text("mark", mark.toShortString()).withStyle(ChatFormatting.RED));
        }
        if (match.idleOpen()) {
            if (match.idleHolder() != null) {
                lines.add(text("objective.taking", GameService.teamName(match.team(match.idleHolder())), percent(match.idleTicks(), match.rules().idleHold)).withStyle(ChatFormatting.GOLD));
            } else if (match.objectiveOwner() != null) {
                lines.add(text("objective.owner", GameService.teamName(match.team(match.objectiveOwner()))).withColor(match.objectiveOwner().rgb()));
            } else {
                lines.add(text("objective.neutral").withStyle(ChatFormatting.GRAY));
            }
        }
        if (self.lastStand() > 0) {
            lines.add(text("last_stand", clock(self.lastStand())).withStyle(ChatFormatting.GOLD));
        }
        if (game.field().stuck(match, self)) {
            lines.add(text("stuck").withStyle(ChatFormatting.GRAY));
        }
    }
}
