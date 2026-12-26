package com.cayadev.kulesavasi.game;

import com.cayadev.kulesavasi.core.Box;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.TeamState;
import com.cayadev.kulesavasi.rules.Bans;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;

/** Savaştan önceki kontrol: takım alanındaki yasak blokları ve sandıklardaki yasak eşyaları arar. */
public final class Scan {
    /** Bulunan sorun: ne ve nerede. */
    public record Finding(String what, BlockPos pos) {
    }

    private static final int LIMIT = 20;

    private Scan() {
    }

    public static List<Finding> team(ServerLevel level, Match match, TeamColor color) {
        List<Finding> found = new ArrayList<>();
        TeamState team = match.team(color);
        Box area = match.layout().area(team.slot());
        for (int cx = area.minX() >> 4; cx <= area.maxX() >> 4; cx++) {
            for (int cz = area.minZ() >> 4; cz <= area.maxZ() >> 4; cz++) {
                blocks(level.getChunk(cx, cz), match, area, found);
                containers(level, level.getChunk(cx, cz), match, area, found);
            }
        }
        AABB space = new AABB(area.minX(), area.minY(), area.minZ(), area.maxX() + 1, area.maxY() + 1, area.maxZ() + 1);
        for (Entity entity : level.getEntities((Entity) null, space, entity -> !(entity instanceof Player))) {
            TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            entity.saveWithoutId(output);
            add(match, level, output.buildResult(), entity.blockPosition(), found);
        }
        return found;
    }

    private static void blocks(LevelChunk chunk, Match match, Box area, List<Finding> found) {
        for (int i = 0; i < chunk.getSectionsCount(); i++) {
            LevelChunkSection section = chunk.getSection(i);
            if (section.hasOnlyAir() || !section.maybeHas(state -> !state.isAir() && Bans.banned(match, state.getBlock().asItem()))) {
                continue;
            }
            int baseY = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(i));
            for (int n = 0; n < 4096 && found.size() < LIMIT; n++) {
                BlockState state = section.getBlockState(n & 15, n >> 8, n >> 4 & 15);
                int x = chunk.getPos().getMinBlockX() + (n & 15);
                int y = baseY + (n >> 8);
                int z = chunk.getPos().getMinBlockZ() + (n >> 4 & 15);
                if (!state.isAir() && area.contains(x, y, z) && Bans.banned(match, state.getBlock().asItem())) {
                    found.add(new Finding(Bans.name(state.getBlock().asItem()), new BlockPos(x, y, z)));
                }
            }
        }
    }

    private static void containers(ServerLevel level, LevelChunk chunk, Match match, Box area, List<Finding> found) {
        for (BlockEntity entity : List.copyOf(chunk.getBlockEntities().values())) {
            BlockPos pos = entity.getBlockPos();
            if (area.contains(pos.getX(), pos.getY(), pos.getZ())) {
                add(match, level, entity.saveWithoutMetadata(level.registryAccess()), pos, found);
            }
        }
    }

    private static void add(Match match, ServerLevel level, CompoundTag tag, BlockPos pos, List<Finding> found) {
        String problem = found.size() < LIMIT ? Bans.problem(match, level.registryAccess(), tag) : null;
        if (problem != null) {
            found.add(new Finding(problem, pos));
        }
    }
}
