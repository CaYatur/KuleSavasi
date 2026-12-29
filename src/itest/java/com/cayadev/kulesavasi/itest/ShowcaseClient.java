package com.cayadev.kulesavasi.itest;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.client.GunRefitScreen;
import com.cayadev.kulesavasi.client.show.ShowClient;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;

/** README resimlerini gerçek istemciden, oyunun kendi ekran görüntüsü işleviyle alır. Resimlere sonradan dokunulmaz. */
@Mod(value = "kulesavasi_itest", dist = Dist.CLIENT)
public final class ShowcaseClient {
    private final Path room = Path.of("../vitrin");
    private int asked;

    public ShowcaseClient() {
        if (!"vitrin-istemci".equals(System.getProperty("kulesavasi.itest"))) {
            return;
        }
        Thread thread = new Thread(() -> {
            try {
                play();
                KuleSavasi.LOGGER.info("DENEME vitrin bitti");
            } catch (Throwable t) {
                KuleSavasi.LOGGER.error("DENEME vitrin yarım kaldı", t);
                try {
                    shoot("sorun");
                } catch (Exception e) {
                    KuleSavasi.LOGGER.error("DENEME resmi alınamadı", e);
                }
            }
            Runtime.getRuntime().halt(0);
        }, "vitrin");
        thread.setDaemon(true);
        thread.start();
    }

    private void play() throws Exception {
        waitFile("basla", 600);
        waitFor("giriş", 120, () -> mc().player != null && mc().level != null);
        Thread.sleep(8000);
        ask("yarim", 6000);
        shoot("yapim-1");
        bare("yapim-2");
        ask("tam", 6000);
        shoot("kule-1");
        bare("kule-2");
        ask("tuzakmenu", 3000);
        shoot("menu-tuzak");
        for (int i = 1; i < 6; i++) {
            Thread.sleep(700);
            shoot("menu-tuzak-" + i);
        }
        close();
        Thread.sleep(500);
        shoot("tuzak-cekirdegi");
        page("silahlar", "menu-silah-sec");
        ask("duvar", 4000);
        shoot("orta-duvar");
        bare("orta-duvar-2");
        slot(8);
        ask("acilis", 0);
        for (int i = 0; i < 14; i++) {
            shoot("acilis-" + i);
            Thread.sleep(150);
        }
        wall("açılış");
        Thread.sleep(3000);
        bare("acilis-son");
        wall("son");
        ask("savas", 0);
        slot(0);
        // Yeni tarif bildirimleri geçsin.
        Thread.sleep(16000);
        shoot("silah-1");
        wall("savaş");
        aim(true);
        Thread.sleep(1500);
        shoot("nisan-1");
        fire(true);
        Thread.sleep(500);
        shoot("nisan-ates");
        fire(false);
        aim(false);
        Thread.sleep(1200);
        fire(true);
        Thread.sleep(400);
        shoot("ates-1");
        Thread.sleep(250);
        shoot("ates-2");
        fire(false);
        Thread.sleep(400);
        shoot("ates-son");
        key("key.kulesavasi.reload");
        for (int i = 0; i < 6; i++) {
            shoot("doldur-" + i);
        }
        Thread.sleep(2500);
        shoot("dolu");
        // Menüler
        page("", "menu-k");
        ask("atolye", 1500);
        page("atolye", "menu-atolye");
        page("savas", "menu-savas");
        get(() -> {
            mc().gui.setScreen(new GunRefitScreen());
            return null;
        });
        Thread.sleep(1200);
        shoot("menu-eklenti");
        close();
        ask("nisanci", 3500);
        shoot("nisanci-1");
        aim(true);
        Thread.sleep(1500);
        shoot("nisanci-durbun");
        aim(false);
        ask("ustten", 3500);
        bare("ustten");
        ask("sis", 500);
        shoot("sis-1");
        bare("sis-2");
        ask("sis2", 3000);
        shoot("sis-3");
        bare("sis-4");
        for (String trap : new String[] {"diken", "ates", "kafes"}) {
            ask(trap, 0);
            for (int i = 0; i < 5; i++) {
                shoot("tuzak-" + trap + "-" + i);
            }
            bare("tuzak-" + trap + "-son");
            Thread.sleep(6500);
        }
        ask("zindan", 2500);
        shoot("zindan-1");
        bare("zindan-2");
        ask("gosteri", 0);
        waitFor("gösteri", 60, ShowClient::running);
        for (int i = 0; i < 110 && get(ShowClient::running); i++) {
            KuleSavasi.LOGGER.info("DENEME gosteri {} {} {} kare/sn", i, get(ShowClient::metrics), mc().getFps());
            shoot("gosteri-" + (i < 10 ? "00" : i < 100 ? "0" : "") + i);
        }
        ask("arsiv", 9000);
        waitFor("arşiv dünyası", 60, () -> mc().level != null && mc().level.dimension() == KuleSavasi.MUSEUM);
        ask("arsivgoz", 25000);
        shoot("arsiv-1");
        bare("arsiv-2");
        ask("arsivgoz2", 12000);
        bare("arsiv-3");
        ask("arsivgoz3", 9000);
        bare("arsiv-4");
        ask("arsivgoz4", 6000);
        bare("arsiv-5");
        ask("son", 0);
    }

    /** Orta duvarın yerinde istemcinin dünyasında kalan bloklar. */
    private void wall(String when) throws Exception {
        KuleSavasi.LOGGER.info("DENEME duvar {}: {}", when, get(() -> {
            java.util.TreeMap<String, Integer> found = new java.util.TreeMap<>();
            for (int x = -1; x <= 0; x++) {
                for (int y = 41; y <= 104; y++) {
                    for (int z = 0; z <= 82; z++) {
                        if (!mc().level.getBlockState(new net.minecraft.core.BlockPos(x, y, z)).isAir()) {
                            found.merge("x" + x + " y" + y + " z" + (z >> 4) * 16, 1, Integer::sum);
                        }
                    }
                }
            }
            return found.toString();
        }));
    }

    private void page(String name, String picture) throws Exception {
        get(() -> {
            mc().player.connection.sendCommand(name.isEmpty() ? "kule" : "kule sayfa " + name);
            return null;
        });
        waitFor("sayfa " + name, 20, () -> mc().gui.screen() != null);
        Thread.sleep(1200);
        shoot(picture);
        // Düğmeye sığmayan yazı kayar; tamamının göründüğü an seçilebilsin.
        for (int i = 1; i < 8 && (name.equals("atolye")); i++) {
            Thread.sleep(700);
            shoot(picture + "-" + i);
        }
        close();
        Thread.sleep(300);
    }

    private void close() throws Exception {
        get(() -> {
            mc().gui.setScreen(null);
            return null;
        });
    }

    private void slot(int slot) throws Exception {
        get(() -> {
            mc().player.getInventory().setSelectedSlot(slot);
            return null;
        });
    }

    private void aim(boolean down) throws Exception {
        get(() -> {
            mc().options.keyUse.setDown(down);
            return null;
        });
    }

    private void fire(boolean down) throws Exception {
        get(() -> {
            mc().options.keyAttack.setDown(down);
            return null;
        });
    }

    private void key(String name) throws Exception {
        get(() -> {
            for (KeyMapping mapping : mc().options.keyMappings) {
                if (mapping.getName().equals(name)) {
                    KeyMapping.click(mapping.getKey());
                }
            }
            return null;
        });
    }

    private void ask(String step, int rest) throws Exception {
        int number = asked++;
        Path half = room.resolve("yazilan");
        Files.writeString(half, step);
        Files.move(half, room.resolve("istek-" + number));
        waitFile("cevap-" + number, 300);
        Thread.sleep(rest);
    }

    private void waitFile(String name, int seconds) throws Exception {
        for (int i = 0; i < seconds * 20; i++) {
            if (Files.exists(room.resolve(name))) {
                return;
            }
            Thread.sleep(50);
        }
        throw new IllegalStateException("cevap gelmedi: " + name);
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

    /** F1'e basılmış gibi: el ve göstergeler gizli. */
    private void bare(String name) throws Exception {
        hide(true);
        Thread.sleep(400);
        shoot(name);
        hide(false);
        Thread.sleep(200);
    }

    private static boolean told;

    /** Göstergeyi gizleyen alan oyunun kendisinde aranır; bulunan alanlar bir kez yazılır. */
    private void hide(boolean on) throws Exception {
        get(() -> {
            java.util.List<Object> owners = new java.util.ArrayList<>(java.util.List.of(mc().options, mc().gui));
            for (int i = 0; i < owners.size() && i < 40; i++) {
                Object owner = owners.get(i);
                for (Class<?> type = owner.getClass(); type != null && type != Object.class; type = type.getSuperclass()) {
                    for (var field : type.getDeclaredFields()) {
                        try {
                            String name = field.getName().toLowerCase(java.util.Locale.ROOT);
                            field.setAccessible(true);
                            if (field.getType() == boolean.class && (name.equals("hidegui") || name.equals("hidden") || name.equals("ishidden") || name.equals("hudhidden"))) {
                                field.setBoolean(owner, on);
                                if (!told) {
                                    KuleSavasi.LOGGER.info("DENEME gizleyen alan {} {}", type.getName(), field.getName());
                                }
                            } else if (i == 1 && field.getType().getName().startsWith("net.minecraft.client.gui.") && field.get(owner) != null) {
                                owners.add(field.get(owner));
                            }
                        } catch (ReflectiveOperationException | RuntimeException e) {
                            KuleSavasi.LOGGER.info("DENEME alan okunamadı {}", field.getName());
                        }
                    }
                }
            }
            told = true;
            return null;
        });
    }

    private void shoot(String name) throws Exception {
        CompletableFuture<Boolean> done = new CompletableFuture<>();
        File folder = new File("resimler");
        get(() -> {
            Screenshot.grab(folder, name + ".png", mc().gameRenderer.mainRenderTarget(), 1, message -> done.complete(true));
            return null;
        });
        done.get(60, TimeUnit.SECONDS);
        KuleSavasi.LOGGER.info("DENEME resim {} {} kare/sn", name, mc().getFps());
    }
}
