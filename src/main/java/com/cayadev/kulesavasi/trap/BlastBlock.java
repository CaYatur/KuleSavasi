package com.cayadev.kulesavasi.trap;

import com.cayadev.kulesavasi.core.Blast;
import com.cayadev.kulesavasi.game.ModAttachments;
import com.cayadev.kulesavasi.game.Origin;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Yeni patlayıcı türleri; TNT gibi çakmakla, redstone ile ve patlamayla ateşlenir. */
public class BlastBlock extends TntBlock {
    private final Blast kind;

    public BlastBlock(Blast kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    public Blast kind() {
        return kind;
    }

    @Override
    public boolean onCaughtFire(BlockState state, Level level, BlockPos pos, @Nullable Direction face, @Nullable LivingEntity igniter, ItemStack item) {
        return level instanceof ServerLevel server && Blasts.prime(server, pos, this, igniter, 80, null);
    }

    @Override
    public void wasExploded(ServerLevel level, BlockPos pos, Explosion explosion) {
        Origin origin = explosion.getDirectSourceEntity() != null && explosion.getDirectSourceEntity().hasData(ModAttachments.ORIGIN)
                ? explosion.getDirectSourceEntity().getData(ModAttachments.ORIGIN) : null;
        Blasts.prime(level, pos, this, explosion.getIndirectSourceEntity(), 10 + level.getRandom().nextInt(20), origin);
    }
}
