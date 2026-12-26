package com.cayadev.kulesavasi.war;

import com.cayadev.kulesavasi.block.ModBlocks;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.ZoneType;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.rules.WorldGuard;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;

/** Açılır siper: şeritte 3 geniş, 2 yüksek, 60 saniyelik duvar. */
public final class CoverItem extends Item {
    private static final int LASTS = 1200;

    public CoverItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getPlayer() instanceof ServerPlayer player) || GameService.get() == null) {
            return InteractionResult.SUCCESS;
        }
        GameService game = GameService.get();
        Match match = game.match();
        ServerLevel level = player.level();
        BlockPos base = context.getClickedPos().relative(context.getClickedFace());
        if (match == null || match.phase() != Phase.BATTLE || !WorldGuard.isArena(level)) {
            return InteractionResult.FAIL;
        }
        Direction side = player.getDirection().getClockWise();
        BlockState cover = ModBlocks.COVER.get().defaultBlockState();
        List<BlockPos> wall = new ArrayList<>();
        for (int i = -1; i <= 1; i++) {
            for (int y = 0; y <= 1; y++) {
                wall.add(base.relative(side, i).above(y));
            }
        }
        boolean strip = wall.stream().allMatch(pos -> match.zoneAt(pos.getX(), pos.getY(), pos.getZ()).type() == ZoneType.STRIP);
        // Siperin üstüne siper konmaz, kule yerine geçmez.
        boolean stacked = wall.stream().anyMatch(pos -> level.getBlockState(pos.below()).is(cover.getBlock()) && !wall.contains(pos.below()));
        if (!strip || stacked || !level.getBlockState(base.below()).isSolidRender()) {
            player.sendOverlayMessage(Component.translatable(strip ? "kulesavasi.cover.stacked" : "kulesavasi.cover.strip").withStyle(ChatFormatting.RED));
            return InteractionResult.FAIL;
        }
        int placed = 0;
        for (BlockPos pos : wall) {
            if (level.getBlockState(pos).canBeReplaced() && game.traps().effects().temps().put(pos, cover, LASTS)) {
                placed++;
            }
        }
        if (placed == 0) {
            return InteractionResult.FAIL;
        }
        level.playSound(null, base, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 1, 0.8F);
        context.getItemInHand().shrink(1);
        return InteractionResult.SUCCESS;
    }

    /** Patlama siperin bir bloğuna değdiyse hepsi kırılır. */
    public static void shatter(ServerLevel level, List<BlockPos> affected) {
        Set<BlockPos> found = new HashSet<>();
        List<BlockPos> open = new ArrayList<>();
        for (BlockPos pos : affected) {
            if (level.getBlockState(pos).is(ModBlocks.COVER.get())) {
                open.add(pos);
            }
        }
        while (!open.isEmpty() && found.size() < 64) {
            BlockPos pos = open.removeLast();
            if (found.add(pos.immutable())) {
                for (Direction side : Direction.values()) {
                    if (level.getBlockState(pos.relative(side)).is(ModBlocks.COVER.get())) {
                        open.add(pos.relative(side));
                    }
                }
            }
        }
        found.removeIf(affected::contains);
        affected.addAll(found);
    }
}
