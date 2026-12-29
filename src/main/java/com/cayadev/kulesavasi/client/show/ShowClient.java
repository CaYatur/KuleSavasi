package com.cayadev.kulesavasi.client.show;

import com.cayadev.kulesavasi.KuleConfig;
import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.show.Clip;
import com.cayadev.kulesavasi.core.show.Dance;
import com.cayadev.kulesavasi.core.show.ShowClock;
import com.cayadev.kulesavasi.core.show.Tune;
import com.cayadev.kulesavasi.show.ShowPayloads;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Raunt sonu gösterisinin istemci tarafı: saati, kamerası, çizimi, sesleri ve tuşları. */
@Mod(value = KuleSavasi.ID, dist = Dist.CLIENT)
public final class ShowClient {
    /** Atlamak için basılı tutma süresi; savaştan kalan zıplama tuşu gösteriyi atlatmasın. */
    private static final int HOLD = 20;
    /** Göğü örten kubbenin sahnedeki yarıçapı. Alttaki arena bunun dışında kalır. */
    private static final double DOME = 88;

    private static final MusicLibrary LIBRARY = new MusicLibrary();
    private static final ShowRenderer RENDERER = new ShowRenderer();
    private static ShowPayloads.Choice choice = new ShowPayloads.Choice("", "", true);
    private static ShowClient show;

    public ShowClient(IEventBus modBus) {
        modBus.addListener(ShowClient::registerPayloads);
        modBus.addListener(ShowClient::registerLayers);
        NeoForge.EVENT_BUS.register(ShowClient.class);
    }

    // --- Süren gösteri

    private ShowPayloads.Start script;
    private ClientLevel level;
    private Vec3 center;
    private ShowClock clock;
    private NukeScene nuke;
    private StageScene stage;
    private Ruin ruin;
    private Puppets puppets;
    private ShowHud hud;
    private boolean starring;
    private double bpm;
    /** Müziğin çalmaya başladığı sahne saniyesi. */
    private double musicFrom = -1;
    private final List<ShowSound> effects = new ArrayList<>();
    private ShowSound siren;
    private ShowSound music;
    private int cues;
    private int held;
    private boolean voted;
    private int votes;
    private int viewers;

    private ShowClient(ShowPayloads.Start script, ClientLevel level) {
        this.script = script;
        this.level = level;
        center = new Vec3(script.x(), script.y(), script.z());
        clock = new ShowClock(script.bombTicks(), script.stageTicks(), script.elapsed());
        Minecraft mc = Minecraft.getInstance();
        double detail = switch (mc.options.particles().get()) {
            case ALL -> 1;
            case DECREASED -> .65;
            case MINIMAL -> .4;
        };
        nuke = new NukeScene(script.bombTicks() / 20.0, script.halfX(), script.halfZ(), mc.options.getEffectiveRenderDistance() * 16, script.seed(), detail);
        nuke.settle((x, y, z) -> {
            BlockPos pos = BlockPos.containing(center.x + x, center.y + y, center.z + z);
            return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
        });
        stage = new StageScene(script.stageTicks() / 20.0, script.color(), script.stars().size(), !script.mvp().isEmpty(), !script.prizes().isEmpty(), detail);
        ruin = new Ruin(level, new RuinShape(script.seed(), Math.min(script.halfX(), script.halfZ())), center.x, center.y, center.z,
                (int) script.halfX() + 64, (int) script.halfZ() + 64);
        puppets = new Puppets(level, script.stars());
        starring = mc.player != null && script.stars().stream().anyMatch(star -> star.id().equals(mc.player.getUUID()));
        hud = new ShowHud(texts());
    }

    private static String say(String key, Object... args) {
        return Component.translatable(key, args).getString();
    }

    private static List<ShowHud.Name> names(List<ShowPayloads.Name> names) {
        return names.stream().map(name -> new ShowHud.Name(name.name(), name.color())).toList();
    }

    private static String line(ShowPayloads.Line line) {
        return say(line.stat().key(), line.value());
    }

    private ShowHud.Texts texts() {
        List<ShowHud.Star> stars = script.stars().stream()
                .map(star -> new ShowHud.Star(star.name(), star.color(), star.best().isEmpty() ? "" : line(star.best().getFirst()))).toList();
        List<ShowHud.Prize> prizes = script.prizes().stream()
                .map(prize -> new ShowHud.Prize(say(prize.award().key()), String.valueOf(prize.value()), names(prize.holders()))).toList();
        List<String> dances = new ArrayList<>();
        if (starring) {
            for (Dance dance : Dance.values()) {
                if (dance != Dance.ALKIS) {
                    dances.add(say(dance.key()));
                }
            }
        }
        ShowPayloads.Music song = script.music();
        String name = own() == null ? say("kulesavasi.tune." + song.tune()) : say("kulesavasi.show.own_song");
        return new ShowHud.Texts(say("kulesavasi.show.warning"),
                script.winner().isEmpty() ? say("kulesavasi.show.draw") : say("kulesavasi.show.winner", script.winner()).toUpperCase(Locale.forLanguageTag(language())),
                script.color(), say(script.mvp().size() > 1 ? "kulesavasi.show.mvp_shared" : "kulesavasi.show.mvp"), names(script.mvp()),
                say("kulesavasi.show.points", script.points()), script.reasons().stream().map(ShowClient::line).toList(),
                song.owner().isEmpty() ? name : say("kulesavasi.show.song", song.owner(), name), stars, say("kulesavasi.show.prizes"), prizes, dances,
                say("kulesavasi.show.dance_hint"));
    }

    private static String language() {
        return Minecraft.getInstance().options.languageCode.replace('_', '-');
    }

    /** Çalınacak yüklenmiş müzik; yoksa, kapalıysa veya henüz gelmediyse null. */
    private Clip own() {
        ShowPayloads.Music song = script.music();
        Minecraft mc = Minecraft.getInstance();
        boolean mine = mc.player != null && song.owner().equals(mc.player.getScoreboardName());
        return song.hash().isEmpty() || KuleConfig.SHOW_MUTE_OTHERS.get() && !mine ? null : LIBRARY.read(song.hash());
    }

    // --- Dışarıya

    static ShowPayloads.Choice choice() {
        return choice;
    }

    /** Sunucudaki yüklenmiş müziğimin özeti; yoksa boş. */
    public static String ownMusic() {
        return choice.own();
    }

    static MusicLibrary library() {
        return LIBRARY;
    }

    public static boolean running() {
        return show != null;
    }

    /** Denemeler için: sürenin özeti. */
    public static String metrics() {
        return show == null ? "yok" : show.clock.scene() + " " + show.clock.elapsed() + " yüzey " + RENDERER.quads() + " hücre " + show.ruin.changedCells()
                + " sahnede " + show.puppets.drawn() + "/" + show.puppets.size() + " ses " + show.effects.stream().filter(ShowClient::playing).count()
                + " müzik " + (show.music != null && playing(show.music));
    }

    private static boolean playing(ShowSound sound) {
        return Minecraft.getInstance().getSoundManager().isActive(sound);
    }

    /** Denemeler için: patlamanın bu oyuncunun ekranında değiştirdiği hücre. */
    public static int ruined() {
        return show == null ? 0 : show.ruin.changedCells();
    }

    private static float partial() {
        return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
    }

    private double seconds() {
        return (clock.inScene() + partial()) / 20.0;
    }

    private Shot shot() {
        return clock.scene() == ShowClock.Scene.BOMB ? nuke.camera(seconds()) : stage.camera(seconds());
    }

    /** Kameranın dünyadaki yeri; gösteri yoksa null. */
    public static Shot shotInWorld() {
        if (show == null || show.level != Minecraft.getInstance().level) {
            return null;
        }
        Shot shot = show.shot();
        return new Shot(shot.x() + show.center.x, shot.y() + show.center.y, shot.z() + show.center.z, shot.yaw(), shot.pitch(), shot.roll(), shot.fov());
    }

    /** İzleyenler hiç, ötekiler sahnede ve dalga geçtikten sonra çizilmez. */
    public static boolean hides(Entity entity) {
        if (show == null) {
            return false;
        }
        if (entity instanceof Player || show.clock.scene() != ShowClock.Scene.BOMB) {
            return true;
        }
        return Ruin.passed(NukeScene.wave(show.nuke.after(show.seconds())), entity.getX() - show.center.x, entity.getZ() - show.center.z);
    }

    // --- Paketler

    private static void registerPayloads(RegisterClientPayloadHandlersEvent event) {
        event.register(ShowPayloads.Start.TYPE, (payload, context) -> start(payload));
        event.register(ShowPayloads.Sync.TYPE, (payload, context) -> {
            if (show != null) {
                show.sync(payload);
            }
        });
        event.register(ShowPayloads.Danced.TYPE, (payload, context) -> {
            if (show != null) {
                show.puppets.dance(payload.id(), Dance.of(payload.dance()), show.stageSeconds());
            }
        });
        event.register(ShowPayloads.End.TYPE, (payload, context) -> end());
        event.register(ShowPayloads.Choice.TYPE, (payload, context) -> {
            choice = payload;
            if (Minecraft.getInstance().gui.screen() instanceof MusicScreen screen) {
                screen.refresh();
            }
        });
        event.register(ShowPayloads.Offer.TYPE, (payload, context) -> LIBRARY.offered(payload.hash()));
        event.register(ShowPayloads.Part.TYPE, (payload, context) -> LIBRARY.received(payload));
    }

    private double stageSeconds() {
        return clock.scene() == ShowClock.Scene.BOMB ? 0 : seconds();
    }

    private static void start(ShowPayloads.Start payload) {
        end();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        if (mc.gui.screen() != null && !(mc.gui.screen() instanceof ChatScreen)) {
            mc.gui.setScreen(null);
        }
        mc.gui.hud.clearTitles();
        show = new ShowClient(payload, mc.level);
        // Sahnenin ortasında gelen, duyması gerekmeyen eski sesleri duymaz.
        show.cues = show.clock.elapsed() > 20 ? show.passedCues() : 0;
    }

    private static void end() {
        if (show == null) {
            return;
        }
        ShowClient old = show;
        show = null;
        old.ruin.restore();
        old.effects.forEach(sound -> sound.fade(0, 8));
        if (old.music != null) {
            old.music.fade(0, 24);
        }
    }

    private void sync(ShowPayloads.Sync payload) {
        votes = payload.votes();
        viewers = payload.viewers();
        if (Math.abs(payload.elapsed() - clock.elapsed()) > 4) {
            clock.set(payload.elapsed());
        }
        if (votes == 0) {
            voted = false;
        }
    }

    // --- Her tick

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onTickStart(ClientTickEvent.Pre event) {
        if (show != null) {
            show.keys();
        }
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        LIBRARY.tick();
        if (show == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != show.level) {
            end();
            return;
        }
        if (!mc.isPaused()) {
            show.tick();
        }
    }

    private void tick() {
        clock.tick();
        Minecraft.getInstance().getMusicManager().stopPlaying();
        if (clock.scene() == ShowClock.Scene.BOMB) {
            double after = nuke.after(clock.inScene() / 20.0);
            if (after > 0) {
                ruin.spread(NukeScene.wave(after));
            }
        } else if (ruin.changedCells() > 0) {
            // Sahne başlarken herkes beyaz ışığın içindedir; altta harita eski hâline döner.
            ruin.restore();
        }
        sounds();
    }

    /** Çalınacak anı gelen sesler sırayla başlar. */
    private int passedCues() {
        double now = clock.elapsed() / 20.0;
        double[] at = cueTimes();
        int passed = 0;
        while (passed < at.length && at[passed] < now - .5) {
            passed++;
        }
        return passed;
    }

    private double[] cueTimes() {
        double boom = nuke.boomAt();
        return new double[] {.1, Math.max(.2, boom - 5), boom, boom + 1.05};
    }

    private void sounds() {
        double now = clock.elapsed() / 20.0;
        double[] at = cueTimes();
        while (cues < at.length && clock.scene() == ShowClock.Scene.BOMB && at[cues] <= now) {
            switch (cues++) {
                case 0 -> siren = effect("siren", .75F);
                case 1 -> effect("dusus", .8F);
                case 2 -> effect("patlama", 1);
                default -> effect("dalga", .9F);
            }
        }
        // Patlamadan hemen önce sirenler susar.
        if (siren != null && now > nuke.boomAt() - 1.3) {
            siren.fade(0, 18);
            siren = null;
        }
        if (clock.scene() == ShowClock.Scene.STAGE) {
            if (music == null) {
                effects.forEach(sound -> sound.fade(0, 30));
                Clip own = own();
                Tune tune = Tune.parse(script.music().tune());
                tune = tune == null ? Tune.ZAFER : tune;
                bpm = own == null ? tune.bpm() : own.bpm();
                music = own == null ? ShowSound.of(tune.id(), SoundSource.RECORDS, volume(), true) : ShowSound.of(own, volume());
                musicFrom = clock.inScene() / 20.0;
                Minecraft.getInstance().getSoundManager().play(music);
            } else if (clock.total() - clock.elapsed() == 40) {
                music.fade(0, 38);
            }
        }
    }

    static float volume() {
        return KuleConfig.SHOW_MUSIC_VOLUME.get() / 100F;
    }

    private ShowSound effect(String name, float volume) {
        ShowSound sound = ShowSound.of(name, SoundSource.AMBIENT, volume, false);
        effects.add(sound);
        Minecraft.getInstance().getSoundManager().play(sound);
        return sound;
    }

    private double beat(double stageSeconds) {
        return Math.max(0, stageSeconds - Math.max(0, musicFrom)) * (bpm == 0 ? 120 : bpm) / 60;
    }

    /** Gösteri sürerken tuşlar oyuna geçmez; 1-6 dans, basılı tutulan zıplama atlama oyudur. Sohbet ve menü açıktır. */
    private void keys() {
        Minecraft mc = Minecraft.getInstance();
        KeyMapping[] slots = mc.options.keyHotbarSlots;
        for (int i = 0; i < slots.length; i++) {
            boolean pressed = false;
            while (slots[i].consumeClick()) {
                pressed = true;
            }
            if (pressed && starring && clock.scene() == ShowClock.Scene.STAGE && i + 1 < Dance.values().length) {
                ClientPacketDistributor.sendToServer(new ShowPayloads.Dance(i + 1));
            }
        }
        held = mc.gui.screen() == null && mc.options.keyJump.isDown() && !voted ? held + 1 : 0;
        if (held >= HOLD) {
            held = 0;
            voted = true;
            ClientPacketDistributor.sendToServer(new ShowPayloads.Skip());
        }
        for (KeyMapping key : mc.options.keyMappings) {
            if (key != mc.options.keyChat && key != mc.options.keyCommand && key != mc.options.keyPlayerList && key != mc.options.keyScreenshot
                    && key != mc.options.keyFullscreen) {
                while (key.consumeClick()) {
                    // Biriken basış atılır.
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onMove(MovementInputUpdateEvent event) {
        if (show != null) {
            event.getInput().keyPresses = Input.EMPTY;
            event.getInput().moveVector = Vec2.ZERO;
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        end();
        LIBRARY.clear();
        choice = new ShowPayloads.Choice("", "", true);
    }

    // --- Görüntü

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFov(ViewportEvent.ComputeFov event) {
        if (show != null) {
            event.setFOV((float) show.shot().fov());
        }
    }

    private static final double[] DAY = {.75, .85, 1};
    private static final double[] DAY_TOP = {.47, .65, 1};

    /** Ufuktaki renk; sis de bu renktedir. */
    private double[] horizon(double[] day) {
        double[] sky = clock.scene() == ShowClock.Scene.BOMB ? nuke.sky(seconds()) : stage.sky();
        double lift = clock.scene() == ShowClock.Scene.BOMB ? 1 : 1.3;
        double[] mixed = new double[3];
        for (int i = 0; i < 3; i++) {
            mixed[i] = Math.min(1, Shot.mix(day[i], sky[i] * lift, sky[3]));
        }
        return mixed;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        if (show != null) {
            double[] color = show.horizon(DAY);
            event.setRed((float) color[0]);
            event.setGreen((float) color[1]);
            event.setBlue((float) color[2]);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFog(ViewportEvent.RenderFog event) {
        if (show == null) {
            return;
        }
        var fog = event.getFogData();
        boolean bomb = show.clock.scene() == ShowClock.Scene.BOMB;
        float sight = Minecraft.getInstance().options.getEffectiveRenderDistance() * 16F;
        fog.environmentalStart = bomb ? sight * .9F : 70;
        fog.environmentalEnd = bomb ? sight * 2.6F : 260;
        fog.renderDistanceStart = bomb ? sight * .92F : 400;
        fog.renderDistanceEnd = bomb ? Math.max(sight * 1.25F, 260) : 800;
        fog.skyEnd = fog.environmentalEnd;
        fog.cloudEnd = fog.environmentalEnd;
    }

    @SubscribeEvent
    public static void onSubmit(SubmitCustomGeometryEvent event) {
        if (show == null || show.level != Minecraft.getInstance().level) {
            return;
        }
        Vec3 camera = event.getLevelRenderState().cameraRenderState.pos;
        RENDERER.begin(show.center, camera);
        double time = show.seconds();
        Shot shot = show.shot();
        if (show.clock.scene() == ShowClock.Scene.BOMB) {
            show.dome(shot.x(), shot.y(), shot.z(), Math.min(460, event.getLevelRenderState().cameraRenderState.depthFar * .8));
            show.nuke.draw(time, shot, RENDERER);
        } else {
            double beat = show.beat(time);
            show.dome(0, StageScene.FLOOR + 6, 0, DOME);
            show.stage.draw(time, beat, shot, RENDERER);
            show.puppets.submit(show.stage, time, beat, show.center, event.getLevelRenderState().cameraRenderState, event.getPoseStack(), event.getSubmitNodeCollector());
        }
        RENDERER.submit(event.getPoseStack(), event.getSubmitNodeCollector());
    }

    /** Oyunun göğünü örten, ufukta açık tepede koyu kubbe. */
    private void dome(double x, double y, double z, double radius) {
        double[] low = horizon(DAY);
        double[] top = horizon(DAY_TOP);
        boolean bomb = clock.scene() == ShowClock.Scene.BOMB;
        int around = 24;
        int rows = 10;
        for (int k = 0; k < rows; k++) {
            double a = -Math.PI / 2 + Math.PI * k / rows;
            double b = -Math.PI / 2 + Math.PI * (k + 1) / rows;
            double part = Shot.smooth(-.05, .8, Math.sin((a + b) / 2));
            int color = 0xFF000000;
            for (int i = 0; i < 3; i++) {
                color |= (int) (255 * Math.clamp(Shot.mix(low[i], top[i] * (bomb ? .8 : .45), part), 0, 1)) << 16 - i * 8;
            }
            for (int i = 0; i < around; i++) {
                double p = i * Math.PI * 2 / around;
                double q = (i + 1) * Math.PI * 2 / around;
                Boxes.face(RENDERER, Painter.Layer.SOLID,
                        x + Math.cos(p) * Math.cos(a) * radius, y + Math.sin(a) * radius, z + Math.sin(p) * Math.cos(a) * radius,
                        x + Math.cos(q) * Math.cos(a) * radius, y + Math.sin(a) * radius, z + Math.sin(q) * Math.cos(a) * radius,
                        x + Math.cos(q) * Math.cos(b) * radius, y + Math.sin(b) * radius, z + Math.sin(q) * Math.cos(b) * radius,
                        x + Math.cos(p) * Math.cos(b) * radius, y + Math.sin(b) * radius, z + Math.sin(p) * Math.cos(b) * radius, color);
            }
        }
    }

    // --- Yazılar

    private static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(KuleSavasi.id("show"), (graphics, delta) -> {
            if (show != null) {
                show.write(new GuiBoard(graphics));
            }
        });
    }

    private void write(Board board) {
        double time = seconds();
        double skipAt = board.height() - 14;
        if (clock.scene() == ShowClock.Scene.BOMB) {
            boolean soft = KuleConfig.SHOW_SOFT_FLASH.get() || Minecraft.getInstance().options.hideLightningFlash().get();
            hud.bomb(board, nuke, time, script.bombTicks() / 20.0, soft);
        } else {
            double beat = beat(time);
            hud.stage(board, stage, shot(), time, beat, puppets.heads(stage, time, beat));
            skipAt = 8;
        }
        if (clock.elapsed() > 30 && clock.total() - clock.elapsed() > 30) {
            String text = voted ? say("kulesavasi.show.voted", votes, viewers)
                    : say("kulesavasi.show.skip", Minecraft.getInstance().options.keyJump.getTranslatedKeyMessage()) + (votes > 0 ? " " + votes + "/" + viewers : "");
            ShowHud.skip(board, text, Math.min(1, held / (double) HOLD), skipAt);
        }
    }

    /** Oyunun kendi göstergeleri gizlenir; sohbet, oyuncu listesi ve altyazı kalır. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLayer(RenderGuiLayerEvent.Pre event) {
        if (show != null && !event.getName().equals(VanillaGuiLayers.CHAT) && !event.getName().equals(VanillaGuiLayers.TAB_LIST)
                && !event.getName().equals(VanillaGuiLayers.SUBTITLE_OVERLAY) && !event.getName().equals(KuleSavasi.id("show"))) {
            event.setCanceled(true);
        }
    }
}
