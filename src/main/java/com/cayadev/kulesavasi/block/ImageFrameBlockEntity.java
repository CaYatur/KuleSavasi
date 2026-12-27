package com.cayadev.kulesavasi.block;

import com.cayadev.kulesavasi.core.ImageFrameSpec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** Oyun içi yeniden boyutlandırılabilir tam renkli Resim Panosu verisi. */
public class ImageFrameBlockEntity extends BlockEntity {
    private String imageId = "";
    private int width = 2;
    private int height = 2;
    private ImageFrameSpec.FitMode fitMode = ImageFrameSpec.FitMode.FIT;
    private boolean border = true;
    private boolean glow = false;
    private String sourceLabel = "";

    public ImageFrameBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.IMAGE_FRAME_ENTITY.get(), pos, state);
    }

    public String imageId() {
        return imageId;
    }

    public int widthBlocks() {
        return width;
    }

    public int heightBlocks() {
        return height;
    }

    public ImageFrameSpec.FitMode fitMode() {
        return fitMode;
    }

    public boolean border() {
        return border;
    }

    public boolean glow() {
        return glow;
    }

    public String sourceLabel() {
        return sourceLabel;
    }

    public void configure(String imageId, int width, int height, ImageFrameSpec.FitMode fitMode, boolean border, boolean glow, String sourceLabel) {
        this.imageId = imageId == null ? "" : imageId;
        this.width = ImageFrameSpec.clampBlocks(width);
        this.height = ImageFrameSpec.clampBlocks(height);
        this.fitMode = fitMode == null ? ImageFrameSpec.FitMode.FIT : fitMode;
        this.border = border;
        this.glow = glow;
        this.sourceLabel = sourceLabel == null ? "" : sourceLabel.substring(0, Math.min(sourceLabel.length(), 180));
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("image_id", imageId);
        output.putInt("width", width);
        output.putInt("height", height);
        output.putString("fit", fitMode.key());
        output.putBoolean("border", border);
        output.putBoolean("glow", glow);
        output.putString("source", sourceLabel);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        imageId = input.getStringOr("image_id", "");
        width = ImageFrameSpec.clampBlocks(input.getIntOr("width", 2));
        height = ImageFrameSpec.clampBlocks(input.getIntOr("height", 2));
        fitMode = ImageFrameSpec.FitMode.parse(input.getStringOr("fit", "fit"));
        border = input.getBooleanOr("border", true);
        glow = input.getBooleanOr("glow", false);
        sourceLabel = input.getStringOr("source", "");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
