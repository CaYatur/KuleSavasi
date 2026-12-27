package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.ImageFrameSpec;
import com.cayadev.kulesavasi.game.ImageStore;
import com.cayadev.kulesavasi.net.ImagePayloads;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import javax.imageio.ImageIO;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Resim Panosu yapılandırma ekranı: URL veya bilgisayardan dosya seçme, 1..32 blok boyut, sığdırma modu, çerçeve ve parlaklık. */
public final class ImageFrameScreen extends Screen {
    private final BlockPos pos;
    private final String originalSource;
    private String imageId;
    private int frameW;
    private int frameH;
    private ImageFrameSpec.FitMode fitMode;
    private boolean border;
    private boolean glow;
    private String sourceText;

    private EditBox sourceBox;
    private Component status = Component.empty();
    private boolean busy;
    private boolean picking;

    public ImageFrameScreen(ImagePayloads.Open open) {
        super(Component.translatable("kulesavasi.image.title"));
        this.pos = open.pos();
        this.imageId = open.imageId();
        this.frameW = ImageFrameSpec.clampBlocks(open.width());
        this.frameH = ImageFrameSpec.clampBlocks(open.height());
        this.fitMode = ImageFrameSpec.FitMode.parse(open.fitMode());
        this.border = open.border();
        this.glow = open.glow();
        this.sourceText = open.sourceLabel() == null ? "" : open.sourceLabel();
        this.originalSource = this.sourceText.trim();
    }

    private void syncSource() {
        if (sourceBox != null) {
            sourceText = sourceBox.getValue();
        }
    }

    private int sizeStep() {
        return minecraft != null && minecraft.hasShiftDown() ? 4 : 1;
    }

    @Override
    protected void init() {
        int cx = width / 2;
        int y = Math.max(28, height / 2 - 96);

        // Sol: URL veya dosya yolu kutusu; Sağ: bilgisayardan doğrudan "Dosya Seç" düğmesi.
        sourceBox = new EditBox(font, cx - 150, y + 14, 212, 20, Component.translatable("kulesavasi.image.source"));
        sourceBox.setMaxLength(1024);
        sourceBox.setValue(sourceText);
        sourceBox.setHint(Component.translatable("kulesavasi.image.source.hint"));
        addRenderableWidget(sourceBox);

        Button pickBtn = Button.builder(Component.translatable("kulesavasi.image.choose_file"), b -> openFilePicker())
                .bounds(cx + 66, y + 14, 84, 20).build();
        pickBtn.active = !busy && !picking;
        addRenderableWidget(pickBtn);

        int row1 = y + 46;
        addRenderableWidget(Button.builder(Component.literal("-"), b -> {
            syncSource();
            frameW = ImageFrameSpec.clampBlocks(frameW - sizeStep());
            rebuildWidgets();
        }).bounds(cx - 150, row1, 24, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("kulesavasi.image.width", frameW), b -> {})
                .bounds(cx - 124, row1, 96, 20).build()).active = false;
        addRenderableWidget(Button.builder(Component.literal("+"), b -> {
            syncSource();
            frameW = ImageFrameSpec.clampBlocks(frameW + sizeStep());
            rebuildWidgets();
        }).bounds(cx - 26, row1, 24, 20).build());

        addRenderableWidget(Button.builder(Component.literal("-"), b -> {
            syncSource();
            frameH = ImageFrameSpec.clampBlocks(frameH - sizeStep());
            rebuildWidgets();
        }).bounds(cx + 4, row1, 24, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("kulesavasi.image.height", frameH), b -> {})
                .bounds(cx + 30, row1, 96, 20).build()).active = false;
        addRenderableWidget(Button.builder(Component.literal("+"), b -> {
            syncSource();
            frameH = ImageFrameSpec.clampBlocks(frameH + sizeStep());
            rebuildWidgets();
        }).bounds(cx + 128, row1, 22, 20).build());

        int row2 = y + 74;
        addRenderableWidget(Button.builder(Component.translatable("kulesavasi.image.fit." + fitMode.key()), b -> {
            syncSource();
            fitMode = fitMode.next();
            rebuildWidgets();
        }).bounds(cx - 150, row2, 98, 20).build());

        addRenderableWidget(Button.builder(Component.translatable(border ? "kulesavasi.image.border.on" : "kulesavasi.image.border.off"), b -> {
            syncSource();
            border = !border;
            rebuildWidgets();
        }).bounds(cx - 48, row2, 96, 20).build());

        addRenderableWidget(Button.builder(Component.translatable(glow ? "kulesavasi.image.glow.on" : "kulesavasi.image.glow.off"), b -> {
            syncSource();
            glow = !glow;
            rebuildWidgets();
        }).bounds(cx + 52, row2, 98, 20).build());

        int row3 = y + 106;
        Button applyBtn = Button.builder(Component.translatable("kulesavasi.image.apply"), b -> apply())
                .bounds(cx - 150, row3, 146, 22).build();
        applyBtn.active = !busy && !picking;
        addRenderableWidget(applyBtn);

        addRenderableWidget(Button.builder(Component.translatable("kulesavasi.menu.back"), b -> onClose())
                .bounds(cx + 4, row3, 146, 22).build());
    }

    private void openFilePicker() {
        if (picking || busy) {
            return;
        }
        syncSource();
        picking = true;
        status = Component.translatable("kulesavasi.image.picking").withStyle(ChatFormatting.AQUA);
        rebuildWidgets();
        CompletableFuture.runAsync(() -> {
            String chosen = null;
            boolean failed = false;
            try {
                chosen = pickNativeImageFile();
            } catch (Throwable t) {
                failed = true;
            }
            String result = chosen;
            boolean err = failed;
            if (minecraft != null) {
                minecraft.execute(() -> {
                    picking = false;
                    if (err) {
                        status = Component.translatable("kulesavasi.image.err.picker").withStyle(ChatFormatting.RED);
                    } else if (result != null && !result.isBlank()) {
                        sourceText = result;
                        status = Component.translatable("kulesavasi.image.picked").withStyle(ChatFormatting.GREEN);
                    } else {
                        status = Component.empty();
                    }
                    rebuildWidgets();
                });
            }
        });
    }


    /** Harici kütüphane olmadan Windows/macOS/Linux yerel dosya seçme penceresini açar. */
    private static String pickNativeImageFile() throws Exception {
        String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
        ProcessBuilder pb;
        if (os.contains("win")) {
            String ps = "[Console]::OutputEncoding = [System.Text.Encoding]::UTF8; "
                    + "Add-Type -AssemblyName System.Windows.Forms; "
                    + "$d = New-Object System.Windows.Forms.OpenFileDialog; "
                    + "$d.Title = 'Resim Sec'; "
                    + "$d.Filter = 'Resim Dosyalari (*.png;*.jpg;*.jpeg;*.webp;*.gif)|*.png;*.jpg;*.jpeg;*.webp;*.gif|Tum Dosyalar (*.*)|*.*'; "
                    + "if ($d.ShowDialog() -eq 'OK') { Write-Output $d.FileName }";
            pb = new ProcessBuilder("powershell.exe", "-NoProfile", "-STA", "-Command", ps);
        } else if (os.contains("mac")) {
            pb = new ProcessBuilder("osascript", "-e",
                    "POSIX path of (choose file of type {\"public.image\"} with prompt \"Resim Seç\")");
        } else {
            pb = new ProcessBuilder("zenity", "--file-selection", "--title=Resim Seç",
                    "--file-filter=Resimler | *.png *.jpg *.jpeg *.webp *.gif");
        }
        pb.redirectErrorStream(true);
        Process proc = pb.start();
        String output;
        try (InputStream in = proc.getInputStream()) {
            output = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).trim();
        }
        proc.waitFor();
        if (output.isEmpty()) {
            return null;
        }
        // Son geçerli satırı al (PowerShell olası uyarılarını atla).
        String[] lines = output.split("\\R");
        for (int i = lines.length - 1; i >= 0; i--) {
            String line = lines[i].trim();
            if (!line.isEmpty() && Files.isRegularFile(Path.of(line))) {
                return line;
            }
        }
        return null;
    }

    private void apply() {
        syncSource();
        String trimmed = sourceText.trim();
        // Kaynak boşsa veya mevcut yüklenmiş resimle aynıysa yalnız boyut/mod/çerçeve/parlaklık ayarını anında uygula.
        if (trimmed.isEmpty() || trimmed.equals(imageId) || (!imageId.isEmpty() && trimmed.equals(originalSource))) {
            ClientPacketDistributor.sendToServer(new ImagePayloads.Config(pos, imageId, frameW, frameH, fitMode.key(), border, glow, trimmed));
            onClose();
            return;
        }
        busy = true;
        status = Component.translatable("kulesavasi.image.loading").withStyle(ChatFormatting.YELLOW);
        rebuildWidgets();
        CompletableFuture.runAsync(() -> loadAndUpload(trimmed));
    }

    private static final int MAX_LOCAL_RAW_BYTES = 24 * 1024 * 1024; // 24 MB ham yerel dosya okuma limiti

    private void loadAndUpload(String input) {
        try {
            byte[] rawBytes;
            if (input.startsWith("http://") || input.startsWith("https://")) {
                if (!ImageFrameSpec.isAllowedUrl(input)) {
                    fail("kulesavasi.image.err.url");
                    return;
                }
                HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NORMAL).build();
                HttpRequest req = HttpRequest.newBuilder(URI.create(input)).timeout(Duration.ofSeconds(15))
                        .header("User-Agent", "KuleSavasi/0.8.2").GET().build();
                HttpResponse<InputStream> resp = client.send(req, HttpResponse.BodyHandlers.ofInputStream());
                if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                    fail("kulesavasi.image.err.fetch");
                    return;
                }
                try (InputStream in = resp.body()) {
                    rawBytes = readBounded(in, MAX_LOCAL_RAW_BYTES);
                }
                if (rawBytes == null) {
                    fail("kulesavasi.image.err.size");
                    return;
                }
            } else {
                String clean = input.trim();
                if ((clean.startsWith("\"") && clean.endsWith("\"")) || (clean.startsWith("'") && clean.endsWith("'"))) {
                    clean = clean.substring(1, clean.length() - 1).trim();
                }
                Path file = Path.of(clean);
                if (!Files.isRegularFile(file)) {
                    fail("kulesavasi.image.err.file");
                    return;
                }
                long fileSize = Files.size(file);
                if (fileSize <= 0 || fileSize > MAX_LOCAL_RAW_BYTES) {
                    fail("kulesavasi.image.err.size");
                    return;
                }
                rawBytes = Files.readAllBytes(file);
            }
            if (isWebP(rawBytes)) {
                KuleSavasi.LOGGER.warn("Resim Panosu: WebP dosyası seçildi ({})", input);
                fail("kulesavasi.image.err.webp");
                return;
            }
            BufferedImage raw = decodeImage(rawBytes);
            if (raw == null || raw.getWidth() <= 0 || raw.getHeight() <= 0) {
                KuleSavasi.LOGGER.warn("Resim Panosu çözülemedi: {} ({} bayt, başlık={})", input, rawBytes.length, hexHead(rawBytes));
                fail("kulesavasi.image.err.format");
                return;
            }
            int[] dim = ImageFrameSpec.scaledDimensions(raw.getWidth(), raw.getHeight());
            int tw = dim[0];
            int th = dim[1];
            byte[] png = encodePng(raw, tw, th);
            // Büyük fotoğraflar 2 MB sınırını aşarsa otomatik olarak kademeli küçült.
            while (!ImageFrameSpec.isValidSize(png.length) && tw > 128 && th > 128) {
                tw = Math.max(64, (int) Math.round(tw * 0.75));
                th = Math.max(64, (int) Math.round(th * 0.75));
                png = encodePng(raw, tw, th);
            }
            if (!ImageFrameSpec.isValidSize(png.length)) {
                fail("kulesavasi.image.err.size");
                return;
            }
            final byte[] finalPng = png;
            String id = ImageStore.sha256(finalPng);
            ClientImageCache.register(id, finalPng);
            minecraft.execute(() -> {
                int chunkSize = ImageFrameSpec.CHUNK_BYTES;
                int total = (finalPng.length + chunkSize - 1) / chunkSize;
                for (int i = 0; i < total; i++) {
                    int from = i * chunkSize;
                    int len = Math.min(chunkSize, finalPng.length - from);
                    byte[] slice = new byte[len];
                    System.arraycopy(finalPng, from, slice, 0, len);
                    ClientPacketDistributor.sendToServer(new ImagePayloads.Upload(id, i, total, slice));
                }
                String label = input.length() > 160 ? input.substring(0, 160) : input;
                ClientPacketDistributor.sendToServer(new ImagePayloads.Config(pos, id, frameW, frameH, fitMode.key(), border, glow, label));
                busy = false;
                onClose();
            });
        } catch (Exception e) {
            KuleSavasi.LOGGER.warn("Resim Panosu yükleme hatası: {}", input, e);
            fail("kulesavasi.image.err.fetch");
        }
    }

    private static byte[] readBounded(InputStream in, int maxBytes) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int total = 0;
        int n;
        while ((n = in.read(buf)) != -1) {
            total += n;
            if (total > maxBytes) {
                return null;
            }
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }

    private static boolean isWebP(byte[] bytes) {
        return bytes.length >= 12
                && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
    }

    private static String hexHead(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        int n = Math.min(bytes.length, 12);
        for (int i = 0; i < n; i++) {
            if (i > 0) sb.append(' ');
            sb.append(String.format(java.util.Locale.ROOT, "%02X", bytes[i] & 0xFF));
        }
        return sb.toString();
    }

    /** Önce ImageIO, başarısız olursa LWJGL STBImage (PNG/JPG/BMP/TGA/GIF/PSD, 4 kanal RGBA) ile çözer. */
    private static BufferedImage decodeImage(byte[] bytes) {
        try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(bytes));
            if (img != null && img.getWidth() > 0 && img.getHeight() > 0) {
                return img;
            }
        } catch (Throwable ignored) {
        }
        return decodeWithStb(bytes);
    }

    private static BufferedImage decodeWithStb(byte[] bytes) {
        java.nio.ByteBuffer direct = org.lwjgl.system.MemoryUtil.memAlloc(bytes.length);
        try (org.lwjgl.system.MemoryStack stack = org.lwjgl.system.MemoryStack.stackPush()) {
            direct.put(bytes).flip();
            java.nio.IntBuffer w = stack.mallocInt(1);
            java.nio.IntBuffer h = stack.mallocInt(1);
            java.nio.IntBuffer comp = stack.mallocInt(1);
            java.nio.ByteBuffer pixels = org.lwjgl.stb.STBImage.stbi_load_from_memory(direct, w, h, comp, 4);
            if (pixels == null) {
                KuleSavasi.LOGGER.warn("STBImage çözemedi: {}", org.lwjgl.stb.STBImage.stbi_failure_reason());
                return null;
            }
            try {
                int width = w.get(0);
                int height = h.get(0);
                if (width <= 0 || height <= 0) {
                    return null;
                }
                BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
                int[] argb = new int[width * height];
                for (int i = 0; i < argb.length; i++) {
                    int r = pixels.get(i * 4) & 0xFF;
                    int g = pixels.get(i * 4 + 1) & 0xFF;
                    int b = pixels.get(i * 4 + 2) & 0xFF;
                    int a = pixels.get(i * 4 + 3) & 0xFF;
                    argb[i] = (a << 24) | (r << 16) | (g << 8) | b;
                }
                img.setRGB(0, 0, width, height, argb, 0, width);
                return img;
            } finally {
                org.lwjgl.stb.STBImage.stbi_image_free(pixels);
            }
        } catch (Throwable t) {
            KuleSavasi.LOGGER.warn("STBImage yedek çözücü hatası", t);
            return null;
        } finally {
            org.lwjgl.system.MemoryUtil.memFree(direct);
        }
    }

    private static byte[] encodePng(BufferedImage raw, int tw, int th) throws Exception {
        BufferedImage scaled = new BufferedImage(tw, th, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = scaled.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.drawImage(raw, 0, 0, tw, th, null);
        g2.dispose();
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(scaled, "png", baos);
        return baos.toByteArray();
    }

    private void fail(String key) {
        if (minecraft != null) {
            minecraft.execute(() -> {
                busy = false;
                status = Component.translatable(key).withStyle(ChatFormatting.RED);
                rebuildWidgets();
            });
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        int cx = width / 2;
        int y = Math.max(28, height / 2 - 96);
        graphics.centeredText(font, title, cx, y - 14, 0xFFFFFFFF);
        graphics.text(font, Component.translatable("kulesavasi.image.source"), cx - 150, y + 2, 0xFFD0D8E0, true);
        if (!status.getString().isEmpty()) {
            graphics.centeredText(font, status, cx, y + 136, 0xFFFFFFFF);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
