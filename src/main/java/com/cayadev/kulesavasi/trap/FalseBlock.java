package com.cayadev.kulesavasi.trap;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * İçinden geçilen duvar ve zeminin rakibe gönderilen görüntüsü. Oyuncunun bilgisayarı çarpışmayı kendi
 * hesapladığı için gerçek duvar gönderilemez, o yüzden sık kullanılan blokların geçilebilir ikizi vardır.
 */
public class FalseBlock extends Block {
    /** Sıra, model adlarıyla (araclar/varliklar.py) aynı olmalıdır. */
    public static final List<Block> LOOKS = List.of(Blocks.STONE, Blocks.COBBLESTONE, Blocks.STONE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.BRICKS,
            Blocks.OAK_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_PLANKS, Blocks.SMOOTH_STONE, Blocks.DIRT, Blocks.SAND, Blocks.POLISHED_ANDESITE,
            Blocks.OBSIDIAN, Blocks.IRON_BLOCK, Blocks.QUARTZ_BLOCK, Blocks.NETHERITE_BLOCK);
    public static final IntegerProperty LOOK = IntegerProperty.create("gorunum", 0, 15);

    public FalseBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LOOK, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LOOK);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    /** Listede olmayan blok için taş. */
    public static BlockState like(Block block, FalseBlock self) {
        return self.defaultBlockState().setValue(LOOK, Math.max(0, LOOKS.indexOf(block)));
    }
}
