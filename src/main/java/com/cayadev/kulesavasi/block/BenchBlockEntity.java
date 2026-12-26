package com.cayadev.kulesavasi.block;

import com.cayadev.kulesavasi.KuleConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class BenchBlockEntity extends BaseContainerBlockEntity {
    private static final int SIZE = 9;
    private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);

    public BenchBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.BENCH_ENTITY.get(), pos, state);
    }

    /** Her parça, dayanıklılığından bağımsız olarak aynı sürede tam onarılır. */
    static void tick(Level level, BlockPos pos, BlockState state, BenchBlockEntity bench) {
        double speed = com.cayadev.kulesavasi.game.Posts.benchSpeed(level, pos);
        if (speed <= 0) {
            return;
        }
        for (ItemStack stack : bench.items) {
            if (!stack.isEmpty() && stack.isDamaged() && armor(stack)) {
                double each = KuleConfig.BENCH_TIME.get() * 20 / speed / stack.getMaxDamage();
                // Kesirli aralık: oyun saatinin geçtiği her tam adımda bir puan.
                long now = level.getGameTime();
                int points = (int) (Math.floor(now / each) - Math.floor((now - 1) / each));
                if (points > 0) {
                    stack.setDamageValue(Math.max(0, stack.getDamageValue() - points));
                    bench.setChanged();
                }
            }
        }
    }

    private static boolean armor(ItemStack stack) {
        return stack.has(DataComponents.EQUIPPABLE) && stack.isDamageableItem();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return armor(stack);
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("block.kulesavasi.armor_bench");
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> next) {
        items = next;
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return new ChestMenu(MenuType.GENERIC_9x1, id, inventory, this, 1);
    }

    @Override
    public int getContainerSize() {
        return SIZE;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, items);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, items);
    }
}
