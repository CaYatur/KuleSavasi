package com.cayadev.kulesavasi.war;

import com.cayadev.kulesavasi.core.Box;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.RepairArea;
import com.cayadev.kulesavasi.core.RuleEngine;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.Zone;
import com.cayadev.kulesavasi.core.ZoneType;
import com.cayadev.kulesavasi.core.shop.Path;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.item.ModItems;
import com.cayadev.kulesavasi.net.RepairPayload;
import com.cayadev.kulesavasi.rules.Context;
import com.cayadev.kulesavasi.trap.BlastBlock;
import com.cayadev.kulesavasi.trap.Disguised;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.network.PacketDistributor;

/** Onarım kiti: 10x10x10 hacmi savaş başındaki hâline canlı animasyon, ses ve HUD çubuğuyla örer. */
public final class Repairs {
    private static final DustParticleOptions BUILD_CYAN = new DustParticleOptions(0x38E8FF, 1.1F);
    private static final DustParticleOptions BUILD_GOLD = new DustParticleOptions(0xFFD84A, 1.2F);

    private static final class Job {
        UUID user;
        float health;
        BlockPos center;
        List<Map.Entry<BlockPos, BlockState>> blocks;
        int total;
        double progress;
    }

    private final GameService game;
    private final Map<TeamColor, Job> jobs = new EnumMap<>(TeamColor.class);

    Repairs(GameService game) {
        this.game = game;
    }

    public boolean working(TeamColor team) {
        return jobs.containsKey(team);
    }

    /** 10x10x10 hedef kutusunu tarar; onarılacak blok yoksa kiti iade eder. */
    boolean start(ServerPlayer player, BlockPos center) {
        Match match = game.match();
        PlayerState state = match == null ? null : match.player(player.getUUID());
        boolean instant = match != null && RuleEngine.isInstantRepairPhase(match.phase(), match.round());
        if (state == null || (match.phase() != Phase.BATTLE && !instant)) {
            if (state != null && match.phase() == Phase.BUILD && match.round() == 1) {
                return say(player, "nothing");
            }
            return say(player, "own_area");
        }
        Box cube = RepairArea.cube(center.getX(), center.getY(), center.getZ());
        // Kutunun en az bir kısmı kendi takım alanında olmalı (boşluğa nişan alındığında da çalışır).
        Zone centerZone = match.zoneAt(center.getX(), center.getY(), center.getZ());
        Box ownArea = match.layout().area(match.team(state.team()).slot());
        boolean overlapsOwn = cube.maxX() >= ownArea.minX() && cube.minX() <= ownArea.maxX()
                && cube.maxZ() >= ownArea.minZ() && cube.minZ() <= ownArea.maxZ();
        if (!overlapsOwn && !(centerZone.type() == ZoneType.TEAM_AREA && centerZone.owner() == state.team())) {
            return say(player, "own_area");
        }
        if (working(state.team())) {
            return say(player, "busy");
        }
        Job job = new Job();
        job.user = state.id();
        job.health = player.getHealth();
        job.center = center.immutable();
        jobs.put(state.team(), job);

        List<BlockPos> wanted = collectCube(match, state.team(), cube);
        // Geniş okuma kutusu (gerekirse yakındaki hasarı da yakalamak için +2 pay).
        Box readBox = new Box(cube.minX() - 2, 0, cube.minZ() - 2, cube.maxX() + 2, 0, cube.maxZ() + 2);
        int snapRound = instant ? match.round() - 1 : match.round();
        String name = match.id() + "-r" + snapRound + "-bas";
        game.backups().read(name, readBox, view -> {
            if (jobs.get(state.team()) != job) {
                return;
            }
            job.blocks = new ArrayList<>();
            if (view != null) {
                for (BlockPos pos : wanted) {
                    BlockState then = view.apply(pos);
                    if (then != null && missing(pos, then)) {
                        job.blocks.add(Map.entry(pos, then));
                    }
                }
                // Tam 10x10x10 içinde bulunmadıysa +2 genişletilmiş taramayla yakındaki deliği yakala.
                if (job.blocks.isEmpty()) {
                    Box wider = new Box(cube.minX() - 2, cube.minY() - 2, cube.minZ() - 2, cube.maxX() + 2, cube.maxY() + 2, cube.maxZ() + 2);
                    for (BlockPos pos : collectCube(match, state.team(), wider)) {
                        BlockState then = view.apply(pos);
                        if (then != null && missing(pos, then)) {
                            job.blocks.add(Map.entry(pos, then));
                        }
                    }
                }
            }
            job.total = job.blocks.size();
            if (job.total == 0) {
                jobs.remove(state.team());
                sendHud(player, RepairPayload.OFF);
                say(player, "nothing");
                if (!player.isCreative()) {
                    player.getInventory().placeItemBackInInventory(new ItemStack(ModItems.REPAIR_KIT.get()), Prediction.SERVER_ONLY);
                }
            } else if (instant) {
                ServerLevel level = game.arena();
                int placed = 0;
                while (!job.blocks.isEmpty()) {
                    Map.Entry<BlockPos, BlockState> next = job.blocks.removeFirst();
                    BlockPos pos = next.getKey();
                    if (!missing(pos, next.getValue()) || !level.getEntitiesOfClass(LivingEntity.class, new AABB(pos)).isEmpty()) {
                        continue;
                    }
                    Context.asSystem(() -> level.setBlockAndUpdate(pos, next.getValue()));
                    if (placed % 4 == 0) {
                        level.sendParticles(BUILD_CYAN, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 2, 0.35, 0.35, 0.35, 0.02);
                    }
                    placed++;
                }
                jobs.remove(state.team());
                sendHud(player, RepairPayload.OFF);
                level.playSound(null, center, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.9F, 1.4F);
                level.playSound(null, center, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 1.3F);
                level.sendParticles(BUILD_GOLD, center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5, 48, 4.5, 3.5, 4.5, 0.08);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5, 32, 4.2, 3.0, 4.2, 0.04);
                player.sendOverlayMessage(Component.translatable("kulesavasi.repair.done").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
            } else {
                game.arena().playSound(null, center, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.9F, 1.35F);
                sendHud(player, new RepairPayload(true, 0, job.total, center.getX(), center.getY(), center.getZ()));
            }
        });
        return true;
    }

    private static List<BlockPos> collectCube(Match match, TeamColor team, Box cube) {
        List<BlockPos> list = new ArrayList<>();
        int minY = Math.max(match.layout().bottomY(), cube.minY());
        int maxY = Math.min(match.layout().buildTopY(), cube.maxY());
        for (int y = minY; y <= maxY; y++) {
            for (int x = cube.minX(); x <= cube.maxX(); x++) {
                for (int z = cube.minZ(); z <= cube.maxZ(); z++) {
                    Zone zAt = match.zoneAt(x, y, z);
                    if (zAt.type() == ZoneType.TEAM_AREA && zAt.owner() == team) {
                        list.add(new BlockPos(x, y, z));
                    }
                }
            }
        }
        list.sort(Comparator.comparingInt(BlockPos::getY));
        return list;
    }

    private boolean missing(BlockPos pos, BlockState then) {
        return !then.isAir() && then.getFluidState().isEmpty() && !then.hasBlockEntity() && !(then.getBlock() instanceof TntBlock)
                && !(then.getBlock() instanceof Disguised) && !(then.getBlock() instanceof BlastBlock)
                && !(then.getBlock() instanceof com.cayadev.kulesavasi.block.Post) && game.arena().getBlockState(pos).canBeReplaced();
    }

    private boolean say(ServerPlayer player, String key) {
        player.sendOverlayMessage(Component.translatable("kulesavasi.repair." + key).withStyle(ChatFormatting.YELLOW));
        return false;
    }

    private static void sendHud(ServerPlayer player, RepairPayload payload) {
        if (player != null && player.connection.hasChannel(RepairPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, payload);
        }
    }

    void tick(Match match) {
        int now = game.server().getTickCount();
        for (TeamColor team : List.copyOf(jobs.keySet())) {
            Job job = jobs.get(team);
            ServerPlayer player = game.server().getPlayerList().getPlayer(job.user);
            PlayerState state = match.player(job.user);
            if (player == null || state == null || !state.alive() || player.getHealth() < job.health - 0.01F) {
                jobs.remove(team);
                sendHud(player, RepairPayload.OFF);
                if (player != null) {
                    say(player, "stopped");
                }
                continue;
            }
            job.health = Math.max(job.health, player.getHealth());
            if (job.blocks == null) {
                continue;
            }
            double speed = match.team(team).has(Path.CASTLE, 2) ? 2.0 : 1.0;
            job.progress += Math.max(0.45, (double) job.total / Math.max(20, match.rules().repairTime)) * speed;
            int placedThisTick = 0;
            while (job.progress >= 1 && !job.blocks.isEmpty() && placedThisTick < 12) {
                job.progress--;
                lay(job, placedThisTick == 0);
                placedThisTick++;
            }
            int done = job.total - job.blocks.size();
            if (now % 3 == 0) {
                sendHud(player, new RepairPayload(true, done, job.total, job.center.getX(), job.center.getY(), job.center.getZ()));
            }
            if (now % 6 == 0) {
                // Aktif 10x10x10 onarım alanı etrafında tarama kıvılcımları.
                Box c = RepairArea.cube(job.center.getX(), job.center.getY(), job.center.getZ());
                double scanY = c.minY() + (c.maxY() - c.minY() + 1.0) * done / Math.max(1, job.total);
                game.arena().sendParticles(BUILD_CYAN, job.center.getX() + 0.5, scanY, job.center.getZ() + 0.5, 6, 4.2, 0.2, 4.2, 0.02);
            }
            if (job.blocks.isEmpty()) {
                jobs.remove(team);
                sendHud(player, RepairPayload.OFF);
                game.arena().playSound(null, job.center, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 1.3F);
                game.arena().sendParticles(BUILD_GOLD, job.center.getX() + 0.5, job.center.getY() + 0.5, job.center.getZ() + 0.5, 36, 4.5, 3.0, 4.5, 0.06);
                player.sendOverlayMessage(Component.translatable("kulesavasi.repair.done").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
            }
        }
    }

    private void lay(Job job, boolean playSound) {
        ServerLevel level = game.arena();
        Map.Entry<BlockPos, BlockState> next = job.blocks.removeFirst();
        BlockPos pos = next.getKey();
        if (!missing(pos, next.getValue()) || !level.getEntitiesOfClass(LivingEntity.class, new AABB(pos)).isEmpty()) {
            return;
        }
        Context.asSystem(() -> level.setBlockAndUpdate(pos, next.getValue()));
        level.sendParticles(BUILD_CYAN, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 3, 0.35, 0.35, 0.35, 0.02);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 2, 0.3, 0.3, 0.3, 0);
        if (playSound) {
            level.playSound(null, pos, next.getValue().getSoundType().getPlaceSound(), SoundSource.BLOCKS, 0.85F, 1.05F);
        }
    }

    void clear() {
        jobs.clear();
    }
}
