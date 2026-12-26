package com.cayadev.kulesavasi.block;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.PostKind;
import com.cayadev.kulesavasi.item.ModItems;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(KuleSavasi.ID);
    public static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, KuleSavasi.ID);

    public static final DeferredBlock<BenchBlock> BENCH = post("armor_bench", BenchBlock::new);
    public static final DeferredBlock<PostBlock> DUNGEON = post("dungeon_marker", properties -> new PostBlock(PostKind.DUNGEON, properties));
    public static final DeferredBlock<BannerStandBlock> BANNER = post("banner_stand", properties -> new BannerStandBlock(properties.noOcclusion()));

    public static final Supplier<BlockEntityType<BenchBlockEntity>> BENCH_ENTITY = ENTITIES.register("armor_bench",
            () -> new BlockEntityType<>(BenchBlockEntity::new, BENCH.get()));

    private ModBlocks() {
    }

    /** Patlamaya dayanıklı, pistonla itilmeyen, elle yavaş kırılan blok ve eşyası. */
    static <B extends Block> DeferredBlock<B> post(String name, Function<BlockBehaviour.Properties, B> factory) {
        DeferredBlock<B> block = BLOCKS.registerBlock(name, factory,
                properties -> properties.strength(5, 3_600_000).sound(SoundType.METAL).pushReaction(PushReaction.IMMOVEABLE).noLootTable());
        ModItems.ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    public static Block of(PostKind kind) {
        return switch (kind) {
            case BENCH -> BENCH.get();
            case DUNGEON -> DUNGEON.get();
            case BANNER -> BANNER.get();
        };
    }
}
