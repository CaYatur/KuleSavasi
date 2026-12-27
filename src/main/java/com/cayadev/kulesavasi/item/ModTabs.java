package com.cayadev.kulesavasi.item;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.block.ModBlocks;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Yaratıcı menüdeki Kule Savaşı sekmesi: yapımda konacak bütün bloklar. */
public final class ModTabs {
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, KuleSavasi.ID);

    public static final Supplier<CreativeModeTab> BLOCKS = TABS.register("blocks", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.kulesavasi"))
            .icon(() -> new ItemStack(ModBlocks.BENCH.get()))
            .displayItems((parameters, output) -> {
                for (DeferredHolder<Block, ? extends Block> block : ModBlocks.BLOCKS.getEntries()) {
                    if (block.get() != ModBlocks.TRAP_TOP.get() && block.get() != ModBlocks.FALSE_BLOCK.get()
                            && block.get() != ModBlocks.CRATE.get() && block.get() != ModBlocks.COVER.get() && block.get() != ModBlocks.CANNON.get()) {
                        output.accept(block.get());
                    }
                }
                output.accept(ModItems.LINKER.get());
                output.accept(ModItems.REMOTE.get());
                output.accept(ModItems.REPAIR_KIT.get());
            }).build());

    private ModTabs() {
    }
}
