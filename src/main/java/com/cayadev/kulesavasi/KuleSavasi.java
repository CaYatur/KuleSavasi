package com.cayadev.kulesavasi;

import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.game.ModAttachments;
import com.cayadev.kulesavasi.block.ModBlocks;
import com.cayadev.kulesavasi.clone.ModEntities;
import com.cayadev.kulesavasi.item.ModComponents;
import com.cayadev.kulesavasi.item.ModItems;
import com.cayadev.kulesavasi.item.ModSounds;
import com.cayadev.kulesavasi.item.ModTabs;
import com.cayadev.kulesavasi.net.ModPayloads;
import com.cayadev.kulesavasi.rules.FairPlay;
import com.cayadev.kulesavasi.rules.Hands;
import com.cayadev.kulesavasi.rules.RuleEvents;
import com.cayadev.kulesavasi.trap.Blasts;
import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(KuleSavasi.ID)
public final class KuleSavasi {
    public static final String ID = "kulesavasi";
    public static final Logger LOGGER = LogUtils.getLogger();
    /** Arenaların kurulduğu ayrı dünya. */
    /** Arşivlenen arenaların gezildiği dünya. */
    public static final ResourceKey<Level> MUSEUM = ResourceKey.create(Registries.DIMENSION, id("archive"));
    public static final ResourceKey<Level> ARENA = ResourceKey.create(Registries.DIMENSION, id("arena"));

    public KuleSavasi(IEventBus modBus, ModContainer container) {
        ModBlocks.BLOCKS.register(modBus);
        ModBlocks.ENTITIES.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModComponents.TYPES.register(modBus);
        ModSounds.SOUNDS.register(modBus);
        ModTabs.TABS.register(modBus);
        ModEntities.TYPES.register(modBus);
        modBus.addListener(ModEntities::attributes);
        ModAttachments.TYPES.register(modBus);
        modBus.addListener(ModPayloads::register);
        container.registerConfig(ModConfig.Type.LOCAL, KuleConfig.SPEC, "kulesavasi.toml");
        NeoForge.EVENT_BUS.register(GameService.class);
        NeoForge.EVENT_BUS.register(RuleEvents.class);
        NeoForge.EVENT_BUS.register(com.cayadev.kulesavasi.game.Museum.class);
        NeoForge.EVENT_BUS.register(FairPlay.class);
        NeoForge.EVENT_BUS.register(Hands.class);
        NeoForge.EVENT_BUS.register(Blasts.class);
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }
}
