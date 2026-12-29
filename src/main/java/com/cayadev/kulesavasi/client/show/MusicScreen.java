package com.cayadev.kulesavasi.client.show;

import com.cayadev.kulesavasi.KuleConfig;
import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.show.Clip;
import com.cayadev.kulesavasi.core.show.Tune;
import com.cayadev.kulesavasi.show.ShowPayloads;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import javax.sound.sampled.AudioFormat;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Sahne müziği: hazır müziklerden seçme, kendi dosyasını yükleme, dinleme ve bu bilgisayardaki ses ayarları. */
public final class MusicScreen extends Screen {
    /** Ekran kapansa da seçilmiş dosya kaybolmasın. */
    private static AudioReader.Track track;
    private static float[] wave;
    private static String file = "";
    private static double start;

    private final Screen back;
    private Component status = Component.empty();
    private boolean busy;
    private ShowSound preview;
    private String playing = "";
    private Clip made;
    private double madeAt = -1;
    private int waveTop;

    public MusicScreen(Screen back) {
        super(Component.translatable("kulesavasi.music.title"));
        this.back = back;
    }

    private static Component say(String key, Object... args) {
        return Component.translatable("kulesavasi.music." + key, args);
    }

    void refresh() {
        rebuildWidgets();
    }

    @Override
    protected void init() {
        ShowPayloads.Choice choice = ShowClient.choice();
        int w = Math.min(320, width - 16);
        int left = (width - w) / 2;
        int half = (w - 6) / 2;
        int y = Math.max(34, height / 2 - 100);
        Tune[] tunes = Tune.values();
        for (int i = 0; i < tunes.length; i++) {
            Tune tune = tunes[i];
            int x = left + i % 2 * (half + 6);
            int row = y + i / 2 * 20;
            boolean chosen = choice.tune().equals(tune.id());
            add(x, row, half - 24, chosen ? mark(Component.translatable(tune.key())) : Component.translatable(tune.key()), !chosen, () -> choose(tune.id()));
            add(x + half - 22, row, 22, Component.literal(playing.equals(tune.id()) ? "■" : "▶"), true, () -> listen(tune));
        }
        y += 66;
        boolean own = choice.tune().equals(Tune.OWN);
        boolean has = !choice.own().isEmpty();
        Component name = say(has ? "own" : "own_none");
        add(left, y, half - 24, own ? mark(name) : name, has && !own && choice.allowed(), () -> choose(Tune.OWN));
        add(left + half - 22, y, 22, Component.literal(playing.equals(choice.own()) && has ? "■" : "▶"), has && ShowClient.library().read(choice.own()) != null,
                () -> listen(choice.own(), ShowClient.library().read(choice.own())));
        add(left + half + 6, y, half, say("pick"), !busy && choice.allowed(), this::pick);
        y += 22;
        waveTop = y;
        if (track != null) {
            addRenderableWidget(new Wave(left, y, w, 34));
            y += 37;
            add(left, y, half, say(playing.equals("deneme") ? "stop" : "listen"), !busy, () -> cut(clip -> listen("deneme", clip)));
            add(left + half + 6, y, half, say("upload"), !busy && choice.allowed() && sent.isEmpty(), () -> cut(this::upload));
        } else {
            y += 37;
        }
        y += 24;
        addRenderableWidget(new Volume(left, y, half, 18));
        toggle(left + half + 6, y, half, "others", KuleConfig.SHOW_MUTE_OTHERS);
        y += 20;
        toggle(left, y, half, "flash", KuleConfig.SHOW_SOFT_FLASH);
        add(left + half + 6, y, half, Component.translatable(back == null ? "gui.done" : "kulesavasi.menu.back"), true, this::onClose);
    }

    private static Component mark(Component name) {
        return Component.literal("✔ ").append(name).withStyle(ChatFormatting.GOLD);
    }

    private void add(int x, int y, int w, Component label, boolean active, Runnable action) {
        Button button = Button.builder(label, ignored -> action.run()).bounds(x, y, w, 18).build();
        button.active = active;
        addRenderableWidget(button);
    }

    private void toggle(int x, int y, int w, String key, ModConfigSpec.BooleanValue value) {
        add(x, y, w, say(key + (value.get() ? ".on" : ".off")), true, () -> {
            value.set(!value.get());
            value.save();
            rebuildWidgets();
        });
    }

    private void choose(String tune) {
        ClientPacketDistributor.sendToServer(new ShowPayloads.Choose(tune));
    }

    // --- Dinleme

    private void silence() {
        if (preview != null) {
            preview.fade(0, 4);
            preview = null;
        }
        playing = "";
    }

    private void listen(Tune tune) {
        play(tune.id(), ShowSound.of(tune.id(), SoundSource.RECORDS, ShowClient.volume(), true));
    }

    private void listen(String name, Clip clip) {
        if (clip != null) {
            play(name, ShowSound.of(clip, ShowClient.volume()));
        }
    }

    private void play(String name, ShowSound sound) {
        boolean stop = playing.equals(name);
        silence();
        if (!stop) {
            Minecraft.getInstance().getMusicManager().stopPlaying();
            Minecraft.getInstance().getSoundManager().play(sound);
            preview = sound;
            playing = name;
        }
        rebuildWidgets();
    }

    // --- Kendi dosyası

    private void pick() {
        busy = true;
        status = say("picking").copy().withStyle(ChatFormatting.AQUA);
        rebuildWidgets();
        CompletableFuture.supplyAsync(() -> {
            try {
                return choosePath();
            } catch (IOException | InterruptedException e) {
                KuleSavasi.LOGGER.warn("Dosya seçme penceresi açılamadı", e);
                return Path.of("");
            }
        }).thenAcceptAsync(path -> {
            busy = false;
            if (path == null) {
                status = Component.empty();
                rebuildWidgets();
            } else if (path.toString().isEmpty()) {
                fail("no_picker");
            } else {
                open(path);
            }
        }, minecraft);
    }

    /** İşletim sisteminin dosya penceresini açar. @return vazgeçildiyse null */
    private static Path choosePath() throws IOException, InterruptedException {
        String system = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        ProcessBuilder builder;
        if (system.contains("win")) {
            builder = new ProcessBuilder("powershell.exe", "-NoProfile", "-STA", "-Command", "[Console]::OutputEncoding = [System.Text.Encoding]::UTF8; "
                    + "Add-Type -AssemblyName System.Windows.Forms; $d = New-Object System.Windows.Forms.OpenFileDialog; "
                    + "$d.Filter = 'MP3, OGG, WAV|*.mp3;*.ogg;*.wav'; if ($d.ShowDialog() -eq 'OK') { Write-Output $d.FileName }");
        } else if (system.contains("mac")) {
            builder = new ProcessBuilder("osascript", "-e", "POSIX path of (choose file of type {\"public.audio\"})");
        } else {
            builder = new ProcessBuilder("zenity", "--file-selection", "--file-filter=MP3, OGG, WAV | *.mp3 *.ogg *.wav");
        }
        Process process = builder.redirectErrorStream(true).start();
        String output;
        try (InputStream in = process.getInputStream()) {
            output = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        process.waitFor();
        // Pencere programı uyarı da yazabilir; son geçerli yol alınır.
        Path found = null;
        for (String line : output.split("\\R")) {
            try {
                if (!line.isBlank() && Files.isRegularFile(Path.of(line.trim()))) {
                    found = Path.of(line.trim());
                }
            } catch (java.nio.file.InvalidPathException e) {
                // Yol değil, uyarı satırı.
            }
        }
        return found;
    }

    @Override
    public void onFilesDrop(List<Path> files) {
        if (!busy && !files.isEmpty() && ShowClient.choice().allowed()) {
            open(files.getFirst());
        }
    }

    private void open(Path path) {
        busy = true;
        status = say("reading").copy().withStyle(ChatFormatting.AQUA);
        silence();
        rebuildWidgets();
        CompletableFuture.supplyAsync(() -> {
            try {
                return Files.size(path) > AudioReader.MAX_FILE ? null : AudioReader.read(Files.readAllBytes(path), MusicScreen::ogg);
            } catch (IOException e) {
                return null;
            }
        }).whenCompleteAsync((read, problem) -> {
            busy = false;
            if (read == null) {
                fail("unreadable");
                return;
            }
            track = read;
            wave = read.peaks(300);
            file = path.getFileName().toString();
            start = 0;
            made = null;
            status = say("read", shorter(file)).copy().withStyle(ChatFormatting.GREEN);
            rebuildWidgets();
        }, minecraft);
    }

    private static String shorter(String name) {
        return name.length() > 34 ? name.substring(0, 32) + "…" : name;
    }

    private static void ogg(byte[] data, AudioReader.Track into) throws IOException {
        try (JOrbisAudioStream stream = new JOrbisAudioStream(new ByteArrayInputStream(data))) {
            AudioFormat format = stream.getFormat();
            if (!into.format(format.getChannels(), (int) format.getSampleRate())) {
                return;
            }
            boolean[] room = {true};
            while (room[0] && stream.readChunk(sample -> room[0] = room[0] && into.add(sample))) {
                // Bütün parçalar okunur.
            }
        }
    }

    private void fail(String key) {
        status = say(key).copy().withStyle(ChatFormatting.RED);
        rebuildWidgets();
    }

    /** Seçilen yerden başlayan bölümü hazırlar; aynı yer için bir kez yapılır. */
    private void cut(java.util.function.Consumer<Clip> then) {
        if (made != null && madeAt == start) {
            then.accept(made);
            return;
        }
        busy = true;
        status = say("reading").copy().withStyle(ChatFormatting.AQUA);
        rebuildWidgets();
        AudioReader.Track from = track;
        double at = start;
        CompletableFuture.supplyAsync(() -> from.clip(at)).whenCompleteAsync((clip, problem) -> {
            busy = false;
            status = Component.empty();
            if (clip == null) {
                fail("silent");
                return;
            }
            made = clip;
            madeAt = at;
            rebuildWidgets();
            then.accept(clip);
        }, minecraft);
    }

    private void upload(Clip clip) {
        sent = ShowClient.library().upload(clip);
        patience = 0;
        status = Component.empty();
        rebuildWidgets();
    }

    /** Gönderilen müziğin özeti; sunucu kabul edince boşalır. */
    private static String sent = "";
    private static int patience;

    /** Gönderim bitince sunucunun cevabı beklenir; gelmezse yüklenmiş sayılmaz. */
    @Override
    public void tick() {
        if (sent.isEmpty() || ShowClient.library().progress() >= 0) {
            return;
        }
        if (ShowClient.choice().own().equals(sent)) {
            sent = "";
            status = say("sent").copy().withStyle(ChatFormatting.GREEN);
            rebuildWidgets();
        } else if (++patience > 120) {
            sent = "";
            fail("retry");
        }
    }

    @Override
    public void removed() {
        silence();
    }

    @Override
    public void onClose() {
        if (sent.isEmpty()) {
            track = null;
        }
        minecraft.gui.setScreen(back);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static String clock(double seconds) {
        return (int) seconds / 60 + ":" + String.format(Locale.ROOT, "%02d", (int) seconds % 60);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
        super.extractRenderState(graphics, mouseX, mouseY, partial);
        int top = Math.max(34, height / 2 - 100);
        graphics.centeredText(font, title, width / 2, top - 26, 0xFFFFFFFF);
        double part = ShowClient.library().progress();
        Component line = part >= 0 ? say("sending", (int) (part * 100)).copy().withStyle(ChatFormatting.AQUA)
                : status.getString().isEmpty() ? say("about") : status;
        graphics.centeredText(font, line, width / 2, top - 13, 0xFFB8C0CC);
        if (track == null) {
            Component hint = ShowClient.choice().allowed() ? say("drop") : say("not_allowed");
            graphics.textWithWordWrap(font, hint, (width - Math.min(320, width - 16)) / 2 + 4, waveTop + 6, Math.min(320, width - 16) - 8, 0xFF8C94A3);
        }
    }

    /** Dalga resmi; tıklanan yer müziğin başlayacağı yerdir. */
    private final class Wave extends AbstractSliderButton {
        private Wave(int x, int y, int w, int h) {
            super(x, y, w, h, Component.empty(), start / Math.max(.001, track.seconds()));
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(say("start", clock(start), clock(Math.min(track.seconds(), start + Clip.MAX_SECONDS))));
        }

        @Override
        protected void applyValue() {
            start = Math.clamp(value * track.seconds(), 0, Math.max(0, track.seconds() - Clip.MIN_SECONDS));
            updateMessage();
        }

        @Override
        public void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
            int x = getX();
            int y = getY();
            int w = getWidth();
            int h = getHeight();
            graphics.fill(x, y, x + w, y + h, 0xC0101218);
            graphics.outline(x, y, w, h, isHoveredOrFocused() ? 0xFFFFFFFF : 0xFF565D6B);
            double from = start / track.seconds();
            double to = Math.min(1, (start + Clip.MAX_SECONDS) / track.seconds());
            for (int i = 0; i < w - 8; i++) {
                double at = i / (double) (w - 8);
                int tall = Math.max(1, Math.round(wave[(int) (at * wave.length)] * (h - 14) / 2));
                graphics.fill(x + 4 + i, y + 6 + (h - 14) / 2 - tall, x + 5 + i, y + 6 + (h - 14) / 2 + tall, at >= from && at <= to ? 0xFFFFC83A : 0xFF4A5160);
            }
            int mark = x + 4 + (int) (from * (w - 8));
            graphics.fill(mark, y + 1, mark + 1, y + h - 1, 0xFFFFFFFF);
            graphics.centeredText(font, getMessage(), x + w / 2, y + h - 10, 0xFFFFFFFF);
        }
    }

    private static final class Volume extends AbstractSliderButton {
        private Volume(int x, int y, int w, int h) {
            super(x, y, w, h, Component.empty(), KuleConfig.SHOW_MUSIC_VOLUME.get() / 100.0);
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(say("volume", (int) Math.round(value * 100)));
        }

        @Override
        protected void applyValue() {
            KuleConfig.SHOW_MUSIC_VOLUME.set((int) Math.round(value * 100));
        }

        @Override
        public void onRelease(net.minecraft.client.input.MouseButtonEvent event) {
            super.onRelease(event);
            KuleConfig.SHOW_MUSIC_VOLUME.save();
        }
    }
}
