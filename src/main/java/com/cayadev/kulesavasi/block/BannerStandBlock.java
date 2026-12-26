package com.cayadev.kulesavasi.block;

import com.cayadev.kulesavasi.core.PostKind;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Sancak yeri: takımın renginde, sancak yerindeyse dikili görünür. */
public class BannerStandBlock extends PostBlock {
    /** Takım renginin sırası. */
    public static final IntegerProperty TEAM = IntegerProperty.create("takim", 0, 7);
    public static final BooleanProperty FILLED = BooleanProperty.create("dolu");
    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 16, 13);

    public BannerStandBlock(Properties properties) {
        super(PostKind.BANNER, properties);
        registerDefaultState(stateDefinition.any().setValue(TEAM, 0).setValue(FILLED, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TEAM, FILLED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return simpleCodec(BannerStandBlock::new);
    }
}
