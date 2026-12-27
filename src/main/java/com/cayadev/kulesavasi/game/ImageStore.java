package com.cayadev.kulesavasi.game;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.ImageFrameSpec;
import com.cayadev.kulesavasi.net.ImagePayloads;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.network.PacketDistributor;

/** Sunucu tarafı Resim Panosu PNG deposu (dünya klasöründe kalıcı, tüm istemcilere parça parça dağıtılır). */
public final class ImageStore {
    private static final int MAX_CACHE = 48;

    private static final class Pending {
        final String imageId;
        final int totalChunks;
        final byte[][] chunks;
        int received;

        Pending(String imageId, int totalChunks) {
            this.imageId = imageId;
            this.totalChunks = totalChunks;
            this.chunks = new byte[totalChunks][];
        }
    }

    private static final Map<String, byte[]> CACHE = new LinkedHashMap<>(32, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, byte[]> eldest) {
            return size() > MAX_CACHE;
        }
    };
    private static final Map<UUID, Pending> UPLOADS = new HashMap<>();

    private ImageStore() {
    }

    public static void clear() {
        CACHE.clear();
        UPLOADS.clear();
    }

    private static Path dir(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("data").resolve("kulesavasi_images");
    }

    public static String sha256(byte[] data) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(data);
            StringBuilder sb = new StringBuilder(64);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public static boolean validId(String id) {
        if (id == null || id.length() != 64) {
            return false;
        }
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            if (!((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f'))) {
                return false;
            }
        }
        return true;
    }

    public static byte[] get(MinecraftServer server, String imageId) {
        if (!validId(imageId)) {
            return null;
        }
        byte[] cached = CACHE.get(imageId);
        if (cached != null) {
            return cached;
        }
        Path file = dir(server).resolve(imageId + ".png");
        if (!Files.isRegularFile(file)) {
            return null;
        }
        try {
            byte[] bytes = Files.readAllBytes(file);
            if (ImageFrameSpec.isValidSize(bytes.length)) {
                CACHE.put(imageId, bytes);
                return bytes;
            }
        } catch (IOException e) {
            KuleSavasi.LOGGER.warn("Resim okunamadı: {}", imageId, e);
        }
        return null;
    }

    public static void receiveChunk(ServerPlayer sender, ImagePayloads.Upload payload) {
        if (!validId(payload.imageId()) || payload.totalChunks() <= 0 || payload.totalChunks() > 100
                || payload.chunkIndex() < 0 || payload.chunkIndex() >= payload.totalChunks()
                || payload.data().length == 0 || payload.data().length > ImageFrameSpec.CHUNK_BYTES + 64) {
            return;
        }
        Pending pending = UPLOADS.get(sender.getUUID());
        if (pending == null || !pending.imageId.equals(payload.imageId()) || pending.totalChunks != payload.totalChunks()) {
            pending = new Pending(payload.imageId(), payload.totalChunks());
            UPLOADS.put(sender.getUUID(), pending);
        }
        if (pending.chunks[payload.chunkIndex()] == null) {
            pending.chunks[payload.chunkIndex()] = payload.data();
            pending.received++;
        }
        if (pending.received < pending.totalChunks) {
            return;
        }
        UPLOADS.remove(sender.getUUID());
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] part : pending.chunks) {
            if (part == null) {
                return;
            }
            out.writeBytes(part);
            if (out.size() > ImageFrameSpec.MAX_BYTES) {
                return;
            }
        }
        byte[] full = out.toByteArray();
        if (!ImageFrameSpec.isValidSize(full.length)) {
            return;
        }
        String computed = sha256(full);
        if (!computed.equals(payload.imageId())) {
            return;
        }
        MinecraftServer server = sender.level().getServer();
        try {
            Path folder = dir(server);
            Files.createDirectories(folder);
            Files.write(folder.resolve(computed + ".png"), full);
        } catch (IOException e) {
            KuleSavasi.LOGGER.error("Resim diske yazılamadı", e);
        }
        CACHE.put(computed, full);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            sendToPlayer(player, computed, full);
        }
    }

    public static void sendToPlayer(ServerPlayer player, String imageId, byte[] data) {
        if (!player.connection.hasChannel(ImagePayloads.Data.TYPE) || data == null || data.length == 0) {
            return;
        }
        int chunkSize = ImageFrameSpec.CHUNK_BYTES;
        int total = (data.length + chunkSize - 1) / chunkSize;
        for (int i = 0; i < total; i++) {
            int from = i * chunkSize;
            int len = Math.min(chunkSize, data.length - from);
            byte[] slice = new byte[len];
            System.arraycopy(data, from, slice, 0, len);
            PacketDistributor.sendToPlayer(player, new ImagePayloads.Data(imageId, i, total, slice));
        }
    }
}
