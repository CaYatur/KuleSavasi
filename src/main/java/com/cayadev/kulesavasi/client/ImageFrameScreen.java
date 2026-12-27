package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.core.ImageFrameSpec;
import com.cayadev.kulesavasi.game.ImageStore;
import com.cayadev.kulesavasi.net.ImagePayloads;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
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

/** Resim Panosu yapılandırma ekranı: URL veya yerel dosya, 1..8 blok boyut, sığdırma modu, çerçeve ve parlaklık. */
public final class ImageFrameScreen extends Screen {
    private final BlockPos pos;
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

    public ImageFrameScreen(ImagePayloads.Open open) {
        super(Component.translatable("kulesavasi.image.title"));
        this.pos = open.pos();
        this.imageId = open.imageId();
        this.frameW = ImageFrameSpec.clampBlocks(open.width());
        this.frameH = ImageFrameSpec.clampBlocks(open.height());
        this.fitMode = ImageFrameSpec.FitMode.parse(open.fitMode());
        this.border = open.border();
        this.glow = open.glow();
        this.sourceText = open.sourceLabel();
    }

    @Override
    protected void init() {
        int cx = width / 2;
        int y = Math.max(28, height / 2 - 96);

        sourceBox = new EditBox(font, cx - 140, y + 14, 280, 20, Component.translatable("kulesavasi.image.source"));
        sourceBox.setMaxLength(1024);
        sourceBox.setValue(sourceText);
        sourceBox.setHint(Component.translatable("kulesavasi.image.source.hint"));
        addRenderableWidget(sourceBox);

        int row1 = y + 46;
        addRenderableWidget(Button.builder(Component.literal("-"), b -> { frameW = ImageFrameSpec.clampBlocks(frameW - 1); rebuildWidgets(); }).bounds(cx - 140, row1, 24, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("kulesavasi.image.width", frameW), b -> {}).bounds(cx - 114, row1, 86, 20).build()).active = false;
        addRenderableWidget(Button.builder(Component.literal("+"), b -> { frameW = ImageFrameSpec.clampBlocks(frameW + 1); rebuildWidgets(); }).bounds(cx - 26, row1, 24, 20).build());

        addRenderableWidget(Button.builder(Component.literal("-"), b -> { frameH = ImageFrameSpec.clampBlocks(frameH - 1); rebuildWidgets(); }).bounds(cx + 4, row1, 24, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("kulesavasi.image.height", frameH), b -> {}).bounds(cx + 30, row1, 86, 20).build()).active = false;
        addRenderableWidget(Button.builder(Component.literal("+"), b -> { frameH = ImageFrameSpec.clampBlocks(frameH + 1); rebuildWidgets(); }).bounds(cx + 118, row1, 22, 20).build());

        int row2 = y + 74;
        addRenderableWidget(Button.builder(Component.translatable("kulesavasi.image.fit." + fitMode.key()), b -> {
            fitMode = fitMode.next();
            rebuildWidgets();
        }).bounds(cx - 140, row2, 92, 20).build());

        addRenderableWidget(Button.builder(Component.translatable(border ? "kulesavasi.image.border.on" : "kulesavasi.image.border.off"), b -> {
            border = !border;
            rebuildWidgets();
        }).bounds(cx - 44, row2, 90, 20).build());

        addRenderableWidget(Button.builder(Component.translatable(glow ? "kulesavasi.image.glow.on" : "kulesavasi.image.glow.off"), b -> {
            glow = !glow;
            rebuildWidgets();
        }).bounds(cx + 50, row2, 90, 20).build());

        int row3 = y + 106;
        Button applyBtn = Button.builder(Component.translatable("kulesavasi.image.apply"), b -> apply()).bounds(cx - 140, row3, 136, 22).build();
        applyBtn.active = !busy;
        addRenderableWidget(applyBtn);

        addRenderableWidget(Button.builder(Component.translatable("kulesavasi.menu.back"), b -> onClose()).bounds(cx + 4, row3, 136, 22).build());
    }

    private void apply() {
        sourceText = sourceBox.getValue().trim();
        if (sourceText.isEmpty() || sourceText.equals(imageId)) {
            ClientPacketDistributor.sendToServer(new ImagePayloads.Config(pos, imageId, frameW, frameH, fitMode.key(), border, glow, sourceText));
            onClose();
            return;
        }
        busy = true;
        status = Component.translatable("kulesavasi.image.loading").withStyle(ChatFormatting.YELLOW);
        rebuildWidgets();
        String input = sourceText;
        CompletableFuture.runAsync(() -> loadAndUpload(input));
    }

    private void loadAndUpload(String input) {
        try {
            BufferedImage raw;
            if (input.startsWith("http://") || input.startsWith("https://")) {
                if (!ImageFrameSpec.isAllowedUrl(input)) {
                    fail("kulesavasi.image.err.url");
                    return;
                }
                HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NORMAL).build();
                HttpRequest req = HttpRequest.newBuilder(URI.create(input)).timeout(Duration.ofSeconds(12))
                        .header("User-Agent", "KuleSavasi/0.8.0").GET().build();
                HttpResponse<InputStream> resp = client.send(req, HttpResponse.BodyHandlers.ofInputStream());
                if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                    fail("kulesavasi.image.err.fetch");
                    return;
                }
                try (InputStream in = resp.body()) {
                    raw = ImageIO.read(in);
                }
            } else {
                String clean = input.replace("\"", "");
                Path file = Path.of(clean);
                if (!Files.isRegularFile(file)) {
                    fail("kulesavasi.image.err.file");
                    return;
                }
                raw = ImageIO.read(file.toFile());
            }
            if (raw == null || raw.getWidth() <= 0 || raw.getHeight() <= 0) {
                fail("kulesavasi.image.err.format");
                return;
            }
            int[] dim = ImageFrameSpec.scaledDimensions(raw.getWidth(), raw.getHeight());
            BufferedImage scaled = new BufferedImage(dim[0], dim[1], BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = scaled.createGraphics();
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g2.drawImage(raw, 0, 0, dim[0], dim[1], null);
            g2.dispose();
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(scaled, "png", baos);
            byte[] png = baos.toByteArray();
            if (!ImageFrameSpec.isValidSize(png.length)) {
                fail("kulesavasi.image.err.size");
                return;
            }
            String id = ImageStore.sha256(png);
            ClientImageCache.register(id, png);
            minecraft.execute(() -> {
                int chunkSize = ImageFrameSpec.CHUNK_BYTES;
                int total = (png.length + chunkSize - 1) / chunkSize;
                for (int i = 0; i < total; i++) {
                    int from = i * chunkSize;
                    int len = Math.min(chunkSize, png.length - from);
                    byte[] slice = new byte[len];
                    System.arraycopy(png, from, slice, 0, len);
                    ClientPacketDistributor.sendToServer(new ImagePayloads.Upload(id, i, total, slice));
                }
                String label = input.length() > 160 ? input.substring(0, 160) : input;
                ClientPacketDistributor.sendToServer(new ImagePayloads.Config(pos, id, frameW, frameH, fitMode.key(), border, glow, label));
                busy = false;
                onClose();
            });
        } catch (Exception e) {
            fail("kulesavasi.image.err.fetch");
        }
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
        graphics.text(font, Component.translatable("kulesavasi.image.source"), cx - 140, y + 2, 0xFFD0D8E0, true);
        if (!status.getString().isEmpty()) {
            graphics.centeredText(font, status, cx, y + 136, 0xFFFFFFFF);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
