package com.cayadev.kulesavasi.trap;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/** Rakibin bilgisayarına kendisi değil, kapladığı blok gönderilen blok. */
public interface Disguised {
    BlockState disguise(BlockGetter level, BlockPos pos, BlockState state);
}
