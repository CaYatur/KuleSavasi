package com.cayadev.kulesavasi.trap;

import com.cayadev.kulesavasi.core.trap.Circuit;
import com.cayadev.kulesavasi.core.trap.Part;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Bağlama aleti. Çekirdeğe eğilerek tıklamak onu seçer. Sonra başka çekirdeğe tıklamak ikisini bağlar,
 * başka bloğa tıklamak tetiğin bloğunu, eğilerek tıklamak etkinin noktasını işaretler.
 */
public class LinkerItem extends Item {
    private static final int LASER = 16;

    public LinkerItem(Properties properties) {
        super(properties);
    }

    /** Bloğun kendi menüsünden önce çalışır. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        if (!(context.getPlayer() instanceof ServerPlayer player)) {
            return InteractionResult.SUCCESS;
        }
        BlockPos pos = context.getClickedPos();
        BlockState state = player.level().getBlockState(pos);
        if (TrapCoreBlock.isTop(state)) {
            pos = pos.below();
        }
        Traps traps = com.cayadev.kulesavasi.game.GameService.get().traps();
        TrapCoreBlockEntity clicked = Traps.editable(player, pos);
        TrapCoreBlockEntity selected = Traps.editable(player, traps.selection(player));
        if (clicked != null && (selected == null || clicked == selected || player.isShiftKeyDown())) {
            traps.select(player, pos);
            return say(player, "selected", ChatFormatting.GREEN);
        }
        if (selected == null) {
            return say(player, "none", ChatFormatting.RED);
        }
        if (clicked != null) {
            return wire(player, selected, clicked);
        }
        if (com.cayadev.kulesavasi.rules.WorldGuard.zoneAt(player.level(), pos).owner() != com.cayadev.kulesavasi.rules.WorldGuard.actorOf(player).team()) {
            return say(player, "own_area", ChatFormatting.RED);
        }
        if (!player.isShiftKeyDown() && selected.node.trigger != null && selected.node.trigger.needsTarget()) {
            if (selected.node.trigger == Part.LASER && !straight(selected.getBlockPos(), pos)) {
                return say(player, "laser", ChatFormatting.RED);
            }
            selected.target = pos.immutable();
            selected.setChanged();
            return say(player, "target", ChatFormatting.GREEN);
        }
        // Kapının kendisi, başka yerde tıklanan yüzün önü.
        selected.point = state.getBlock() instanceof net.minecraft.world.level.block.DoorBlock ? pos.immutable() : pos.relative(context.getClickedFace());
        selected.setChanged();
        return say(player, "point", ChatFormatting.GREEN);
    }

    private static boolean straight(BlockPos from, BlockPos to) {
        int dx = Math.abs(from.getX() - to.getX());
        int dy = Math.abs(from.getY() - to.getY());
        int dz = Math.abs(from.getZ() - to.getZ());
        return Math.max(dx, Math.max(dy, dz)) <= LASER;
    }

    private static InteractionResult wire(ServerPlayer player, TrapCoreBlockEntity from, TrapCoreBlockEntity to) {
        long id = to.getBlockPos().asLong();
        if (from.node.wires.remove(id)) {
            from.setChanged();
            return say(player, "unwired", ChatFormatting.YELLOW);
        }
        int reach = from.node.has(Part.WIRELESS) ? 16 : 6;
        if (from.getBlockPos().distManhattan(to.getBlockPos()) > reach && !from.getBlockPos().closerThan(to.getBlockPos(), reach + 0.5)) {
            return say(player, "far", ChatFormatting.RED);
        }
        if (from.node.wires.size() >= Circuit.MAX_WIRES) {
            return say(player, "full", ChatFormatting.RED);
        }
        from.node.wires.add(id);
        from.setChanged();
        return say(player, "wired", ChatFormatting.GREEN);
    }

    private static InteractionResult say(ServerPlayer player, String key, ChatFormatting color) {
        player.sendOverlayMessage(Component.translatable("kulesavasi.linker." + key).withStyle(color));
        return InteractionResult.SUCCESS;
    }
}
