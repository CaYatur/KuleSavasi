package com.cayadev.kulesavasi.block;

import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.PostKind;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.net.ModPayloads;
import com.cayadev.kulesavasi.net.PagePayload;
import com.cayadev.kulesavasi.rules.WorldGuard;
import com.cayadev.kulesavasi.war.Shop;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Savaş atölyesi: takımın puanıyla alışveriş yapılan üs bloğu. */
public final class WorkshopBlock extends PostBlock {
    public WorkshopBlock(Properties properties) {
        super(PostKind.SHOP, properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        GameService game = GameService.get();
        if (player instanceof ServerPlayer user && game != null && game.match() != null && WorldGuard.isArena(level)) {
            Match match = game.match();
            PlayerState self = match.player(user.getUUID());
            PagePayload page = self != null && match.zoneAt(pos.getX(), pos.getY(), pos.getZ()).owner() == self.team() ? Shop.page(game, user, true) : null;
            if (page != null) {
                ModPayloads.sendPage(user, page);
            }
        }
        return InteractionResult.SUCCESS;
    }
}
