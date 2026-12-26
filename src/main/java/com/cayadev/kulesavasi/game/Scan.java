package com.cayadev.kulesavasi.game;

import com.cayadev.kulesavasi.block.ModBlocks;
import com.cayadev.kulesavasi.core.Box;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.TeamState;
import com.cayadev.kulesavasi.rules.Bans;
import com.cayadev.kulesavasi.core.PostKind;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;

/** Savaştan önceki kontrol: takım alanındaki yasak blokları ve sandıklardaki yasak eşyaları arar. */
public final class Scan {
    /** Bulunan sorun: ne ve nerede. */
    public record Finding(String what, BlockPos pos) {
    }

    private static final int LIMIT = 20;
    /** Bulgunun sonunda bu varsa sorun yasak eşya değil, çevresi kapatılmış görev bloğudur. */
    public static final String CLOSED_IN = "!kapali";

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
        for (PostKind kind : List.of(PostKind.DUNGEON, PostKind.BANNER, PostKind.GENERATOR, PostKind.AMMO, PostKind.SHOP)) {
            BlockPos post = Posts.pos(team, kind);
            if (post != null && !reachable(level, area, post)) {
                found.add(new Finding(BuiltInRegistries.BLOCK.getKey(ModBlocks.of(kind)) + CLOSED_IN, post));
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

    /**
     * Görev bloğunun yanından alanın kenarına veya açık havaya yürünebilir mi. Kapılar açık sayılır;
     * merdiven, su ve zıplayarak bir blok çıkmak yol sayılır.
     */
    static boolean reachable(ServerLevel level, Box area, BlockPos post) {
        LongOpenHashSet seen = new LongOpenHashSet();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        for (int y = -1; y <= 1; y++) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                visit(level, post.relative(side).above(y), seen, queue);
            }
        }
        visit(level, post.above(), seen, queue);
        while (!queue.isEmpty()) {
            BlockPos pos = queue.poll();
            boolean edge = pos.getX() <= area.minX() || pos.getX() >= area.maxX() || pos.getZ() <= area.minZ() || pos.getZ() >= area.maxZ();
            if (edge || pos.getY() >= level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) || seen.size() > 300_000) {
                return true;
            }
            BlockState here = level.getBlockState(pos);
            boolean ground = !passable(level, pos.below());
            boolean climb = here.is(BlockTags.CLIMBABLE) || !here.getFluidState().isEmpty();
            if (!ground) {
                visit(level, pos.below(), seen, queue);
            }
            if (climb) {
                visit(level, pos.above(), seen, queue);
            }
            for (Direction side : Direction.Plane.HORIZONTAL) {
                visit(level, pos.relative(side), seen, queue);
                if ((ground || climb) && passable(level, pos.above(2))) {
                    visit(level, pos.relative(side).above(), seen, queue);
                }
            }
        }
        return false;
    }

    /** Oyuncunun ayağı ve başı sığıyorsa sıraya ekler. */
    private static void visit(ServerLevel level, BlockPos pos, LongOpenHashSet seen, ArrayDeque<BlockPos> queue) {
        if (passable(level, pos) && passable(level, pos.above()) && seen.add(pos.asLong())) {
            queue.add(pos);
        }
    }

    private static boolean passable(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isAir() || state.getBlock() instanceof DoorBlock || state.getBlock() instanceof TrapDoorBlock || state.getBlock() instanceof FenceGateBlock
                || state.getCollisionShape(level, pos).isEmpty();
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
