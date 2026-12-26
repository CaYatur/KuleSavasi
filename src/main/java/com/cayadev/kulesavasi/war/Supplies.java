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
import java.util.List;
import java.util.Set;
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

/** Şeride inen ikmal sandıkları ve gözetleme noktası. */
public final class Supplies {
    private static final double REACH = 2.5;
    private static final double WATCH = 3;
    private final GameService game;

    Supplies(GameService game) {
        this.game = game;
    }

    void tick(Match match) {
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

    // --- İkmal sandığı

    /** Atölyeden alınan sahte sandık, gerçeğiyle aynı duyuruyla iner. */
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
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(crate.x, match.layout().buildTopY(), crate.z);
        while (pos.getY() > match.layout().bottomY() + 1 && level.getBlockState(pos.below()).canBeReplaced()) {
            pos.move(0, -1, 0);
        }
        crate.y = pos.getY();
        BlockPos at = pos.immutable();
        Context.asSystem(() -> level.setBlockAndUpdate(at, ModBlocks.CRATE.get().defaultBlockState()));
        level.playSound(null, at, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 3, 0.7F);
        level.sendParticles(ParticleTypes.CLOUD, at.getX() + 0.5, at.getY() + 0.3, at.getZ() + 0.5, 25, 0.6, 0.2, 0.6, 0.05);
        game.broadcast(Component.translatable("kulesavasi.crate.landed", crate.x, crate.y, crate.z).withStyle(ChatFormatting.AQUA));
    }

    private void open(Match match, Crate crate) {
        ServerLevel level = game.arena();
        BlockPos pos = new BlockPos(crate.x, crate.y, crate.z);
        if (!level.getBlockState(pos).is(ModBlocks.CRATE.get())) {
            Context.asSystem(() -> level.setBlockAndUpdate(pos, ModBlocks.CRATE.get().defaultBlockState()));
        }
        ServerPlayer opener = null;
        PlayerState self = null;
        boolean contested = false;
        for (PlayerState state : match.players()) {
            ServerPlayer player = game.server().getPlayerList().getPlayer(state.id());
            if (player == null || !state.alive() || state.protection() > 0 || !WorldGuard.isArena(player.level()) || state.team() == crate.fake
                    || player.position().distanceTo(Vec3.atBottomCenterOf(pos)) > REACH) {
                continue;
            }
            contested |= self != null && self.team() != state.team();
            if (self == null || state.id().equals(crate.opener)) {
                opener = player;
                self = state;
            }
        }
        if (self == null || contested || crate.opener != null && !crate.opener.equals(self.id())) {
            crate.work = 0;
            crate.opener = self == null || contested ? null : self.id();
            return;
        }
        crate.opener = self.id();
        crate.work++;
        if (crate.work % 5 == 0) {
            opener.sendOverlayMessage(Component.translatable("kulesavasi.crate.opening", 100 * crate.work / match.rules().crateOpen));
        }
        if (crate.work < match.rules().crateOpen) {
            return;
        }
        match.crates().remove(crate);
        Context.asSystem(() -> level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
        if (crate.fake != null) {
            game.guns().mark(match, crate.fake, self.id(), 200);
            level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 2, 1.4F);
            level.sendParticles(ParticleTypes.EXPLOSION, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 4, 0.6, 0.4, 0.6, 0);
            Vec3 away = opener.position().subtract(Vec3.atCenterOf(pos)).multiply(1, 0, 1).normalize().scale(1.4).add(0, 0.5, 0);
            opener.setDeltaMovement(away);
            opener.syncVelocity = true;
            game.broadcast(Component.translatable("kulesavasi.crate.fake", self.name()).withStyle(ChatFormatting.GOLD));
            return;
        }
        match.award(self.team(), match.rules().pointsCrate);
        if (level.getRandom().nextInt(3) == 0 || !match.rules().guns) {
            opener.getInventory().placeItemBackInInventory(new ItemStack(ModItems.REPAIR_KIT.get()), Prediction.SERVER_ONLY);
        } else {
            for (PlayerState mate : match.members(self.team())) {
                mate.addClips(1);
            }
            self.addClips(2);
        }
        level.playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 1, 1);
        game.broadcast(Component.translatable("kulesavasi.crate.opened", self.name(), GameService.teamName(match.team(self.team()))).withStyle(ChatFormatting.AQUA));
    }

    void clear(Match match) {
        for (Crate crate : match.crates()) {
            BlockPos pos = new BlockPos(crate.x, crate.y, crate.z);
            if (game.arena().getBlockState(pos).is(ModBlocks.CRATE.get())) {
                Context.asSystem(() -> game.arena().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
            }
        }
        match.crates().clear();
    }

    // --- Gözetleme noktası

    /** Şeritte, ortadaki hareket hedefinden uzakta. */
    public static Vec3 watchPoint(Match match) {
        Vec3 center = GameService.stripCenter(match);
        for (int distance = 20; distance >= 6; distance--) {
            for (int[] side : new int[][] {{0, 1}, {1, 0}, {0, -1}, {-1, 0}}) {
                int x = (int) center.x + side[0] * distance;
                int z = (int) center.z + side[1] * distance;
                if (match.zoneAt(x, (int) center.y, z).type() == ZoneType.STRIP) {
                    return new Vec3(x + 0.5, center.y, z + 0.5);
                }
            }
        }
        return center;
    }

    private void watch(Match match) {
        Vec3 point = watchPoint(match);
        Set<TeamColor> present = EnumSet.noneOf(TeamColor.class);
        for (PlayerState state : match.players()) {
            ServerPlayer player = game.server().getPlayerList().getPlayer(state.id());
            if (player != null && state.alive() && WorldGuard.isArena(player.level()) && Math.abs(player.getY() - point.y) < 5
                    && player.position().subtract(point).horizontalDistance() <= WATCH) {
                present.add(state.team());
            }
        }
        match.holdWatch(present);
        if (game.server().getTickCount() % 10 != 0) {
            return;
        }
        int color = match.watchWorker() != null ? match.watchWorker().rgb() : match.watchOwner() != null ? match.watchOwner().rgb() : 0xB0E0FF;
        DustParticleOptions dust = new DustParticleOptions(color, 1.2F);
        for (int i = 0; i < 12; i++) {
            double angle = Math.PI * 2 * i / 12;
            game.arena().sendParticles(dust, point.x + Math.cos(angle) * WATCH, point.y + 0.2, point.z + Math.sin(angle) * WATCH, 1, 0, 0, 0, 0);
        }
        for (int i = 0; i < 6; i++) {
            game.arena().sendParticles(dust, point.x, point.y + i, point.z, 1, 0, 0, 0, 0);
        }
    }
}
