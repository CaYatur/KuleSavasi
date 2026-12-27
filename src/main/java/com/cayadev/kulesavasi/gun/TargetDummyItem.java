package com.cayadev.kulesavasi.gun;

import com.cayadev.kulesavasi.clone.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Canlı hasar gösteren Hedef Kuklası yerleştirme eşyası. */
public final class TargetDummyItem extends Item {
    public TargetDummyItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (!level.isClientSide() && level instanceof ServerLevel sl) {
            BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
            TargetDummyEntity dummy = new TargetDummyEntity(ModEntities.TARGET_DUMMY.get(), sl);
            float yaw = context.getPlayer() != null ? context.getPlayer().getYRot() + 180F : 0F;
            dummy.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            dummy.setYRot(yaw);
            dummy.setYBodyRot(yaw);
            dummy.setYHeadRot(yaw);
            sl.addFreshEntity(dummy);
            sl.playSound(null, pos, SoundEvents.ARMOR_STAND_PLACE, SoundSource.BLOCKS, 1.0F, 1.0F);
            if (context.getPlayer() == null || !context.getPlayer().getAbilities().instabuild) {
                context.getItemInHand().shrink(1);
            }
        }
        return InteractionResult.SUCCESS;
    }
}
