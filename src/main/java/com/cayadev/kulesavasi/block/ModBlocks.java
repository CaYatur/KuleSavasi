package com.cayadev.kulesavasi.block;

import com.cayadev.kulesavasi.war.CannonBlock;
import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.Blast;
import com.cayadev.kulesavasi.core.PostKind;
import com.cayadev.kulesavasi.item.ModItems;
import com.cayadev.kulesavasi.trap.BlastBlock;
import com.cayadev.kulesavasi.trap.FalseBlock;
import com.cayadev.kulesavasi.trap.TrapCoreBlock;
import com.cayadev.kulesavasi.trap.TrapCoreBlockEntity;
import com.cayadev.kulesavasi.trap.TrapTopBlock;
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

    public static final DeferredBlock<WorkshopBlock> SHOP = post("workshop", WorkshopBlock::new);
    /** İkmal sandığı kırılmaz, yanında beklenerek açılır. */
    public static final DeferredBlock<Block> CRATE = BLOCKS.registerBlock("supply_crate", Block::new,
            properties -> properties.strength(-1, 3600000).sound(SoundType.WOOD).pushReaction(PushReaction.IMMOVEABLE).noLootTable().lightLevel(state -> 10));
    /** Tek patlamada kırılan siper. */
    public static final DeferredBlock<Block> COVER = BLOCKS.registerBlock("pop_cover_block", Block::new,
            properties -> properties.strength(1.2F, 0).sound(SoundType.WOOL).pushReaction(PushReaction.IMMOVEABLE).noLootTable());
    public static final DeferredBlock<CannonBlock> CANNON = cannon();
    public static final DeferredBlock<AmmoRackBlock> AMMO = post("ammo_rack", AmmoRackBlock::new);
    public static final DeferredBlock<PostBlock> GENERATOR = post("generator", properties -> new PostBlock(PostKind.GENERATOR, properties.lightLevel(state -> 7)));

    public static final DeferredBlock<TrapCoreBlock> TRAP_CORE = plain("trap_core", TrapCoreBlock::new, true);
    public static final DeferredBlock<TrapTopBlock> TRAP_TOP = plain("trap_top", TrapTopBlock::new, false);
    public static final DeferredBlock<FalseBlock> FALSE_BLOCK = plain("false_block", FalseBlock::new, false);

    public static final DeferredBlock<BlastBlock> BIG_TNT = blast(Blast.BIG);
    public static final DeferredBlock<BlastBlock> PUSH_TNT = blast(Blast.PUSH);
    public static final DeferredBlock<BlastBlock> SMOKE_TNT = blast(Blast.SMOKE);
    public static final DeferredBlock<BlastBlock> FIRE_TNT = blast(Blast.FIRE);
    public static final DeferredBlock<BlastBlock> BREACH_TNT = blast(Blast.BREACH);
    public static final DeferredBlock<ImageFrameBlock> IMAGE_FRAME = imageFrame();

    public static final Supplier<BlockEntityType<TrapCoreBlockEntity>> TRAP_CORE_ENTITY = ENTITIES.register("trap_core",
            () -> new BlockEntityType<>(TrapCoreBlockEntity::new, TRAP_CORE.get()));
    public static final Supplier<BlockEntityType<BenchBlockEntity>> BENCH_ENTITY = ENTITIES.register("armor_bench",
            () -> new BlockEntityType<>(BenchBlockEntity::new, BENCH.get()));
    public static final Supplier<BlockEntityType<ImageFrameBlockEntity>> IMAGE_FRAME_ENTITY = ENTITIES.register("image_frame",
            () -> new BlockEntityType<>(ImageFrameBlockEntity::new, IMAGE_FRAME.get()));

    private ModBlocks() {
    }

    /** Patlamaya dayanıklı, pistonla itilmeyen, elle yavaş kırılan blok ve eşyası. */
    static <B extends Block> DeferredBlock<B> post(String name, Function<BlockBehaviour.Properties, B> factory) {
        DeferredBlock<B> block = BLOCKS.registerBlock(name, factory,
                properties -> properties.strength(5, 3_600_000).sound(SoundType.METAL).pushReaction(PushReaction.IMMOVEABLE).noLootTable());
        ModItems.ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    /** Tuzak çekirdeği taş kadar dayanıklıdır; eşyası yalnız elle konan için vardır. */
    private static <B extends Block> DeferredBlock<B> plain(String name, Function<BlockBehaviour.Properties, B> factory, boolean item) {
        DeferredBlock<B> block = BLOCKS.registerBlock(name, factory,
                properties -> properties.strength(1.5F, 6).sound(SoundType.STONE).pushReaction(PushReaction.IMMOVEABLE).noLootTable());
        if (item) {
            ModItems.ITEMS.registerSimpleBlockItem(block);
        }
        return block;
    }

    private static DeferredBlock<BlastBlock> blast(Blast kind) {
        DeferredBlock<BlastBlock> block = BLOCKS.registerBlock(kind.key() + "_tnt", properties -> new BlastBlock(kind, properties),
                properties -> properties.instabreak().sound(SoundType.GRASS).ignitedByLava());
        ModItems.ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    private static DeferredBlock<ImageFrameBlock> imageFrame() {
        DeferredBlock<ImageFrameBlock> block = BLOCKS.registerBlock("image_frame", ImageFrameBlock::new,
                properties -> properties.strength(1.5F, 3.0F).sound(SoundType.WOOD).noOcclusion());
        ModItems.ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    private static DeferredBlock<CannonBlock> cannon() {
        DeferredBlock<CannonBlock> block = BLOCKS.registerBlock("siege_cannon", CannonBlock::new,
                properties -> properties.strength(3, 6).sound(SoundType.METAL).pushReaction(PushReaction.IMMOVEABLE).noOcclusion());
        ModItems.ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    public static Block of(PostKind kind) {
        return switch (kind) {
            case BENCH -> BENCH.get();
            case DUNGEON -> DUNGEON.get();
            case BANNER -> BANNER.get();
            case GENERATOR -> GENERATOR.get();
            case AMMO -> AMMO.get();
            case SHOP -> SHOP.get();
        };
    }
}
