package com.cayadev.kulesavasi.trap;

import com.cayadev.kulesavasi.core.Blast;
import com.cayadev.kulesavasi.game.ModAttachments;
import com.cayadev.kulesavasi.game.Origin;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Yeni patlayıcı türleri; normal TNT ile aynı fizik ve yanıcılığa sahiptir:
 * çakmak, ateş topu, alevli ok, yakındaki ateş/lav, redstone, fırlatıcı ve patlamayla ateşlenir.
 */
public class BlastBlock extends TntBlock {
    /** Normal TNT ile aynı NeoForge yanıcılık değerleri. */
    public static final int FLAMMABILITY = 100;
    public static final int FIRE_SPREAD = 15;

    private final Blast kind;

    public BlastBlock(Blast kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    public Blast kind() {
        return kind;
    }

    @Override
    public boolean isFlammable(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return true;
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return FLAMMABILITY;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return FIRE_SPREAD;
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
