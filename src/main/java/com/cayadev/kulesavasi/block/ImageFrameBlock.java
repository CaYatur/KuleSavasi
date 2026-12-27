package com.cayadev.kulesavasi.block;

import com.cayadev.kulesavasi.KuleConfig;
import com.cayadev.kulesavasi.core.ActionType;
import com.cayadev.kulesavasi.core.Reason;
import com.cayadev.kulesavasi.net.ImagePayloads;
import com.cayadev.kulesavasi.rules.WorldGuard;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

/** Duvara yerleştirilebilen, sağ tıkla URL veya yerel dosya yüklenebilen Resim Panosu bloğu. */
public class ImageFrameBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;

    private static final VoxelShape NORTH = Block.box(0, 0, 15, 16, 16, 16);
    private static final VoxelShape SOUTH = Block.box(0, 0, 0, 16, 16, 1);
    private static final VoxelShape WEST = Block.box(15, 0, 0, 16, 16, 16);
    private static final VoxelShape EAST = Block.box(0, 0, 0, 1, 16, 16);

    public ImageFrameBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        Direction facing = face.getAxis().isHorizontal() ? face : context.getHorizontalDirection().getOpposite();
        return defaultBlockState().setValue(FACING, facing);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            case EAST -> EAST;
            default -> NORTH;
        };
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ImageFrameBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        if (!KuleConfig.CUSTOM_IMAGES.get()) {
            serverPlayer.sendOverlayMessage(Component.translatable("kulesavasi.image.disabled").withStyle(ChatFormatting.RED));
            return InteractionResult.CONSUME;
        }
        if (WorldGuard.guarded(level)) {
            Reason reason = WorldGuard.check(level, pos, WorldGuard.actorOf(serverPlayer), ActionType.PLACE);
            if (!reason.allowed()) {
                WorldGuard.deny(serverPlayer, reason, pos);
                return InteractionResult.CONSUME;
            }
        }
        if (level.getBlockEntity(pos) instanceof ImageFrameBlockEntity be && serverPlayer.connection.hasChannel(ImagePayloads.Open.TYPE)) {
            PacketDistributor.sendToPlayer(serverPlayer, new ImagePayloads.Open(pos, be.imageId(), be.widthBlocks(), be.heightBlocks(),
                    be.fitMode().key(), be.border(), be.glow(), be.sourceLabel()));
        }
        return InteractionResult.CONSUME;
    }
}
