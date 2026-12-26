package com.cayadev.kulesavasi.game;

import com.cayadev.kulesavasi.KuleSavasi;
import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Dosya kopyası: arena dünyası, maç durumu ve oyuncu dosyaları olduğu gibi kopyalanır. Geri yüklemek için
 * sunucu kapalıyken dosyalar yerine konur. Oyun içi yedek ve geri yükleme {@link Backups} içindedir.
 */
public final class Backup {
    private static final DateTimeFormatter NAME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    private Backup() {
    }

    public static Path folder(MinecraftServer server) {
        return server.getServerDirectory().resolve("kulesavasi-yedek");
    }

    /** Sunucu iş parçacığında çalışır; bitene kadar oyun bekler, böylece kopya tutarlı olur. */
    public static Path take(MinecraftServer server) throws IOException {
        server.saveEverything(true, true, true);
        GameService.get().save();
        Path world = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        Path target = folder(server).resolve(LocalDateTime.now().format(NAME));
        Path arena = net.minecraft.world.level.dimension.DimensionType.getStorageFolder(KuleSavasi.ARENA, world);
        Path players = server.getWorldPath(LevelResource.PLAYER_DATA_DIR).toAbsolutePath().normalize();
        for (Path source : List.of(arena, world.resolve("kulesavasi"), players)) {
            if (Files.exists(source)) {
                copy(source, target.resolve(world.relativize(source).toString()));
            }
        }
        return target;
    }

    public static List<String> list(MinecraftServer server) throws IOException {
        Path folder = folder(server);
        if (!Files.exists(folder)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(path -> path.getFileName().toString().matches("\\d{4}-.*")).map(path -> path.getFileName().toString()).sorted().toList();
        }
    }

    private static void copy(Path source, Path target) throws IOException {
        Files.walkFileTree(source, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attributes) throws IOException {
                Files.createDirectories(target.resolve(source.relativize(dir).toString()));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
                Files.copy(file, target.resolve(source.relativize(file).toString()));
                return FileVisitResult.CONTINUE;
            }
        });
    }
}
