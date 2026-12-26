package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.net.ActionPayload;
import com.cayadev.kulesavasi.net.ControlPayload;
import com.cayadev.kulesavasi.net.GlowPayload;
import com.cayadev.kulesavasi.net.GunPayload;
import com.cayadev.kulesavasi.net.HudPayload;
import com.cayadev.kulesavasi.net.LinesPayload;
import com.cayadev.kulesavasi.net.MapPayload;
import com.cayadev.kulesavasi.net.OpenMenuPayload;
import com.cayadev.kulesavasi.net.PagePayload;
import com.cayadev.kulesavasi.net.ScreenPayload;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.minecraft.util.TriState;

/** İstemci tarafı: ekran bilgisi, menü, isimlikler. Karar vermez, sunucunun gönderdiğini gösterir. */
@Mod(value = KuleSavasi.ID, dist = Dist.CLIENT)
public final class KuleClient {
    private static final KeyMapping.Category CATEGORY = new KeyMapping.Category(KuleSavasi.id("main"));
    private static final KeyMapping MENU = new KeyMapping("key.kulesavasi.menu", InputConstants.KEY_K, CATEGORY);
    private static final KeyMapping RELOAD = new KeyMapping("key.kulesavasi.reload", InputConstants.KEY_R, CATEGORY);
    static final KeyMapping SPECIAL = new KeyMapping("key.kulesavasi.special", InputConstants.KEY_V, CATEGORY);
    private static HudPayload hud = HudPayload.EMPTY;
    private static List<Component> lines = List.of();

    public KuleClient(IEventBus modBus) {
        modBus.addListener(KuleClient::registerKeys);
        modBus.addListener(KuleClient::registerLayers);
        modBus.addListener(KuleClient::registerPayloads);
        modBus.addListener(KuleClient::registerRenderers);
        NeoForge.EVENT_BUS.register(KuleClient.class);
        NeoForge.EVENT_BUS.register(ScreenEffects.class);
        NeoForge.EVENT_BUS.register(GunHud.class);
        NeoForge.EVENT_BUS.register(CloneControl.class);
    }

    public static HudPayload hud() {
        return hud;
    }

    static List<Component> lines() {
        return lines;
    }

    private static void show(PagePayload page) {
        Minecraft game = Minecraft.getInstance();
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
    }

    /** Klon hep oyuncu türüyle gönderilir; bu yalnız türün çizicisi eksik kalmasın diye vardır. */
    private static void registerRenderers(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(com.cayadev.kulesavasi.clone.ModEntities.CLONE.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
    }

    private static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(KuleSavasi.id("screen"), ScreenEffects::render);
        event.registerAboveAll(KuleSavasi.id("match"), HudLayer::render);
        event.registerAboveAll(KuleSavasi.id("gun"), GunHud::render);
    }

    private static void registerPayloads(RegisterClientPayloadHandlersEvent event) {
        event.register(HudPayload.TYPE, (payload, context) -> hud = payload);
        event.register(OpenMenuPayload.TYPE, (payload, context) -> Minecraft.getInstance().gui.setScreen(new KuleScreen()));
        event.register(ScreenPayload.TYPE, (payload, context) -> ScreenEffects.start(payload));
        event.register(GunPayload.TYPE, (payload, context) -> GunHud.update(payload));
        event.register(GlowPayload.TYPE, (payload, context) -> GunHud.glow(payload.ids()));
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
                // Yerdeki oyuncunun kendi ekranı da yatar.
                Minecraft.getInstance().player.setForcedPose(payload.down() ? Pose.SWIMMING : null);
            }
        });
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        while (MENU.consumeClick()) {
            Minecraft.getInstance().gui.setScreen(new KuleScreen());
        }
        act(RELOAD, ActionPayload.RELOAD);
        act(SPECIAL, ActionPayload.SPECIAL);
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
        lines = List.of();
        ScreenEffects.clear();
        GunHud.clear();
        CloneControl.clear();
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
