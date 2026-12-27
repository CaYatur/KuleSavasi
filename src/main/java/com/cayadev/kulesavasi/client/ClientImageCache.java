package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.net.ImagePayloads;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** İstemci tarafı tam renkli RGBA DynamicTexture önbelleği. */
public final class ClientImageCache {
    public record Entry(Identifier texture, int width, int height) {
    }

    private static final class Pending {
        final int total;
        final byte[][] chunks;
        int got;

        Pending(int total) {
            this.total = total;
            this.chunks = new byte[total][];
        }
    }

    private static final Map<String, Entry> READY = new HashMap<>();
    private static final Map<String, Pending> INCOMING = new HashMap<>();
    private static final Set<String> REQUESTED = new HashSet<>();

    private ClientImageCache() {
    }

    public static Entry getOrRequest(String imageId) {
        if (imageId == null || imageId.isEmpty()) {
            return null;
        }
        Entry entry = READY.get(imageId);
        if (entry != null) {
            return entry;
        }
        if (REQUESTED.add(imageId)) {
            ClientPacketDistributor.sendToServer(new ImagePayloads.Request(imageId));
        }
        return null;
    }

    public static boolean isLoading(String imageId) {
        return imageId != null && !imageId.isEmpty() && !READY.containsKey(imageId);
    }

    public static void receiveChunk(ImagePayloads.Data payload) {
        if (payload.totalChunks() <= 0 || payload.chunkIndex() < 0 || payload.chunkIndex() >= payload.totalChunks()) {
            return;
        }
        Pending pending = INCOMING.computeIfAbsent(payload.imageId(), k -> new Pending(payload.totalChunks()));
        if (pending.chunks[payload.chunkIndex()] == null) {
            pending.chunks[payload.chunkIndex()] = payload.data();
            pending.got++;
        }
        if (pending.got < pending.total) {
            return;
        }
        INCOMING.remove(payload.imageId());
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] c : pending.chunks) {
            if (c == null) {
                return;
            }
            out.writeBytes(c);
        }
        register(payload.imageId(), out.toByteArray());
    }

    public static void register(String imageId, byte[] pngBytes) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            try {
                NativeImage img = NativeImage.read(new ByteArrayInputStream(pngBytes));
                int w = img.getWidth();
                int h = img.getHeight();
                Identifier id = KuleSavasi.id("dynamic/frame_" + imageId.substring(0, Math.min(16, imageId.length())));
                DynamicTexture tex = new DynamicTexture(() -> "kulesavasi_frame_" + imageId, img);
                mc.getTextureManager().register(id, tex);
                READY.put(imageId, new Entry(id, w, h));
                REQUESTED.remove(imageId);
            } catch (Exception e) {
                KuleSavasi.LOGGER.warn("Resim dokusu yüklenemedi: {}", imageId, e);
            }
        });
    }

    public static void clear() {
        READY.clear();
        INCOMING.clear();
        REQUESTED.clear();
    }
}
