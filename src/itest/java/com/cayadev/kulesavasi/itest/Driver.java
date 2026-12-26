package com.cayadev.kulesavasi.itest;

import com.cayadev.kulesavasi.KuleSavasi;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Denemeyi ayrı bir iş parçacığında sırayla yürütür, oyuna dokunan her şeyi sunucuda çalıştırır. */
final class Driver {
    interface Script {
        void run(Driver driver) throws Exception;
    }

    final MinecraftServer server;
    private final List<String> failures = new ArrayList<>();
    private int checks;
    private volatile long ticks;
    private long tickStart;
    volatile long slowest;
    volatile long spent;

    Driver(MinecraftServer server) {
        this.server = server;
    }

    @SubscribeEvent
    public void before(ServerTickEvent.Pre event) {
        tickStart = System.nanoTime();
    }

    @SubscribeEvent
    public void after(ServerTickEvent.Post event) {
        long time = System.nanoTime() - tickStart;
        slowest = Math.max(slowest, time);
        spent += time;
        ticks++;
    }

    void start(Script script) {
        Thread thread = new Thread(() -> {
            try {
                script.run(this);
            } catch (Throwable t) {
                KuleSavasi.LOGGER.error("DENEME yarıda kaldı", t);
                failures.add("yarıda kaldı: " + t);
            }
            finish(false);
        }, "deneme");
        thread.setDaemon(true);
        thread.start();
    }

    /** @param crash sunucu düzgün kapanmadan, çökmüş gibi mi bitsin */
    void finish(boolean crash) {
        String result = (failures.isEmpty() ? "TAMAM " : "HATA ") + (checks - failures.size()) + "/" + checks + "\n" + String.join("\n", failures);
        KuleSavasi.LOGGER.info("DENEME sonucu: {}", result);
        try {
            Files.writeString(Path.of("sonuc.txt"), result);
        } catch (IOException e) {
            KuleSavasi.LOGGER.error("DENEME sonucu yazılamadı", e);
        }
        if (crash) {
            Runtime.getRuntime().halt(0);
        }
        server.halt(false);
    }

    <T> T get(Supplier<T> work) {
        CompletableFuture<T> future = new CompletableFuture<>();
        server.execute(() -> {
            try {
                future.complete(work.get());
            } catch (Throwable t) {
                future.completeExceptionally(t);
            }
        });
        try {
            return future.get(60, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    void run(Runnable work) {
        get(() -> {
            work.run();
            return null;
        });
    }

    void console(String command) {
        run(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command));
    }

    void ticks(int count) throws InterruptedException {
        long target = ticks + count;
        while (ticks < target) {
            Thread.sleep(2);
        }
    }

    void waitFor(String what, int maxTicks, BooleanSupplier condition) throws InterruptedException {
        for (int i = 0; i < maxTicks; i += 5) {
            if (get(condition::getAsBoolean)) {
                return;
            }
            ticks(5);
        }
        throw new IllegalStateException("beklenen olmadı: " + what);
    }

    void check(String what, boolean ok) {
        checks++;
        if (ok) {
            KuleSavasi.LOGGER.info("DENEME geçti: {}", what);
        } else {
            KuleSavasi.LOGGER.error("DENEME KALDI: {}", what);
            failures.add(what);
        }
    }

    void check(String what, BooleanSupplier condition) {
        check(what, get(condition::getAsBoolean));
    }

    void note(String text) {
        KuleSavasi.LOGGER.info("DENEME ölçüm: {}", text);
    }
}
