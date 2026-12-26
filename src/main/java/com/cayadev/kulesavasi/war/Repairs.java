package com.cayadev.kulesavasi.war;

import com.cayadev.kulesavasi.core.Box;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.Zone;
import com.cayadev.kulesavasi.core.ZoneType;
import com.cayadev.kulesavasi.core.shop.Path;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.rules.Context;
import com.cayadev.kulesavasi.trap.Disguised;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Onarım kiti: 5 x 5 bir yeri savaş başındaki hâline örer. */
public final class Repairs {
    private static final int DEPTH = 3;

    private static final class Job {
        UUID user;
        String name;
        float health;
        /** Yedek okunana kadar boş. */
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

    /** Yapılamıyorsa kit harcanmaz. */
    boolean start(ServerPlayer player, BlockPos clicked, Direction face) {
        Match match = game.match();
        PlayerState state = match == null ? null : match.player(player.getUUID());
        Zone zone = match == null ? Zone.NONE : match.zoneAt(clicked.getX(), clicked.getY(), clicked.getZ());
        if (state == null || match.phase() != com.cayadev.kulesavasi.core.Phase.BATTLE || zone.type() != ZoneType.TEAM_AREA || zone.owner() != state.team()) {
            return say(player, "own_area");
        }
        if (working(state.team())) {
            return say(player, "busy");
        }
        Job job = new Job();
        job.user = state.id();
        job.name = state.name();
        job.health = player.getHealth();
        jobs.put(state.team(), job);
        List<BlockPos> wanted = new ArrayList<>();
        for (int depth = 0; depth < DEPTH; depth++) {
            for (int a = -2; a <= 2; a++) {
                for (int b = -2; b <= 2; b++) {
                    BlockPos pos = clicked.relative(face, -depth);
                    wanted.add(switch (face.getAxis()) {
                        case X -> pos.offset(0, a, b);
                        case Y -> pos.offset(a, 0, b);
                        case Z -> pos.offset(b, a, 0);
                    });
                }
            }
        }
        wanted.removeIf(pos -> match.zoneAt(pos.getX(), pos.getY(), pos.getZ()).owner() != state.team() || match.zoneAt(pos.getX(), pos.getY(), pos.getZ()).type() != ZoneType.TEAM_AREA);
        wanted.sort(java.util.Comparator.comparingInt(BlockPos::getY));
        Box box = new Box(clicked.getX() - 4, 0, clicked.getZ() - 4, clicked.getX() + 4, 0, clicked.getZ() + 4);
        String name = match.id() + "-r" + match.round() + "-bas";
        game.backups().read(name, box, view -> {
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
            }
            job.total = job.blocks.size();
            if (job.total == 0) {
                jobs.remove(state.team());
                say(player, "nothing");
                player.getInventory().placeItemBackInInventory(new net.minecraft.world.item.ItemStack(com.cayadev.kulesavasi.item.ModItems.REPAIR_KIT.get()), net.minecraft.util.Prediction.SERVER_ONLY);
            }
        });
        return true;
    }

    /** O yer savaş başında dolu, şimdi boş mu. Sandık, tuzak ve patlayıcı çoğaltılmaz. */
    private boolean missing(BlockPos pos, BlockState then) {
        return !then.isAir() && then.getFluidState().isEmpty() && !then.hasBlockEntity() && !(then.getBlock() instanceof TntBlock) && !(then.getBlock() instanceof Disguised)
                && !(then.getBlock() instanceof com.cayadev.kulesavasi.trap.BlastBlock) && !(then.getBlock() instanceof com.cayadev.kulesavasi.block.Post) && game.arena().getBlockState(pos).canBeReplaced();
    }

    private boolean say(ServerPlayer player, String key) {
        player.sendOverlayMessage(Component.translatable("kulesavasi.repair." + key).withStyle(ChatFormatting.YELLOW));
        return false;
    }

    void tick(Match match) {
        for (TeamColor team : List.copyOf(jobs.keySet())) {
            Job job = jobs.get(team);
            ServerPlayer player = game.server().getPlayerList().getPlayer(job.user);
            PlayerState state = match.player(job.user);
            if (player == null || state == null || !state.alive() || player.getHealth() < job.health - 0.01F) {
                jobs.remove(team);
                if (player != null) {
                    say(player, "stopped");
                }
                continue;
            }
            job.health = Math.max(job.health, player.getHealth());
            if (job.blocks == null) {
                continue;
            }
            job.progress += (double) job.total / match.rules().repairTime * (match.team(team).has(Path.CASTLE, 2) ? 2 : 1);
            while (job.progress >= 1 && !job.blocks.isEmpty()) {
                job.progress--;
                lay(job);
            }
            int done = job.total - job.blocks.size();
            if (game.server().getTickCount() % 10 == 0) {
                player.sendOverlayMessage(Component.translatable("kulesavasi.repair.progress", 100 * done / Math.max(1, job.total)));
            }
            if (job.blocks.isEmpty()) {
                jobs.remove(team);
                say(player, "done");
            }
        }
    }

    private void lay(Job job) {
        ServerLevel level = game.arena();
        Map.Entry<BlockPos, BlockState> next = job.blocks.removeFirst();
        BlockPos pos = next.getKey();
        // İçinde biri olan yer örülmez.
        if (!missing(pos, next.getValue()) || !level.getEntitiesOfClass(LivingEntity.class, new AABB(pos)).isEmpty()) {
            return;
        }
        Context.asSystem(() -> level.setBlockAndUpdate(pos, next.getValue()));
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 4, 0.4, 0.4, 0.4, 0);
        level.playSound(null, pos, next.getValue().getSoundType().getPlaceSound(), SoundSource.BLOCKS, 0.8F, 1);
    }

    void clear() {
        jobs.clear();
    }
}
