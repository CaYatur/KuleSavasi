package com.cayadev.kulesavasi.mixin;

import com.cayadev.kulesavasi.rules.CommandGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.neoforge.NeoForgeAdapter;
import com.sk89q.worldedit.world.World;
import com.sk89q.worldedit.world.block.BaseBlock;
import com.sk89q.worldedit.world.block.BlockState;
import com.sk89q.worldedit.world.block.BlockTypes;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** WorldEdit kopyalarken dünyayı doğrudan okur; rakibin gizli kulesini boş görür. WorldEdit yoksa hiç uygulanmaz. */
@Pseudo
@Mixin(targets = "com.sk89q.worldedit.coremc.internal.CoreMcWorld")
abstract class WorldEditWorldMixin {
    @WrapMethod(method = "getBlock(Lcom/sk89q/worldedit/math/BlockVector3;)Lcom/sk89q/worldedit/world/block/BlockState;", require = 0)
    private BlockState kulesavasi$block(BlockVector3 at, Operation<BlockState> original) {
        return kulesavasi$hidden(at) ? BlockTypes.AIR.getDefaultState() : original.call(at);
    }

    @WrapMethod(method = "getFullBlock(Lcom/sk89q/worldedit/math/BlockVector3;)Lcom/sk89q/worldedit/world/block/BaseBlock;", require = 0)
    private BaseBlock kulesavasi$full(BlockVector3 at, Operation<BaseBlock> original) {
        return kulesavasi$hidden(at) ? BlockTypes.AIR.getDefaultState().toBaseBlock() : original.call(at);
    }

    private boolean kulesavasi$hidden(BlockVector3 at) {
        return CommandGuard.unreadable(NeoForgeAdapter.get().toNativeWorld((World) this), new BlockPos(at.x(), at.y(), at.z()));
    }
}
