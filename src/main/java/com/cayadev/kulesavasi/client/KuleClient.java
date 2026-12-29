package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.KuleConfig;
import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.block.ModBlocks;
import com.cayadev.kulesavasi.core.ActionType;
import com.cayadev.kulesavasi.core.Actor;
import com.cayadev.kulesavasi.core.ArenaLayout;
import com.cayadev.kulesavasi.core.Reason;
import com.cayadev.kulesavasi.core.RuleEngine;
import com.cayadev.kulesavasi.item.ModParticles;
import com.cayadev.kulesavasi.net.ActionPayload;
import com.cayadev.kulesavasi.net.BoundsPayload;
import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.gun.GunItem;
import com.cayadev.kulesavasi.item.ModItems;
import com.cayadev.kulesavasi.net.CombatEventPayload;
import com.cayadev.kulesavasi.net.ControlPayload;
import com.cayadev.kulesavasi.net.GlowPayload;
import com.cayadev.kulesavasi.net.GunPayload;
import com.cayadev.kulesavasi.net.HudPayload;
import com.cayadev.kulesavasi.net.ImagePayloads;
import com.cayadev.kulesavasi.net.LinesPayload;
import com.cayadev.kulesavasi.net.MapPayload;
import com.cayadev.kulesavasi.net.OpenMenuPayload;
import com.cayadev.kulesavasi.net.PagePayload;
import com.cayadev.kulesavasi.net.ScreenPayload;
import com.cayadev.kulesavasi.net.RepairPayload;
import com.cayadev.kulesavasi.net.SmokePayload;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.debug.GameModeSwitcherScreen;
import net.minecraft.locale.Language;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.TriState;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** İstemci tarafı: ekran bilgisi, menü, isimlikler, FPS animasyon, beyaz sis, resim panosu ve hayalet blok koruması. */
@Mod(value = KuleSavasi.ID, dist = Dist.CLIENT)
public final class KuleClient {
    private static final KeyMapping.Category CATEGORY = new KeyMapping.Category(KuleSavasi.id("main"));
    private static final KeyMapping MENU = new KeyMapping("key.kulesavasi.menu", InputConstants.KEY_K, CATEGORY);
    static final KeyMapping RELOAD = new KeyMapping("key.kulesavasi.reload", InputConstants.KEY_R, CATEGORY);
    static final KeyMapping SPECIAL = new KeyMapping("key.kulesavasi.special", InputConstants.KEY_V, CATEGORY);
    static final KeyMapping ADS = new KeyMapping("key.kulesavasi.ads", InputConstants.UNKNOWN.getValue(), CATEGORY);
    static final KeyMapping REFIT = new KeyMapping("key.kulesavasi.refit", InputConstants.KEY_Z, CATEGORY);
    static final KeyMapping FIRE_MODE = new KeyMapping("key.kulesavasi.fire_mode", InputConstants.KEY_B, CATEGORY);
    static final KeyMapping INSPECT = new KeyMapping("key.kulesavasi.inspect", InputConstants.KEY_Y, CATEGORY);
    static final KeyMapping TOGGLE_HUD = new KeyMapping("key.kulesavasi.toggle_hud", InputConstants.KEY_H, CATEGORY);

    private static HudPayload hud = HudPayload.EMPTY;
    private static BoundsPayload bounds = BoundsPayload.OFF;
    private static ArenaLayout clientLayout;
    private static List<Component> lines = List.of();

    public KuleClient(IEventBus modBus) {
        modBus.addListener(KuleClient::registerKeys);
        modBus.addListener(KuleClient::registerLayers);
        modBus.addListener(KuleClient::registerPayloads);
        modBus.addListener(KuleClient::registerRenderers);
        modBus.addListener(KuleClient::registerParticles);
        modBus.addListener(KuleClient::registerItemExtensions);
        modBus.addListener(SmokePipelines::register);
        NeoForge.EVENT_BUS.register(KuleClient.class);
        NeoForge.EVENT_BUS.register(GunHud.class);
        NeoForge.EVENT_BUS.register(ScreenEffects.class);
        NeoForge.EVENT_BUS.register(GunAnimator.class);
        NeoForge.EVENT_BUS.register(SmokeClouds.class);
        NeoForge.EVENT_BUS.register(RepairHud.class);
        NeoForge.EVENT_BUS.register(CloneControl.class);
        NeoForge.EVENT_BUS.register(BulletHoleDecals.class);
        NeoForge.EVENT_BUS.register(GunFx.class);
    }

    public static HudPayload hud() {
        return hud;
    }

    static List<Component> lines() {
        return lines;
    }

    static void toggleWarHud() {
        boolean next = !KuleConfig.SHOW_WAR_HUD.get();
        KuleConfig.SHOW_WAR_HUD.set(next);
        KuleConfig.SHOW_WAR_HUD.save();
        if (Minecraft.getInstance().player != null) {
            Minecraft.getInstance().player.sendOverlayMessage(
                    Component.translatable(next ? "kulesavasi.hud.shown" : "kulesavasi.hud.hidden").withStyle(ChatFormatting.AQUA));
        }
    }

    private static void show(PagePayload page) {
        Minecraft game = Minecraft.getInstance();
        if (page.id().equals("silahlar")) {
            if (game.gui.screen() instanceof GunPickScreen open) {
                open.update(page);
            } else if (page.open()) {
                game.gui.setScreen(new GunPickScreen(page));
            }
            return;
        }
        if (game.gui.screen() instanceof PageScreen open && (page.open() || open.page().id().equals(page.id()))) {
            open.update(page);
        } else if (page.open()) {
            game.gui.setScreen(new PageScreen(page));
        }
    }

    private static void registerKeys(RegisterKeyMappingsEvent event) {
        event.registerCategory(CATEGORY);
        event.register(MENU);
        event.register(RELOAD);
        event.register(SPECIAL);
        event.register(ADS);
        event.register(REFIT);
        event.register(FIRE_MODE);
        event.register(INSPECT);
        event.register(TOGGLE_HUD);
    }

    private static void registerParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModParticles.WHITE_SMOKE.get(), WhiteSmokeParticle.Provider::new);
        event.registerSpriteSet(ModParticles.INFERNO_FLAME.get(), InfernoFlameParticle.Provider::new);
        event.registerSpriteSet(ModParticles.SHELL_CASING.get(), ShellCasingParticle::brass);
        event.registerSpriteSet(ModParticles.SHELL_HULL.get(), ShellCasingParticle::hull);
        event.registerSpriteSet(ModParticles.GUN_SMOKE.get(), GunParticle::smoke);
        event.registerSpriteSet(ModParticles.IMPACT_DUST.get(), GunParticle::dust);
        event.registerSpriteSet(ModParticles.IMPACT_SPARK.get(), GunParticle::spark);
    }

    /** 3. şahısta silah tutan oyunculara çift elli nişan (BOW_AND_ARROW / CROSSBOW_HOLD) duruşu verir. */
    private static void registerItemExtensions(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) {
        net.neoforged.neoforge.client.extensions.common.IClientItemExtensions gunPose = new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
            @Override
            public net.minecraft.client.model.HumanoidModel.ArmPose getArmPose(net.minecraft.world.entity.LivingEntity entity,
                                                                              net.minecraft.world.InteractionHand hand,
                                                                              ItemStack stack) {
                if (hand != net.minecraft.world.InteractionHand.MAIN_HAND) {
                    return null;
                }
                boolean aiming = entity == Minecraft.getInstance().player ? GunAnimator.isAiming() : entity.isCrouching();
                return aiming ? net.minecraft.client.model.HumanoidModel.ArmPose.BOW_AND_ARROW
                        : net.minecraft.client.model.HumanoidModel.ArmPose.CROSSBOW_HOLD;
            }
        };
        for (Gun g : Gun.values()) {
            event.registerItem(gunPose, ModItems.gun(g));
        }
    }

    private static void registerRenderers(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(com.cayadev.kulesavasi.clone.ModEntities.CLONE.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(com.cayadev.kulesavasi.clone.ModEntities.THROWN_GRENADE.get(), net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
        event.registerEntityRenderer(com.cayadev.kulesavasi.clone.ModEntities.RPG_ROCKET.get(), net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
        event.registerEntityRenderer(com.cayadev.kulesavasi.clone.ModEntities.TARGET_DUMMY.get(), TargetDummyRenderer::new);
        event.registerBlockEntityRenderer(ModBlocks.IMAGE_FRAME_ENTITY.get(), ImageFrameRenderer::new);
    }

    private static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(KuleSavasi.id("screen"), ScreenEffects::render);
        event.registerAboveAll(KuleSavasi.id("match"), HudLayer::render);
        event.registerAboveAll(KuleSavasi.id("gun"), GunHud::render);
        event.registerAboveAll(KuleSavasi.id("repair"), RepairHud::render);
        event.registerAboveAll(KuleSavasi.id("clone_hud"), CloneControl::render);
        event.registerAboveAll(KuleSavasi.id("trap_status"), TrapStatusHud::render);
        event.registerAboveAll(KuleSavasi.id("capture_bar"), CaptureHud::render);
    }

    private static void registerPayloads(RegisterClientPayloadHandlersEvent event) {
        event.register(HudPayload.TYPE, (payload, context) -> {
            if (hud.phase() == com.cayadev.kulesavasi.core.Phase.BATTLE && payload.phase() != com.cayadev.kulesavasi.core.Phase.BATTLE) {
                GunHud.clearBattleOverlays();
            }
            hud = payload;
        });
        event.register(BoundsPayload.TYPE, (payload, context) -> {
            bounds = payload;
            clientLayout = payload.active() ? payload.layout() : null;
        });
        event.register(SmokePayload.TYPE, (payload, context) -> SmokeClouds.update(payload));
        event.register(RepairPayload.TYPE, (payload, context) -> RepairHud.update(payload));
        event.register(com.cayadev.kulesavasi.net.TrapStatusPayload.TYPE, (payload, context) -> TrapStatusHud.update(payload));
        event.register(com.cayadev.kulesavasi.net.TrapRenamePayload.TYPE, (payload, context) -> Minecraft.getInstance().gui.setScreen(new TrapRenameScreen(payload.current())));
        event.register(com.cayadev.kulesavasi.net.CapturePayload.TYPE, (payload, context) -> CaptureHud.update(payload));
        event.register(com.cayadev.kulesavasi.net.SabotagePayload.Open.TYPE, (payload, context) -> Minecraft.getInstance().gui.setScreen(new GeneratorSabotageScreen(payload)));
        event.register(ImagePayloads.Open.TYPE, (payload, context) -> Minecraft.getInstance().gui.setScreen(new ImageFrameScreen(payload)));
        event.register(ImagePayloads.Data.TYPE, (payload, context) -> ClientImageCache.receiveChunk(payload));
        event.register(OpenMenuPayload.TYPE, (payload, context) -> Minecraft.getInstance().gui.setScreen(new KuleScreen()));
        event.register(ScreenPayload.TYPE, (payload, context) -> ScreenEffects.start(payload));
        event.register(GunPayload.TYPE, (payload, context) -> GunHud.update(payload));
        event.register(CombatEventPayload.TYPE, (payload, context) -> GunHud.handleCombatEvent(payload));
        event.register(GlowPayload.TYPE, (payload, context) -> GunHud.glow(payload));
        event.register(ControlPayload.TYPE, (payload, context) -> CloneControl.update(payload));
        event.register(MapPayload.TYPE, (payload, context) -> {
            if (Minecraft.getInstance().gui.screen() instanceof MapScreen open) {
                open.update(payload);
            } else {
                Minecraft.getInstance().gui.setScreen(new MapScreen(payload));
            }
        });
        event.register(PagePayload.TYPE, (payload, context) -> show(payload));
        event.register(LinesPayload.TYPE, (payload, context) -> {
            lines = payload.lines();
            if (Minecraft.getInstance().player != null) {
                Minecraft.getInstance().player.setForcedPose(payload.down() ? Pose.SWIMMING : null);
            }
        });
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        while (MENU.consumeClick()) {
            Minecraft.getInstance().gui.setScreen(new KuleScreen());
        }
        while (TOGGLE_HUD.consumeClick()) {
            toggleWarHud();
        }
        act(RELOAD, ActionPayload.RELOAD);
        act(SPECIAL, ActionPayload.SPECIAL);
        act(FIRE_MODE, ActionPayload.FIRE_MODE);
        while (REFIT.consumeClick()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && GunItem.of(mc.player.getMainHandItem()) != null && mc.gui.screen() == null) {
                mc.gui.setScreen(new GunRefitScreen());
            }
        }
        while (INSPECT.consumeClick()) {
            GunAnimator.startInspect();
        }
    }

    private static void act(KeyMapping key, int action) {
        while (key.consumeClick()) {
            if (Minecraft.getInstance().player != null && Minecraft.getInstance().player.connection.hasChannel(ActionPayload.TYPE)) {
                ClientPacketDistributor.sendToServer(new ActionPayload(action));
            }
        }
    }

    @SubscribeEvent
    public static void onDisconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        hud = HudPayload.EMPTY;
        bounds = BoundsPayload.OFF;
        clientLayout = null;
        lines = List.of();
        ScreenEffects.clear();
        GunHud.clear();
        SmokeClouds.clear();
        RepairHud.clear();
        ClientImageCache.clear();
        CloneControl.clear();
        BulletHoleDecals.clear();
        TrapStatusHud.clear();
        CaptureHud.clear();
    }

    /** Yeniden doğma ve dünya değişimi: sunucu silahın yarım kalan işlerini siler, istemci de baştan başlar. */
    @SubscribeEvent
    public static void onClone(ClientPlayerNetworkEvent.Clone event) {
        GunAnimator.clear();
        GunFx.clear();
    }

    /** #17: İstemci tarafı ön blok koyma denetimi — yasak bölgede hayalet blok (ghost block) oluşmadan iptal edilir! */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onClientRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!event.getLevel().isClientSide() || !bounds.active() || clientLayout == null) {
            return;
        }
        ItemStack held = event.getItemStack();
        boolean placing = held.getItem() instanceof BlockItem || held.getItem() instanceof BucketItem || held.is(net.minecraft.world.item.Items.FLINT_AND_STEEL) || held.is(net.minecraft.world.item.Items.FIRE_CHARGE);
        if (!placing) {
            return;
        }
        BlockPos clicked = event.getPos();
        BlockPos target = event.getLevel().getBlockState(clicked).canBeReplaced()
                ? clicked
                : clicked.relative(event.getFace() == null ? net.minecraft.core.Direction.UP : event.getFace());
        Actor actor = new Actor(Actor.Kind.PLAYER, bounds.team(), bounds.alive(), bounds.editor());
        Reason reason = RuleEngine.checkArena(bounds.phase(), bounds.round(), actor, ActionType.PLACE,
                clientLayout.zoneAt(target.getX(), target.getY(), target.getZ(), bounds.wallStanding()));
        if (!reason.allowed()) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    /** #22: Aktif maç sırasında F3+F4 oyun modu değiştirme ekranını istemcide kapatır. */
    @SubscribeEvent
    public static void onScreenOpen(ScreenEvent.Opening event) {
        if (event.getNewScreen() instanceof GameModeSwitcherScreen && RuleEngine.isGameModeLocked(hud.phase(), hud.inMatch())) {
            event.setCanceled(true);
            if (Minecraft.getInstance().player != null) {
                Minecraft.getInstance().player.sendOverlayMessage(Component.translatable("kulesavasi.rule.gamemode_locked").withStyle(ChatFormatting.RED));
            }
        }
    }

    /** #5: Tüm Kule Savaşı eşyalarına açıklayıcı kullanım bilgisi (tooltip) ekler. */
    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        Identifier id = BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem());
        if (id == null || !KuleSavasi.ID.equals(id.getNamespace())) {
            return;
        }
        String key = "tooltip.kulesavasi." + id.getPath();
        if (Language.getInstance().has(key)) {
            event.getToolTip().add(Component.translatable(key).withStyle(ChatFormatting.GRAY));
        }
        String key2 = key + ".2";
        if (Language.getInstance().has(key2)) {
            event.getToolTip().add(Component.translatable(key2).withStyle(ChatFormatting.DARK_AQUA));
        }
    }

    /** Maç sürerken arkadaşın ismi her yerden görünür, rakibinki hiç görünmez. */
    @SubscribeEvent
    public static void onNameTag(RenderNameTagEvent.CanRender event) {
        if (!(event.getEntity() instanceof Player player) || player == Minecraft.getInstance().player || !hud.phase().running() || !hud.inMatch()) {
            return;
        }
        event.setCanRender(hud.mates().contains(player.getUUID()) ? TriState.TRUE : TriState.FALSE);
    }
}
