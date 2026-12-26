package com.cayadev.kulesavasi.trap;

import com.cayadev.kulesavasi.core.trap.Part;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Uzaktan kumanda: sağ tık seçili kanalı çalıştırır, eğilerek sağ tık kanalı değiştirir. Kanal, eşyanın sayısında durur. */
public class RemoteItem extends Item {
    public RemoteItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer user)) {
            return InteractionResult.SUCCESS;
        }
        ItemStack stack = player.getItemInHand(hand);
        int channel = channel(stack);
        if (player.isShiftKeyDown()) {
            channel = channel % Part.REMOTE.max() + 1;
            stack.set(DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag(channel)));
            user.sendOverlayMessage(Component.translatable("kulesavasi.remote.channel", channel));
        } else {
            int count = Traps.remote(user, channel);
            user.sendOverlayMessage(Component.translatable("kulesavasi.remote.sent", channel, count));
            user.getCooldowns().addCooldown(stack, 20);
        }
        return InteractionResult.SUCCESS;
    }

    private static net.minecraft.nbt.CompoundTag tag(int channel) {
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        tag.putInt("kanal", channel);
        return tag;
    }

    private static int channel(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? 1 : Part.REMOTE.clamp(data.copyTag().getIntOr("kanal", 1));
    }
}
