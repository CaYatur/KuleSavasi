package com.cayadev.kulesavasi.itest;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.client.KuleClient;
import com.cayadev.kulesavasi.core.Phase;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.File;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.ScreenshotEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Gerçek istemci: menüdeki düğmelere basarak maç kurar, çizileni ve gizleneni denetler. */
@Mod(value = "kulesavasi_itest", dist = Dist.CLIENT)
public final class ClientItest {
    private final Report report = new Report();
    private final Set<String> names = ConcurrentHashMap.newKeySet();
    private final Set<String> signals = ConcurrentHashMap.newKeySet();
    private volatile List<? extends GuiEventListener> widgets = List.of();
    private volatile CompletableFuture<int[]> picture = new CompletableFuture<>();

    public ClientItest() {
        if (!"client".equals(System.getProperty("kulesavasi.itest"))) {
            return;
        }
        NeoForge.EVENT_BUS.register(this);
        Thread thread = new Thread(() -> {
            try {
                play();
            } catch (Throwable t) {
                report.broken(t);
                try {
                    shoot("sorun");
                } catch (Exception e) {
                    KuleSavasi.LOGGER.error("DENEME resmi alınamadı", e);
                }
            }
            report.write();
            Runtime.getRuntime().halt(0);
        }, "istemci-deneme");
        thread.setDaemon(true);
        thread.start();
    }

    private void play() throws Exception {
        waitFor("sunucuya giriş", 60, () -> mc().player != null && mc().level != null && signals.contains("basla"));
        menu();
        shoot("menu-lobi");
        press("kulesavasi.menu.join", 0);
        waitFor("takıma katılma", 10, () -> KuleClient.hud().own() != null);
        press("kulesavasi.menu.arena", 0);
        waitFor("arena", 60, () -> KuleClient.hud().arenaReady());
        menu();
        press("kulesavasi.menu.start", 0);
        waitFor("yapım", 20, () -> KuleClient.hud().phase() == Phase.BUILD);
        Thread.sleep(4000);
        int[] build = shoot("yapim");
        report.check("panonun yazısı ve arkası çizilir", build[0] > 0);
        menu();
        shoot("menu-yapim");
        press("kulesavasi.menu.show_borders", 0);
        Thread.sleep(2000);
        shoot("sinirlar");
        menu();
        press("kulesavasi.menu.ready", 0);
        waitFor("savaş", 60, () -> KuleClient.hud().phase() == Phase.BATTLE);
        waitFor("yan yana dizilme", 20, () -> signals.contains("dizildi"));
        Thread.sleep(2000);
        int[] plain = shoot("zirhsiz");
        report.check("arkadaşın ismi çizilir, rakibinki çizilmez", names.contains("kirmizi2") && !names.contains("mavi1"));
        waitFor("zırh", 20, () -> signals.contains("giyindi"));
        Thread.sleep(2000);
        int[] dressed = shoot("zirhli");
        report.note("kırmızı nokta " + plain[1] + " -> " + dressed[1] + ", mavi nokta " + plain[2] + " -> " + dressed[2] + ", eksik doku noktası " + dressed[3]);
        report.check("set kırmızı ve mavi çizilir", dressed[1] > plain[1] + 300 && dressed[2] > plain[2] + 300);
        report.check("eksik doku yok", dressed[3] == 0);
        waitFor("yere düşme", 20, () -> signals.contains("yerde"));
        Thread.sleep(1500);
        shoot("yerde");
        report.check("yere düşen kendi ekranında da yatar", get(() -> mc().player.getPose() == net.minecraft.world.entity.Pose.SWIMMING && !mc().player.isSpectator()));
        waitFor("ölüm", 20, () -> KuleClient.hud().canRespawn());
        Thread.sleep(1500);
        shoot("izleme");
        report.check("ölünce arkadaşının gözünden bakar", get(() -> mc().getCameraEntity() != null && mc().getCameraEntity().getName().getString().equals("kirmizi2")));
        menu();
        shoot("menu-olu");
        press("kulesavasi.menu.respawn", 0);
        waitFor("canlanma", 10, () -> !KuleClient.hud().canRespawn() && mc().getCameraEntity() == mc().player && !mc().player.isSpectator());
        report.check("menüden canlanır", true);
        Thread.sleep(1000);
        shoot("canlandi");
    }

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    private static <T> T get(Supplier<T> work) throws Exception {
        return CompletableFuture.supplyAsync(work, mc()).get(60, TimeUnit.SECONDS);
    }

    private static void waitFor(String what, int seconds, BooleanSupplier condition) throws Exception {
        for (int i = 0; i < seconds * 5; i++) {
            if (mc() != null && get(condition::getAsBoolean)) {
                return;
            }
            Thread.sleep(200);
        }
        throw new IllegalStateException("beklenen olmadı: " + what);
    }

    private void menu() throws Exception {
        widgets = List.of();
        get(() -> {
            mc().player.connection.sendCommand("kule");
            return null;
        });
        waitFor("menü", 10, () -> !widgets.isEmpty());
        Thread.sleep(500);
    }

    private void press(String key, int skip) throws Exception {
        waitFor("düğme " + key, 10, () -> button(key, skip) != null);
        get(() -> {
            Button button = button(key, skip);
            button.onPress(new MouseButtonEvent(button.getX() + 2, button.getY() + 2, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)));
            return null;
        });
        report.check("düğme çalışır: " + key, true);
    }

    private Button button(String key, int skip) {
        for (GuiEventListener widget : widgets) {
            if (widget instanceof Button button && button.active && button.getMessage().getContents() instanceof TranslatableContents text
                    && text.getKey().equals(key) && skip-- == 0) {
                return button;
            }
        }
        return null;
    }

    /** @return pano arkası, kırmızı, mavi ve eksik doku noktalarının sayısı */
    private int[] shoot(String name) throws Exception {
        picture = new CompletableFuture<>();
        File folder = new File("resimler");
        get(() -> {
            Screenshot.grab(folder, name + ".png", mc().gameRenderer.mainRenderTarget(), 1, message -> { });
            return null;
        });
        int[] counts = picture.get(30, TimeUnit.SECONDS);
        Thread.sleep(300);
        return counts;
    }

    @SubscribeEvent
    public void onPicture(ScreenshotEvent event) {
        NativeImage image = event.getImage();
        int[] counts = new int[4];
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int argb = image.getPixel(x, y);
                int r = argb >> 16 & 255;
                int g = argb >> 8 & 255;
                int b = argb & 255;
                if (x < 300 && y < 150 && r > 240 && g > 240 && b > 240) {
                    counts[0]++;
                }
                if (r > 60 && r > 2 * g && r > 2 * b) {
                    counts[1]++;
                }
                if (b > 60 && b > 2 * r && b > 1.3 * g) {
                    counts[2]++;
                }
                if (r > 240 && g < 10 && b > 240) {
                    counts[3]++;
                }
            }
        }
        picture.complete(counts);
    }

    @SubscribeEvent
    public void onScreen(ScreenEvent.Init.Post event) {
        StringBuilder texts = new StringBuilder();
        for (GuiEventListener widget : event.getListenersList()) {
            if (widget instanceof net.minecraft.client.gui.components.AbstractWidget text) {
                texts.append(" | ").append(text.getMessage().getString());
            }
        }
        report.note("ekran " + event.getScreen().getClass().getSimpleName() + ": " + event.getScreen().getTitle().getString() + texts);
        widgets = event.getScreen().getClass().getSimpleName().equals("KuleScreen") ? List.copyOf(event.getListenersList()) : List.of();
    }

    @SubscribeEvent
    public void onName(RenderNameTagEvent.DoRender event) {
        names.add(event.getContent().getString());
    }

    @SubscribeEvent
    public void onChat(ClientChatReceivedEvent event) {
        String text = event.getMessage().getString();
        if (text.startsWith("DENEME:")) {
            signals.add(text.substring(7));
        }
    }
}
