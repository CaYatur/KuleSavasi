package com.cayadev.kulesavasi.war;

import com.cayadev.kulesavasi.block.ModBlocks;
import com.cayadev.kulesavasi.core.Box;
import com.cayadev.kulesavasi.core.Crate;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.ZoneType;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.item.ModItems;
import com.cayadev.kulesavasi.rules.Context;
import com.cayadev.kulesavasi.rules.WorldGuard;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Şeride inen basılı tutmalı çekişmeli ikmal sandıkları ve güney yan kanattaki gözetleme kulesi. */
public final class Supplies {
    private static final double REACH = 4.2;
    private static final double WATCH_RADIUS = 4.5;
    private static final int HOLD_WINDOW_TICKS = 7;

    private record Hold(BlockPos pos, int untilTick) {
    }

    private final GameService game;
    private final Map<UUID, Hold> holding = new HashMap<>();

    Supplies(GameService game) {
        this.game = game;
    }

    void clear(Match match) {
        holding.clear();
        ServerLevel level = game.arena();
        Context.asSystem(() -> {
            for (Crate crate : match.crates()) {
                BlockPos pos = new BlockPos(crate.x, crate.y, crate.z);
                if (level.getBlockState(pos).is(ModBlocks.CRATE.get())) {
                    level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                }
            }
        });
        match.crates().clear();
    }

    /** Oyuncu ikmal sandığına sağ tıklayıp basılı tuttuğunda çağrılır. */
    public void holdCrate(ServerPlayer player, BlockPos pos) {
        int now = game.server().getTickCount();
        holding.put(player.getUUID(), new Hold(pos.immutable(), now + HOLD_WINDOW_TICKS));
    }

    void tick(Match match) {
        int now = game.server().getTickCount();
        holding.values().removeIf(h -> h.untilTick() < now);
        if (match.crateDue()) {
            call(match, null, match.rules().crateNotice);
        }
        for (Crate crate : List.copyOf(match.crates())) {
            if (crate.left > 0) {
                falling(match, crate);
            } else {
                open(match, crate);
            }
        }
        if (match.rules().watch) {
            watch(match);
        }
    }

    // --- İkmal sandığı (basılı tutmalı, sıfırlanmayan çekişmeli tug-of-war)

    void fake(Match match, TeamColor team) {
        call(match, team, 400);
    }

    public Crate call(Match match, TeamColor fake, int notice) {
        Box box = match.layout().inner();
        int y = match.layout().groundY() + 1;
        RandomSource random = game.arena().getRandom();
        Crate crate = new Crate();
        Vec3 center = GameService.stripCenter(match);
        crate.x = (int) center.x;
        crate.z = (int) center.z;
        for (int i = 0; i < 400; i++) {
            int x = box.minX() + random.nextInt(box.sizeX());
            int z = box.minZ() + random.nextInt(box.sizeZ());
            if (match.zoneAt(x, y, z).type() == ZoneType.STRIP && match.zoneAt(x + 1, y, z + 1).type() == ZoneType.STRIP && match.zoneAt(x - 1, y, z - 1).type() == ZoneType.STRIP) {
                crate.x = x;
                crate.z = z;
                break;
            }
        }
        crate.y = y;
        crate.left = Math.max(1, notice);
        crate.fake = fake;
        match.crates().add(crate);
        game.broadcast(Component.translatable("kulesavasi.crate.called", crate.x, crate.z, notice / 20).withStyle(ChatFormatting.AQUA));
        return crate;
    }

    private void falling(Match match, Crate crate) {
        ServerLevel level = game.arena();
        crate.left--;
        if (crate.left % 10 == 0) {
            for (int i = 0; i < 14; i++) {
                level.sendParticles(ParticleTypes.END_ROD, crate.x + 0.5, crate.y + i * 1.5, crate.z + 0.5, 1, 0, 0, 0, 0);
            }
        }
        if (crate.left > 0) {
            return;
        }
        BlockPos pos = new BlockPos(crate.x, crate.y, crate.z);
        Context.asSystem(() -> level.setBlockAndUpdate(pos, ModBlocks.CRATE.get().defaultBlockState()));
        level.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 1.5F, 0.8F);
        game.broadcast(Component.translatable("kulesavasi.crate.landed", crate.x, crate.z).withStyle(ChatFormatting.GOLD));
    }

    private void open(Match match, Crate crate) {
        ServerLevel level = game.arena();
        BlockPos pos = new BlockPos(crate.x, crate.y, crate.z);
        int now = game.server().getTickCount();
        Set<TeamColor> activeTeams = EnumSet.noneOf(TeamColor.class);
        List<ServerPlayer> holders = new java.util.ArrayList<>();
        ServerPlayer lastHolder = null;
        for (PlayerState state : match.players()) {
            if (!state.alive()) {
                continue;
            }
            ServerPlayer player = game.server().getPlayerList().getPlayer(state.id());
            Hold h = holding.get(state.id());
            if (player != null && WorldGuard.isArena(player.level()) && h != null && h.untilTick() >= now && h.pos().equals(pos)
                    && player.position().distanceTo(Vec3.atCenterOf(pos)) <= REACH) {
                activeTeams.add(state.team());
                holders.add(player);
                lastHolder = player;
            }
        }
        int goal = match.rules().crateOpen;
        TeamColor winner = crate.step(activeTeams, goal);
        int pct = crate.percent(goal);
        if (crate.contested) {
            if (now % 5 == 0) {
                Component msg = Component.translatable("kulesavasi.capture.contested", pct).withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
                for (ServerPlayer p : holders) {
                    p.sendOverlayMessage(msg);
                }
                level.sendParticles(new DustParticleOptions(0xFF4040, 1.4F), crate.x + 0.5, crate.y + 1.3, crate.z + 0.5, 10, 0.5, 0.3, 0.5, 0);
            }
            if (now % 15 == 0) {
                level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.8F, 0.6F);
            }
            return;
        }
        if (!holders.isEmpty()) {
            int color = crate.holder != null ? crate.holder.rgb() : 0xFFFFFF;
            Component ownerName = crate.holder != null ? GameService.teamName(match.team(crate.holder)) : Component.empty();
            Component msg = Component.translatable("kulesavasi.crate.progress", ownerName, pct).withColor(color);
            for (ServerPlayer p : holders) {
                p.sendOverlayMessage(msg);
            }
            if (now % 6 == 0) {
                level.sendParticles(new DustParticleOptions(color, 1.1F), crate.x + 0.5, crate.y + 1.2, crate.z + 0.5, 6, 0.4, 0.3, 0.4, 0);
            }
            if (now % 10 == 0) {
                level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.5F, 0.9F + pct / 150.0F);
            }
        } else if (crate.work > 0 && crate.holder != null && now % 15 == 0) {
            // Kalıcı ilerlemeyi sandık üstünde takım renginde göster.
            level.sendParticles(new DustParticleOptions(crate.holder.rgb(), 0.9F), crate.x + 0.5, crate.y + 1.2, crate.z + 0.5, 4, 0.3, 0.2, 0.3, 0);
        }
        if (winner == null) {
            return;
        }
        match.crates().remove(crate);
        Context.asSystem(() -> level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
        if (crate.fake != null && crate.fake != winner && lastHolder != null) {
            level.playSound(null, pos, SoundEvents.TNT_PRIMED, SoundSource.BLOCKS, 1.2F, 1.2F);
            level.sendParticles(ParticleTypes.EXPLOSION, crate.x + 0.5, crate.y + 0.5, crate.z + 0.5, 2, 0.2, 0.2, 0.2, 0);
            game.guns().mark(match, crate.fake, lastHolder.getUUID(), 200);
            lastHolder.sendOverlayMessage(Component.translatable("kulesavasi.crate.fake").withStyle(ChatFormatting.RED));
            return;
        }
        if (lastHolder != null) {
            lastHolder.getInventory().placeItemBackInInventory(new ItemStack(ModItems.CLIP.get(), 2), Prediction.SERVER_ONLY);
            lastHolder.getInventory().placeItemBackInInventory(new ItemStack(ModBlocks.PUSH_TNT.get(), 1), Prediction.SERVER_ONLY);
        }
        match.award(winner, match.rules().pointsCrate);
        level.playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 1, 1.2F);
        game.broadcast(Component.translatable("kulesavasi.crate.opened", GameService.teamName(match.team(winner)), match.rules().pointsCrate).withStyle(ChatFormatting.GOLD));
    }

    // --- Güney yan kanattaki Gözetleme Kulesi (tug-of-war + çekişmeli)

    public static Vec3 watchPoint(Match match) {
        int[] wc = match.layout().watchCenter();
        return new Vec3(wc[0] + 0.5, wc[1], wc[2] + 0.5);
    }

    private void watch(Match match) {
        Vec3 point = watchPoint(match);
        Set<TeamColor> present = EnumSet.noneOf(TeamColor.class);
        List<ServerPlayer> inside = new java.util.ArrayList<>();
        for (PlayerState state : match.players()) {
            if (!state.alive()) {
                continue;
            }
            ServerPlayer player = game.server().getPlayerList().getPlayer(state.id());
            if (player != null && WorldGuard.isArena(player.level())) {
                double dx = player.getX() - point.x;
                double dz = player.getZ() - point.z;
                if (dx * dx + dz * dz <= WATCH_RADIUS * WATCH_RADIUS && player.getY() >= point.y - 1 && player.getY() <= point.y + 13) {
                    present.add(state.team());
                    inside.add(player);
                }
            }
        }
        match.holdWatch(present);
        int now = game.server().getTickCount();
        int pct = match.rules().watchHold <= 0 ? 0 : Math.clamp((int) Math.round(match.watchWork() * 100.0 / match.rules().watchHold), 0, 100);
        if (match.watchContested() && now % 5 == 0) {
            Component msg = Component.translatable("kulesavasi.capture.contested", pct).withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
            for (ServerPlayer p : inside) {
                p.sendOverlayMessage(msg);
            }
        } else if (!inside.isEmpty() && match.watchWorker() != null && now % 5 == 0) {
            Component name = GameService.teamName(match.team(match.watchWorker()));
            Component msg = Component.translatable("kulesavasi.watch.progress", name, pct).withColor(match.watchWorker().rgb());
            for (ServerPlayer p : inside) {
                p.sendOverlayMessage(msg);
            }
        }
        if (now % 10 != 0) {
            return;
        }
        int color = match.watchContested() ? 0xFF4040 : match.watchWorker() != null ? match.watchWorker().rgb() : match.watchOwner() != null ? match.watchOwner().rgb() : 0xB0E0FF;
        DustParticleOptions dust = new DustParticleOptions(color, 1.3F);
        double deckY = point.y + 7.2;
        for (int i = 0; i < 12; i++) {
            double angle = Math.PI * 2 * i / 12;
            game.arena().sendParticles(dust, point.x + Math.cos(angle) * 3.0, deckY, point.z + Math.sin(angle) * 3.0, 1, 0, 0, 0, 0);
        }
        for (int i = 0; i < 5; i++) {
            game.arena().sendParticles(dust, point.x, deckY + i, point.z, 1, 0, 0, 0, 0);
        }
    }
}
