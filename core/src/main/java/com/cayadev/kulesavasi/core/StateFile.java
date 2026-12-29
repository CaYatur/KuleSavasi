package com.cayadev.kulesavasi.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

/**
 * Durum dosyası. Önce geçici dosyaya yazılır, sonra eskisinin yerine konur. Yarım kalan yazma eski
 * kaydı bozmaz; asıl dosya okunamazsa bir önceki kayıt açılır.
 */
public final class StateFile {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().enableComplexMapKeySerialization().create();

    private final Path file;
    private final Path previous;
    private final Path temporary;

    public StateFile(Path file) {
        this.file = file;
        this.previous = file.resolveSibling(file.getFileName() + ".eski");
        this.temporary = file.resolveSibling(file.getFileName() + ".yeni");
    }

    public static String toJson(GameState state) {
        return GSON.toJson(state);
    }

    public static GameState fromJson(String json) {
        GameState state = GSON.fromJson(OldIds.inState(json), GameState.class);
        if (state == null || state.roster() == null || state.regions() == null) {
            throw new JsonParseException("Durum dosyası eksik");
        }
        if (state.version() > GameState.VERSION) {
            throw new JsonParseException("Durum dosyası daha yeni bir sürümden: " + state.version());
        }
        return state;
    }

    public void write(String json) throws IOException {
        Files.createDirectories(file.getParent());
        try (FileChannel channel = FileChannel.open(temporary, StandardOpenOption.CREATE, StandardOpenOption.WRITE,
                StandardOpenOption.TRUNCATE_EXISTING)) {
            ByteBuffer data = ByteBuffer.wrap(json.getBytes(StandardCharsets.UTF_8));
            while (data.hasRemaining()) {
                channel.write(data);
            }
            channel.force(true);
        }
        if (Files.exists(file)) {
            Files.copy(file, previous, StandardCopyOption.REPLACE_EXISTING);
        }
        try {
            Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /** Hiç kayıt yoksa yeni durum döner. İki kayıt da okunamıyorsa hata verir, üstüne yazılmaz. */
    public GameState read() throws IOException {
        IOException failure = null;
        for (Path candidate : new Path[] {file, previous}) {
            if (!Files.exists(candidate)) {
                continue;
            }
            try {
                return fromJson(Files.readString(candidate));
            } catch (JsonParseException | IOException e) {
                IOException wrapped = new IOException("Okunamadı: " + candidate, e);
                if (failure != null) {
                    wrapped.addSuppressed(failure);
                }
                failure = wrapped;
            }
        }
        if (failure != null) {
            throw failure;
        }
        return new GameState();
    }
}
