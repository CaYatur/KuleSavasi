package com.cayadev.kulesavasi.war;

import com.cayadev.kulesavasi.core.RepairArea;
import com.cayadev.kulesavasi.game.GameService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Onarım kiti: bloğa veya patlamış boşluğa nişan alıp sağ tıklanınca 10x10x10 alanı
 * savaş başındaki hâline animasyonlu olarak örer.
 */
public final class RepairKitItem extends Item {
    public RepairKitItem(Properties properties) {
        super(properties);
    }

    /** Oyuncunun baktığı hedef merkez (blok yüzüne veya havadaki patlama boşluğuna 8 blok ışın). */
    public static BlockPos aimTarget(Player player) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 end = eye.add(look.scale(RepairArea.AIR_REACH));
        BlockHitResult hit = player.level().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (hit.getType() == HitResult.Type.BLOCK) {
            return hit.getBlockPos().relative(hit.getDirection());
        }
        return BlockPos.containing(eye.add(look.scale(5.5)));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getPlayer() instanceof ServerPlayer player && GameService.get() != null) {
            BlockPos center = context.getClickedPos().relative(context.getClickedFace());
            if (GameService.get().war().repairs().start(player, center) && !player.isCreative()) {
                context.getItemInHand().shrink(1);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer sp && GameService.get() != null) {
            BlockPos center = aimTarget(sp);
            if (GameService.get().war().repairs().start(sp, center) && !sp.isCreative()) {
                sp.getItemInHand(hand).shrink(1);
            }
        }
        return InteractionResult.SUCCESS;
    }
}
