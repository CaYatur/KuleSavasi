package com.cayadev.kulesavasi;

import com.cayadev.kulesavasi.block.ModBlocks;
import com.cayadev.kulesavasi.clone.ModEntities;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.game.ModAttachments;
import com.cayadev.kulesavasi.item.ModComponents;
import com.cayadev.kulesavasi.item.ModItems;
import com.cayadev.kulesavasi.item.ModParticles;
import com.cayadev.kulesavasi.item.ModSounds;
import com.cayadev.kulesavasi.item.ModTabs;
import com.cayadev.kulesavasi.net.ModPayloads;
import com.cayadev.kulesavasi.rules.FairPlay;
import com.cayadev.kulesavasi.rules.Hands;
import com.cayadev.kulesavasi.rules.RuleEvents;
import com.cayadev.kulesavasi.trap.BlastBlock;
import com.cayadev.kulesavasi.trap.Blasts;
import com.mojang.logging.LogUtils;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DispenserBlock;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(KuleSavasi.ID)
public final class KuleSavasi {
    public static final String ID = "kulesavasi";
    public static final Logger LOGGER = LogUtils.getLogger();
    public static final ResourceKey<Level> MUSEUM = ResourceKey.create(Registries.DIMENSION, id("archive"));
    public static final ResourceKey<Level> ARENA = ResourceKey.create(Registries.DIMENSION, id("arena"));

    public KuleSavasi(IEventBus modBus, ModContainer container) {
        ModBlocks.BLOCKS.register(modBus);
        ModBlocks.ENTITIES.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModComponents.TYPES.register(modBus);
        ModSounds.SOUNDS.register(modBus);
        ModParticles.TYPES.register(modBus);
        ModTabs.TABS.register(modBus);
        ModEntities.TYPES.register(modBus);
        modBus.addListener(ModEntities::attributes);
        ModAttachments.TYPES.register(modBus);
        modBus.addListener(ModPayloads::register);
        modBus.addListener(KuleSavasi::commonSetup);
        container.registerConfig(ModConfig.Type.LOCAL, KuleConfig.SPEC, "kulesavasi.toml");
        NeoForge.EVENT_BUS.register(GameService.class);
        NeoForge.EVENT_BUS.register(RuleEvents.class);
        NeoForge.EVENT_BUS.register(com.cayadev.kulesavasi.game.Museum.class);
        NeoForge.EVENT_BUS.register(FairPlay.class);
        NeoForge.EVENT_BUS.register(com.cayadev.kulesavasi.rules.Sweep.class);
        NeoForge.EVENT_BUS.register(com.cayadev.kulesavasi.rules.CommandGuard.class);
        if (net.neoforged.fml.ModList.get().isLoaded("worldedit")) {
            NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStartedEvent event) -> worldEdit());
        }
        NeoForge.EVENT_BUS.register(Hands.class);
        NeoForge.EVENT_BUS.register(com.cayadev.kulesavasi.gun.GunWear.class);
        NeoForge.EVENT_BUS.register(Blasts.class);
        com.cayadev.kulesavasi.game.Show.register(modBus);
    }

    private static void worldEdit() {
        try {
            com.cayadev.kulesavasi.compat.WorldEditBridge.start();
        } catch (LinkageError e) {
            com.cayadev.kulesavasi.rules.CommandGuard.worldEditUnknown();
            LOGGER.error("Bu WorldEdit sürümü tanınmıyor, komutları arenada kapalı tutulacak", e);
        }
    }

    private static void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            // Tüm özel TNT'ler fırlatıcı (Dispenser) ile normal TNT gibi ateşlenebilir (#26).
            for (var deferred : List.of(ModBlocks.BIG_TNT, ModBlocks.PUSH_TNT, ModBlocks.SMOKE_TNT, ModBlocks.FIRE_TNT, ModBlocks.BREACH_TNT)) {
                BlastBlock blast = deferred.get();
                DispenserBlock.registerBehavior(blast.asItem(), new DefaultDispenseItemBehavior() {
                    @Override
                    protected ItemStack execute(BlockSource source, ItemStack stack) {
                        ServerLevel level = source.level();
                        BlockPos pos = source.pos().relative(source.state().getValue(DispenserBlock.FACING));
                        if (Blasts.prime(level, pos, blast, null, 80, null)) {
                            stack.shrink(1);
                        }
                        return stack;
                    }
                });
            }
        });
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }
}
