package com.cayadev.kulesavasi.trap;

import com.cayadev.kulesavasi.core.Box;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.rules.Context;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;

/** Yapımda deneme: tuzak bir kukla üstünde çalışır, bitince çevresi denemeden önceki hâline döner. */
public final class Trial {
    private static final int RADIUS = 12;
    private static final int SHORTEST = 60;
    private static final int LONGEST = 900;

    private record Saved(BlockState state, CompoundTag entity) {
    }

    private final GameService game;
    private final Traps traps;
    private final Map<BlockPos, Saved> before = new HashMap<>();
    private final Set<UUID> others = new HashSet<>();
    private AABB space;
    private LivingEntity dummy;
    private UUID starter;
    private int age;

    Trial(GameService game, Traps traps) {
        this.game = game;
        this.traps = traps;
    }

    public boolean running() {
        return space != null;
    }

    LivingEntity dummy() {
        return dummy;
    }

    boolean covers(BlockPos pos) {
        return space != null && space.contains(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
    }

    /** @return aynı anda ikinci deneme veya yanlış aşama ise false */
    public boolean start(ServerPlayer player, TrapCoreBlockEntity core) {
        Match match = game.match();
        if (running() || match.phase() != Phase.BUILD) {
            return false;
        }
        ServerLevel level = game.arena();
        TeamColor team = match.player(player.getUUID()).team();
        Box area = match.layout().area(match.team(team).slot());
        BlockPos center = core.getBlockPos();
        BlockPos low = new BlockPos(Math.max(area.minX(), center.getX() - RADIUS), Math.max(area.minY(), center.getY() - RADIUS), Math.max(area.minZ(), center.getZ() - RADIUS));
        BlockPos high = new BlockPos(Math.min(area.maxX(), center.getX() + RADIUS), Math.min(area.maxY(), center.getY() + RADIUS), Math.min(area.maxZ(), center.getZ() + RADIUS));
        for (BlockPos pos : BlockPos.betweenClosed(low, high)) {
            BlockState state = level.getBlockState(pos);
            BlockEntity entity = level.getBlockEntity(pos);
            before.put(pos.immutable(), new Saved(state, entity == null ? null : entity.saveWithFullMetadata(level.registryAccess())));
        }
        space = new AABB(low.getX(), low.getY(), low.getZ(), high.getX() + 1, high.getY() + 1, high.getZ() + 1);
        for (Entity entity : level.getEntities((Entity) null, space.inflate(4), entity -> true)) {
            others.add(entity.getUUID());
        }
        dummy = EntityTypes.MANNEQUIN.create(level, EntitySpawnReason.TRIGGERED);
        if (dummy != null) {
            dummy.snapTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0);
            level.addFreshEntity(dummy);
        }
        starter = player.getUUID();
        age = 0;
        traps.test(core, dummy == null ? null : dummy.getUUID());
        return true;
    }

    void tick(Match match) {
        if (!running()) {
            return;
        }
        age++;
        boolean busy = traps.busy() || traps.effects().busy();
        if (match.phase() != Phase.BUILD || age >= LONGEST || age >= SHORTEST && !busy) {
            finish();
        }
    }

    /** Alanı geri koyar. Yedek alınmadan ve hazır olunca da çağrılır. */
    public void finish() {
        if (!running()) {
            return;
        }
        ServerLevel level = game.arena();
        traps.reset();
        AABB wide = space.inflate(4);
        space = null;
        for (Entity entity : level.getEntities((Entity) null, wide, entity -> !(entity instanceof ServerPlayer) && !others.contains(entity.getUUID()))) {
            entity.discard();
        }
        Context.asSystem(() -> before.forEach((pos, saved) -> {
            boolean changed = level.getBlockState(pos) != saved.state();
            if (changed) {
                level.setBlock(pos, saved.state(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
            }
            if (saved.entity() != null && level.getBlockEntity(pos) instanceof BlockEntity entity) {
                entity.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved.entity()));
                entity.setChanged();
            }
        }));
        before.clear();
        others.clear();
        if (dummy != null) {
            dummy.discard();
            dummy = null;
        }
        ServerPlayer player = game.server().getPlayerList().getPlayer(starter);
        if (player != null) {
            player.sendOverlayMessage(Component.translatable("kulesavasi.trap.tested").withStyle(ChatFormatting.GREEN));
        }
    }
}
