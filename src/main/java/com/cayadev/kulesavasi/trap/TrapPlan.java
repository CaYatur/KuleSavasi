package com.cayadev.kulesavasi.trap;

import com.cayadev.kulesavasi.block.ModBlocks;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.TeamState;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.rules.Context;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;

/** Savaş başındaki tuzakların kaydı ve tamirde tek düğmeyle yeniden kurulması. */
public final class TrapPlan {
    private TrapPlan() {
    }

    /** Hazır anındaki çekirdekler. */
    public static void save(GameService game, Match match) {
        for (TeamState team : match.teams()) {
            List<String> plan = new ArrayList<>();
            for (TrapCoreBlockEntity core : game.traps().all(match, team.color())) {
                CompoundTag tag = core.saveWithFullMetadata(game.arena().registryAccess());
                tag.put("blok", BlockState.CODEC.encodeStart(NbtOps.INSTANCE, core.getBlockState()).getOrThrow());
                plan.add(tag.toString());
            }
            match.trapPlans().put(team.color(), plan);
        }
    }

    /**
     * Kaybolan veya değişen çekirdekleri savaş başındaki hâline getirir. Yerine başka blok konmuşsa
     * dokunmaz.
     *
     * @return kurulan veya doldurulan çekirdek sayısı
     */
    public static int renew(GameService game, Match match, TeamColor team) {
        ServerLevel level = game.arena();
        int count = 0;
        for (String text : match.trapPlans().getOrDefault(team, List.of())) {
            CompoundTag tag;
            try {
                tag = TagParser.parseCompoundFully(text);
            } catch (CommandSyntaxException e) {
                continue;
            }
            BlockPos pos = new BlockPos(tag.getIntOr("x", 0), tag.getIntOr("y", 0), tag.getIntOr("z", 0));
            BlockState state = BlockState.CODEC.parse(NbtOps.INSTANCE, tag.get("blok")).result().orElse(ModBlocks.TRAP_CORE.get().defaultBlockState());
            BlockState now = level.getBlockState(pos);
            if (!now.is(ModBlocks.TRAP_CORE.get()) && !now.canBeReplaced()) {
                continue;
            }
            Context.asSystem(() -> level.setBlockAndUpdate(pos, state.setValue(TrapCoreBlock.POWERED, false)));
            if (level.getBlockEntity(pos) instanceof BlockEntity entity) {
                entity.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
                if (entity instanceof TrapCoreBlockEntity core) {
                    Context.asSystem(() -> game.traps().shape(core));
                    game.traps().refill(match, core);
                    count++;
                }
            }
        }
        return count;
    }
}
