package com.cayadev.kulesavasi.block;

import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.PostKind;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.rules.WorldGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Mermi rafı: herkes kendi payını alır, rakibin rafından alınmaz. */
public final class AmmoRackBlock extends PostBlock {
    public AmmoRackBlock(Properties properties) {
        super(PostKind.AMMO, properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        GameService game = GameService.get();
        if (player instanceof ServerPlayer user && game != null && game.match() != null && WorldGuard.isArena(level)) {
            Match match = game.match();
            PlayerState self = match.player(user.getUUID());
            if (self != null && match.zoneAt(pos.getX(), pos.getY(), pos.getZ()).owner() == self.team()) {
                game.guns().rack(user);
            }
        }
        return InteractionResult.SUCCESS;
    }
}
