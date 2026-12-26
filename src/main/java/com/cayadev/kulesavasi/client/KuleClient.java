package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.net.HudPayload;
import com.cayadev.kulesavasi.net.OpenMenuPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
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
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import org.lwjgl.glfw.GLFW;

/** İstemci tarafı: ekran bilgisi, menü, isimlikler. Karar vermez, sunucunun gönderdiğini gösterir. */
@Mod(value = KuleSavasi.ID, dist = Dist.CLIENT)
public final class KuleClient {
    private static final KeyMapping.Category CATEGORY = new KeyMapping.Category(KuleSavasi.id("main"));
    private static final KeyMapping MENU = new KeyMapping("key.kulesavasi.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, CATEGORY);
    private static HudPayload hud = HudPayload.EMPTY;

    public KuleClient(IEventBus modBus) {
        modBus.addListener(KuleClient::registerKeys);
        modBus.addListener(KuleClient::registerLayers);
        modBus.addListener(KuleClient::registerPayloads);
        NeoForge.EVENT_BUS.register(KuleClient.class);
    }

    public static HudPayload hud() {
        return hud;
    }

    private static void registerKeys(RegisterKeyMappingsEvent event) {
        event.registerCategory(CATEGORY);
        event.register(MENU);
    }

    private static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(KuleSavasi.id("match"), HudLayer::render);
    }

    private static void registerPayloads(RegisterClientPayloadHandlersEvent event) {
        event.register(HudPayload.TYPE, (payload, context) -> hud = payload);
        event.register(OpenMenuPayload.TYPE, (payload, context) -> Minecraft.getInstance().gui.setScreen(new KuleScreen()));
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        while (MENU.consumeClick()) {
            Minecraft.getInstance().gui.setScreen(new KuleScreen());
        }
    }

    @SubscribeEvent
    public static void onDisconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        hud = HudPayload.EMPTY;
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
