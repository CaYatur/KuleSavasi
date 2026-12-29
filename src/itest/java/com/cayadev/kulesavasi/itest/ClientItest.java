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

    private volatile String screen = "";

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
        freeFire();
        menu();
        shoot("menu-lobi");
        press("kulesavasi.menu.join", 0);
        waitFor("takıma katılma", 10, () -> KuleClient.hud().own() != null);
        press("kulesavasi.menu.arena", 0);
        waitFor("arena", 60, () -> KuleClient.hud().arenaReady());
        menu();
        press("kulesavasi.menu.start", 0);
        waitFor("yapım", 30, () -> KuleClient.hud().phase() == Phase.BUILD && mc().gui.screen() == null);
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
        // Lobide herkesin ismi görünür; yalnız savaştakiler sayılır.
        names.clear();
        Thread.sleep(2000);
        int[] plain = shoot("zirhsiz");
        report.note("çizilen isimler: " + names);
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
        pages();
        items();
        effects();
        klon();
        show();
        museum();
    }

    private void command(String command) throws Exception {
        get(() -> {
            mc().player.connection.sendCommand(command);
            return null;
        });
    }

    /** Savaşta eşya komutu yasak olduğu için eşyayı sunucudaki deneme verir. */
    private void put(int slot, String item) throws Exception {
        get(() -> {
            mc().player.connection.sendChat("DENEME-ESYA " + slot + " " + item);
            return null;
        });
        Thread.sleep(120);
    }

    private void close() throws Exception {
        get(() -> {
            mc().gui.setScreen(null);
            return null;
        });
    }

    /** Bütün menü sayfaları açılır ve çizilir. */
    private void pages() throws Exception {
        for (String page : List.of("savas", "atolye", "roller", "klon", "silahlar", "tuzaklar", "oylar", "kurallar", "ayarlar", "ozet", "kayit", "arsiv")) {
            screen = "";
            command("kule sayfa " + page);
            waitFor("sayfa " + page, 10, () -> screen.equals(page.equals("silahlar") ? "GunPickScreen" : "PageScreen"));
            Thread.sleep(400);
            int[] counts = shoot("sayfa-" + page);
            report.check("sayfa çizilir: " + page, counts[3] == 0 && get(() -> mc().gui.screen() != null));
        }
        close();
    }

    /** Modun her eşyası elde ve envanterde çizilir, eksik doku aranır. */
    private void items() throws Exception {
        List<String> ids = get(() -> net.minecraft.core.registries.BuiltInRegistries.ITEM.keySet().stream()
                .filter(id -> id.getNamespace().equals("kulesavasi")).map(Object::toString).sorted().toList());
        for (int from = 0; from < ids.size(); from += 27) {
            List<String> part = ids.subList(from, Math.min(ids.size(), from + 27));
            for (int i = 0; i < part.size(); i++) {
                put(9 + i, part.get(i));
            }
            Thread.sleep(1500);
            get(() -> {
                mc().gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc().player));
                return null;
            });
            Thread.sleep(1000);
            int[] counts = shoot("esyalar-" + from / 27);
            int shown = get(() -> (int) mc().player.getInventory().getNonEquipmentItems().stream().skip(9).filter(stack -> !stack.isEmpty()).count());
            report.check("eşyaların resmi tam: " + part.size() + " eşya, ekranda " + shown, counts[3] == 0 && shown > 0);
            close();
        }
        for (com.cayadev.kulesavasi.core.gun.Gun kind : com.cayadev.kulesavasi.core.gun.Gun.values()) {
            String gun = "gun_" + kind.key();
            put(0, "kulesavasi:" + gun);
            Thread.sleep(300);
            get(() -> {
                mc().player.getInventory().setSelectedSlot(0);
                return null;
            });
            Thread.sleep(900);
            int[] counts = shoot("elde-" + gun);
            report.check("elde çizilir: " + gun, counts[3] == 0 && get(() -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(mc().player.getMainHandItem().getItem()).getPath().equals(gun)));
            if (!kind.isLauncher()) {
                fire(kind);
            }
            if (kind == com.cayadev.kulesavasi.core.gun.Gun.RIFLE) {
                refit();
            }
        }
    }

    /** Maç yokken gerçek istemci: tetik basılı kalır, şarjör biter, Sınırsız Cephane ile dolar, atış sürer, izler çizilir. */
    private void freeFire() throws Exception {
        put(0, "kulesavasi:gun_rifle");
        put(2, "kulesavasi:infinite_ammo");
        Thread.sleep(500);
        get(() -> {
            mc().player.getInventory().setSelectedSlot(0);
            mc().player.setXRot(55);
            return null;
        });
        Thread.sleep(1200);
        int full = rounds();
        get(() -> {
            mc().options.keyAttack.setDown(true);
            return null;
        });
        int least = full;
        boolean again = false;
        for (int i = 0; i < 100; i++) {
            Thread.sleep(100);
            int now = rounds();
            again |= least == 0 && now > 0 && now < 30;
            least = Math.min(least, now);
        }
        get(() -> {
            mc().options.keyAttack.setDown(false);
            return null;
        });
        int marks = get(com.cayadev.kulesavasi.client.BulletHoleDecals::count);
        report.note("maç yokken: " + full + " mermi, en az " + least + ", iz " + marks);
        shoot("macsiz-izler");
        report.check("maç yokken şarjör biter, dolar ve silah yine atar", full >= 30 && least == 0 && again);
        report.check("maç yokken her atış iz bırakır", marks >= 30);
        put(0, "minecraft:air");
        put(2, "minecraft:air");
        Thread.sleep(300);
    }

    /** Eklenti ekranı açılır, bir düğmeye basılır, eklenti sunucuda takılır. */
    private void refit() throws Exception {
        get(() -> {
            mc().gui.setScreen(new com.cayadev.kulesavasi.client.GunRefitScreen());
            return null;
        });
        Thread.sleep(500);
        report.check("eklenti ekranı çizilir", shoot("menu-eklenti")[3] == 0);
        int muffled = com.cayadev.kulesavasi.core.gun.Attachment.Muzzle.SUPPRESSOR.ordinal();
        get(() -> {
            int[] at = ((com.cayadev.kulesavasi.client.GunRefitScreen) mc().gui.screen()).spot(1, muffled);
            return mc().gui.screen().mouseClicked(new MouseButtonEvent(at[0], at[1], new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
        });
        waitFor("eklentinin takılması", 5, () -> com.cayadev.kulesavasi.gun.GunItem.state(mc().player.getMainHandItem()).muzzle()
                == com.cayadev.kulesavasi.core.gun.Attachment.Muzzle.SUPPRESSOR);
        report.check("eklenti düğmeye basınca takılır", true);
        shoot("menu-eklenti-takili");
        close();
    }

    /** Sol tuşa basılı tutulur: silah kendi hızında atar, mermi sunucuda da eksilir, istemci çökmez. */
    private void fire(com.cayadev.kulesavasi.core.gun.Gun gun) throws Exception {
        int before = rounds();
        get(() -> {
            mc().options.keyAttack.setDown(true);
            return null;
        });
        Thread.sleep(350);
        int[] counts = shoot("ates-" + gun.key());
        Thread.sleep(650);
        get(() -> {
            mc().options.keyAttack.setDown(false);
            return null;
        });
        Thread.sleep(500);
        int spent = before - rounds();
        boolean auto = gun.defaultFireMode() == com.cayadev.kulesavasi.core.gun.FireMode.AUTO;
        report.note(gun.key() + " bir saniyede " + spent + " mermi attı");
        report.check("tetik çalışır: " + gun.key(), counts[3] == 0 && (auto ? spent >= 4 : spent == 1));
        get(() -> {
            mc().options.keyUse.setDown(true);
            return null;
        });
        Thread.sleep(900);
        shoot("nisan-" + gun.key());
        get(() -> {
            mc().options.keyUse.setDown(false);
            return null;
        });
        Thread.sleep(300);
    }

    private int rounds() throws Exception {
        return get(() -> com.cayadev.kulesavasi.gun.GunItem.loaded(mc().player.getMainHandItem()));
    }

    private void use() throws Exception {
        get(() -> mc().gameMode.useItem(mc().player, net.minecraft.world.InteractionHand.MAIN_HAND));
        Thread.sleep(400);
    }

    private void effects() throws Exception {
        for (com.cayadev.kulesavasi.net.ScreenPayload.Kind kind : com.cayadev.kulesavasi.net.ScreenPayload.Kind.values()) {
            signals.remove("etki-" + kind.key());
            get(() -> {
                mc().player.connection.sendChat("DENEME-ETKI " + kind.name());
                return null;
            });
            waitFor("etki " + kind, 10, () -> signals.contains("etki-" + kind.key()));
            Thread.sleep(300);
            shoot("etki-" + kind.key());
        }
        report.check("tuzak ekran etkileri çizilir", true);
        Thread.sleep(2500);
    }

    /** Klon çıkarılır, gözünden bakılarak yürütülür, harita açılır. */
    private void klon() throws Exception {
        put(1, "kulesavasi:clone_device");
        Thread.sleep(500);
        get(() -> {
            mc().player.getInventory().setSelectedSlot(1);
            return null;
        });
        Thread.sleep(300);
        use();
        Thread.sleep(1000);
        shoot("klon");
        command("kule klon 1 kontrol");
        waitFor("klonun gözü", 10, () -> mc().getCameraEntity() != null && mc().getCameraEntity() != mc().player);
        net.minecraft.world.phys.Vec3 from = get(() -> mc().getCameraEntity().position());
        net.minecraft.world.phys.Vec3 body = get(() -> mc().player.position());
        hold(true);
        Thread.sleep(2000);
        hold(false);
        shoot("klon-kontrol");
        double moved = get(() -> mc().getCameraEntity().position().distanceTo(from));
        double stayed = get(() -> mc().player.position().distanceTo(body));
        report.note("klon " + moved + " blok yürüdü, beden " + stayed + " blok oynadı");
        report.check("klon oyuncunun tuşuyla yürür, beden yerinde kalır", moved > 2 && stayed < 0.5);
        screen = "";
        command("kule klon 1 kaldir");
        waitFor("kendi gözüne dönüş", 10, () -> mc().getCameraEntity() == mc().player);
        command("kule harita");
        waitFor("harita", 10, () -> screen.equals("MapScreen"));
        Thread.sleep(500);
        report.check("keşif haritası açılır", shoot("harita")[3] == 0);
        close();
    }

    /** Müzik ekranı ve raunt sonu gösterisi: sahneler çizilir, bitince bu bilgisayardaki dünya da eskisi gibidir. */
    private void show() throws Exception {
        menu();
        screen = "";
        press("kulesavasi.menu.music", 0);
        waitFor("müzik ekranı", 10, () -> screen.equals("MusicScreen"));
        java.nio.file.Path song = java.nio.file.Files.createTempFile("deneme", ".wav");
        java.nio.file.Files.write(song, wave(8));
        get(() -> {
            mc().gui.screen().onFilesDrop(List.of(song));
            return null;
        });
        Thread.sleep(2500);
        report.check("müzik ekranı çizilir, dosya açılır", shoot("muzik")[3] == 0);
        push("kulesavasi.music.upload");
        waitFor("müziğin yüklenmesi", 30, () -> com.cayadev.kulesavasi.client.show.ShowClient.ownMusic().length() == 64);
        report.check("kendi müziği yüklenir ve seçilir", true);
        shoot("muzik-yuklendi");
        close();
        get(() -> {
            mc().player.connection.sendChat("DENEME-GOSTERI");
            return null;
        });
        waitFor("gösteri", 60, com.cayadev.kulesavasi.client.show.ShowClient::running);
        // Kamera ortaya geçince oranın parçaları gelsin; bomba 8 saniye sonra düşer.
        Thread.sleep(4000);
        java.util.Map<Long, long[]> world = get(this::world);
        java.util.Map<Long, long[]> staged = java.util.Map.of();
        report.note("gösteri başladı, " + world.size() + " parça");
        int most = 0;
        boolean song2 = false;
        boolean effects = false;
        boolean danced = false;
        int still = 0;
        for (int i = 0; i < 60 && get(com.cayadev.kulesavasi.client.show.ShowClient::running); i++) {
            most = Math.max(most, get(com.cayadev.kulesavasi.client.show.ShowClient::ruined));
            String line = get(com.cayadev.kulesavasi.client.show.ShowClient::metrics);
            tones = "";
            int[] counts = shoot("gosteri-" + (i < 10 ? "0" : "") + i);
            still += counts[3] > 200 ? 1 : 0;
            song2 |= line.endsWith("müzik true");
            effects |= line.startsWith("BOMB") && !line.contains(" ses 0 ");
            danced |= line.contains(" sahnede 2/2 ");
            report.note(line + " | " + mc().getFps() + " kare/sn | " + tones);
            if (line.startsWith("STAGE") && i % 3 == 0) {
                get(() -> {
                    net.minecraft.client.KeyMapping.click(mc().options.keyHotbarSlots[2].getKey());
                    return null;
                });
            }
            if (line.startsWith("STAGE") && staged.isEmpty()) {
                staged = get(this::world);
            }
            Thread.sleep(500);
        }
        waitFor("gösterinin bitmesi", 60, () -> !com.cayadev.kulesavasi.client.show.ShowClient.running());
        report.check("patlama ekrandaki haritayı yıkar: " + most + " hücre", most > 2000);
        report.check("sirenler ve patlama duyulur", effects);
        report.check("kazananlar sahnede çizilir", danced);
        report.check("sahnede müzik çalar", song2);
        report.check("gösteride eksik doku yok", still == 0);
        Thread.sleep(1000);
        java.util.Map<Long, long[]> later = get(this::world);
        report.check("sahne başlarken ekrandaki harita eskisine döner:" + differs(world, staged), differs(world, staged).startsWith(" 0 blok, 0 ışık"));
        report.check("gösteriden sonra ekrandaki harita aynı:" + differs(world, later), differs(world, later).startsWith(" 0 blok, 0 ışık"));
        report.check("gösteriden sonra oyuncu izleyici değil", !get(() -> mc().player.isSpectator()));
        shoot("gosteri-sonrasi");
    }

    /** Çevredeki her parçanın blokları ve gök ışığı: hücre başına blok numarası, üstünde ışık. */
    private java.util.Map<Long, long[]> world() {
        java.util.Map<Long, long[]> world = new java.util.HashMap<>();
        for (int cx = -9; cx <= 9; cx++) {
            for (int cz = -9; cz <= 9; cz++) {
                if (!(mc().level.getChunkSource().getChunkNow(cx, cz) instanceof net.minecraft.world.level.chunk.LevelChunk chunk)) {
                    continue;
                }
                long[] cells = new long[chunk.getSections().length * 4096];
                for (int i = 0; i < chunk.getSections().length; i++) {
                    var section = chunk.getSections()[i];
                    var sky = mc().level.getLightEngine().getLayerListener(net.minecraft.world.level.LightLayer.SKY)
                            .getDataLayerData(net.minecraft.core.SectionPos.of(cx, chunk.getMinSectionY() + i, cz));
                    for (int cell = 0; cell < 4096; cell++) {
                        cells[i * 4096 + cell] = net.minecraft.world.level.block.Block.getId(section.getBlockState(cell & 15, cell >> 8, cell >> 4 & 15))
                                | (long) (sky == null ? 0 : sky.get(cell & 15, cell >> 8, cell >> 4 & 15)) << 32;
                    }
                }
                world.put(net.minecraft.world.level.ChunkPos.pack(cx, cz), cells);
            }
        }
        return world;
    }

    /** İki anda da yüklü olan parçaların farkı. */
    private static String differs(java.util.Map<Long, long[]> before, java.util.Map<Long, long[]> after) {
        int blocks = 0;
        int light = 0;
        int shared = 0;
        StringBuilder some = new StringBuilder();
        for (var entry : before.entrySet()) {
            long[] now = after.get(entry.getKey());
            if (now == null) {
                continue;
            }
            shared++;
            long[] then = entry.getValue();
            for (int i = 0; i < then.length; i++) {
                if (then[i] != now[i]) {
                    boolean block = (int) then[i] != (int) now[i];
                    blocks += block ? 1 : 0;
                    light += then[i] >> 32 != now[i] >> 32 ? 1 : 0;
                    if (blocks + light < 6) {
                        some.append(" [").append(net.minecraft.world.level.ChunkPos.getX(entry.getKey())).append(' ').append(net.minecraft.world.level.ChunkPos.getZ(entry.getKey()))
                                .append(" #").append(i).append(": ").append(net.minecraft.world.level.block.Block.stateById((int) then[i])).append(" ışık ").append(then[i] >> 32)
                                .append(" -> ").append(net.minecraft.world.level.block.Block.stateById((int) now[i])).append(" ışık ").append(now[i] >> 32).append(']');
                    }
                }
            }
        }
        return " " + blocks + " blok, " + light + " ışık farkı, ortak " + shared + " parça" + some;
    }

    private void push(String key) throws Exception {
        get(() -> {
            for (GuiEventListener widget : mc().gui.screen().children()) {
                if (widget instanceof Button button && button.active && button.getMessage().getContents() instanceof TranslatableContents text && text.getKey().equals(key)) {
                    button.onPress(new MouseButtonEvent(button.getX() + 2, button.getY() + 2, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)));
                    return null;
                }
            }
            throw new IllegalStateException("düğme yok: " + key);
        });
    }

    /** Küçük bir WAV dosyası: vuruşlu bir ses. */
    private static byte[] wave(int seconds) {
        int rate = 44100;
        java.nio.ByteBuffer out = java.nio.ByteBuffer.allocate(44 + rate * seconds * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        out.put("RIFF".getBytes()).putInt(36 + rate * seconds * 2).put("WAVEfmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 1).putInt(rate).putInt(rate * 2)
                .putShort((short) 2).putShort((short) 16).put("data".getBytes()).putInt(rate * seconds * 2);
        for (int i = 0; i < rate * seconds; i++) {
            out.putShort((short) (Math.sin(i * 2 * Math.PI * 440 / rate) * 12000 * Math.exp(-(i % (rate / 2)) / 6000.0)));
        }
        return out.array();
    }

    private volatile String tones = "";

    /** Az önce oynanan arena arşiv dünyasında gezilir, sonra dışarı çıkılır. */
    private void museum() throws Exception {
        get(() -> {
            mc().player.connection.sendChat("DENEME-BITIR");
            return null;
        });
        waitFor("maçın kapanması", 90, () -> signals.stream().anyMatch(text -> text.startsWith("arsiv-")));
        String name = signals.stream().filter(text -> text.startsWith("arsiv-")).findFirst().orElseThrow().substring(6);
        screen = "";
        command("kule sayfa arsiv." + name);
        waitFor("arşiv kaydı", 10, () -> screen.equals("PageScreen"));
        Thread.sleep(400);
        shoot("arsiv-kaydi");
        close();
        command("kule arsiv gez " + name);
        waitFor("arşiv dünyası", 60, () -> mc().level != null && mc().level.dimension() == KuleSavasi.MUSEUM);
        Thread.sleep(6000);
        int[] counts = shoot("arsiv-dunyasi");
        report.check("eski arena ayrı dünyada gezilir", counts[3] == 0 && get(() -> mc().player.getAbilities().mayfly
                && !mc().level.getBlockState(mc().player.blockPosition().below()).isAir()));
        command("kule arsiv cik");
        waitFor("arşivden çıkış", 30, () -> mc().level != null && mc().level.dimension() != KuleSavasi.MUSEUM);
        Thread.sleep(1500);
        menu();
        shoot("menu-son");
    }

    private void hold(boolean down) throws Exception {
        get(() -> {
            mc().options.keyUp.setDown(down);
            return null;
        });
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
        long[] sum = new long[3];
        int white = 0;
        int dark = 0;
        Set<Integer> kinds = new java.util.HashSet<>();
        for (int y = 0; y < image.getHeight(); y += 4) {
            for (int x = 0; x < image.getWidth(); x += 4) {
                int argb = image.getPixel(x, y);
                int r = argb >> 16 & 255;
                int g = argb >> 8 & 255;
                int b = argb & 255;
                sum[0] += r;
                sum[1] += g;
                sum[2] += b;
                white += r + g + b > 720 ? 1 : 0;
                dark += r + g + b < 60 ? 1 : 0;
                kinds.add(argb >> 3 & 0x1F1F1F);
            }
        }
        int all = image.getWidth() * image.getHeight() / 16;
        tones = "ortalama renk " + sum[0] / all + "," + sum[1] / all + "," + sum[2] / all + ", beyaz %" + white * 100 / all + ", koyu %" + dark * 100 / all + ", " + kinds.size() + " renk";
        picture.complete(counts);
    }

    @SubscribeEvent
    public void onScreen(ScreenEvent.Init.Post event) {
        screen = event.getScreen().getClass().getSimpleName();
        StringBuilder texts = new StringBuilder();
        for (GuiEventListener widget : event.getListenersList()) {
            if (widget instanceof net.minecraft.client.gui.components.AbstractWidget text) {
                texts.append(" | ").append(text.getMessage().getString());
            }
        }
        if ((event.getScreen().getTitle().getString() + texts).contains("kulesavasi.")) {
            report.check("çevirisi olmayan yazı yok: " + texts, false);
        }
        report.note("ekran " + event.getScreen().getClass().getSimpleName() + ": " + event.getScreen().getTitle().getString() + texts);
        if (screen.equals("KuleScreen")) {
            int bottom = event.getListenersList().stream().filter(Button.class::isInstance).mapToInt(widget -> ((Button) widget).getY() + ((Button) widget).getHeight()).max().orElse(0);
            if (bottom > event.getScreen().height) {
                report.check("menü ekrana sığar: " + bottom + " / " + event.getScreen().height, false);
            }
        }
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
