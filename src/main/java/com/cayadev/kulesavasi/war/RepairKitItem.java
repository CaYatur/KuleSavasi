package com.cayadev.kulesavasi.war;

import com.cayadev.kulesavasi.game.GameService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/** Kırık yerin kenarındaki bloğa tıklanınca 5 x 5 alanı yapımdaki hâline örer. */
public final class RepairKitItem extends Item {
    public RepairKitItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getPlayer() instanceof ServerPlayer player && GameService.get() != null
                && GameService.get().war().repairs().start(player, context.getClickedPos(), context.getClickedFace())) {
            context.getItemInHand().shrink(1);
        }
        return InteractionResult.SUCCESS;
    }
}
