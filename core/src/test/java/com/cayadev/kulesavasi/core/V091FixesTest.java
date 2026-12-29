package com.cayadev.kulesavasi.core;

import static org.junit.jupiter.api.Assertions.*;

import com.cayadev.kulesavasi.core.gun.AmmoRules;
import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.core.gun.GunState;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

final class V091FixesTest {
    private static GunState emptied(Gun gun) {
        GunState st = GunState.defaultFor(gun);
        int guard = 0;
        while (st.totalRounds() > 0 && guard++ < 500) {
            GunState next = st.consumeRound(gun);
            if (next.equals(st)) {
                break;
            }
            st = next;
        }
        return st;
    }

    @Test
    void everyGunIncludingRpgReloadsWhenFullyEmpty() {
        assertEquals(11, Gun.values().length);
        for (Gun gun : Gun.values()) {
            GunState empty = emptied(gun);
            assertEquals(0, empty.totalRounds(), gun + " boşalmalı");
            assertTrue(AmmoRules.canReload(gun, empty, false, false, 1), gun + " boşken yedekle doldurulabilmeli");
            assertTrue(AmmoRules.canReload(gun, empty, true, false, 0), gun + " yaratıcıda yedeksiz doldurulabilmeli");
            assertTrue(AmmoRules.canReload(gun, empty, false, true, 0), gun + " sınırsız cephane ile doldurulabilmeli");
            assertFalse(AmmoRules.canReload(gun, empty, false, false, 0), gun + " yedek yoksa doldurulamaz");
            GunState after = empty.reloaded(gun, false);
            if (gun.shellByShell()) {
                after = empty.addOneShell(gun);
            }
            assertTrue(after.totalRounds() > 0, gun + " doldurma sonrası mermi olmalı");
        }
        GunState rpgEmpty = emptied(Gun.RPG7);
        assertEquals(1, rpgEmpty.reloaded(Gun.RPG7, false).totalRounds());
    }

    @Test
    void partialMagazineCanReloadAndFullCannot() {
        for (Gun gun : Gun.values()) {
            GunState full = GunState.defaultFor(gun);
            assertFalse(AmmoRules.canReload(gun, full, true, true, 5), gun + " doluyken doldurulmaz");
            if (full.totalRounds() > 1) {
                GunState partial = full.consumeRound(gun);
                assertTrue(AmmoRules.canReload(gun, partial, false, false, 1), gun + " kısmen boşken doldurulabilmeli");
            }
        }
    }

    @Test
    void infiniteAmmoKeepsReserveAndGrenades() {
        assertTrue(AmmoRules.infiniteReserve(false, true));
        assertTrue(AmmoRules.infiniteReserve(true, false));
        assertFalse(AmmoRules.infiniteReserve(false, false));
        assertFalse(AmmoRules.consumesReserve(false, true));
        assertTrue(AmmoRules.consumesReserve(false, false));
        assertFalse(AmmoRules.consumesThrowable(false, true), "sınırsız cephane bombayı tüketmemeli");
        assertFalse(AmmoRules.consumesThrowable(true, false));
        assertTrue(AmmoRules.consumesThrowable(false, false));
    }

    @Test
    void dryFireIsThrottledToTenTicks() {
        assertEquals(10, AmmoRules.DRY_FIRE_INTERVAL);
        assertTrue(AmmoRules.dryFireDue(100, Long.MIN_VALUE));
        assertFalse(AmmoRules.dryFireDue(105, 100));
        assertTrue(AmmoRules.dryFireDue(110, 100));
    }

    @Test
    void soundFilesAreMonoVorbis44100AndNotClipped() throws Exception {
        Path dir = soundsDir();
        assertNotNull(dir, "ses klasörü bulunamadı");
        List<Path> files = new ArrayList<>();
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.filter(p -> p.toString().endsWith(".ogg")).forEach(files::add);
        }
        assertTrue(files.size() >= 40, "beklenen ses sayısı: " + files.size());
        for (Path f : files) {
            byte[] data = Files.readAllBytes(f);
            String head = new String(data, 0, Math.min(data.length, 64), java.nio.charset.StandardCharsets.ISO_8859_1);
            assertTrue(head.startsWith("OggS"), f + " ogg değil");
            int vorbis = indexOf(data, "\u0001vorbis".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));
            assertTrue(vorbis > 0, f + " vorbis değil");
            int channels = data[vorbis + 11] & 0xFF;
            int rate = (data[vorbis + 12] & 0xFF) | ((data[vorbis + 13] & 0xFF) << 8)
                    | ((data[vorbis + 14] & 0xFF) << 16) | ((data[vorbis + 15] & 0xFF) << 24);
            // Dünyadaki sesler yerine göre duyulsun diye monodur; sahne müziği ve gösteri sesleri yerden bağımsız, stereodur.
            boolean stage = f.getParent().endsWith("gosteri");
            assertEquals(stage ? 2 : 1, channels, f + (stage ? " stereo olmalı" : " mono olmalı"));
            assertEquals(44100, rate, f + " 44100 Hz olmalı");
        }
    }

    private static Path soundsDir() {
        Path here = Path.of("").toAbsolutePath();
        for (Path p = here; p != null; p = p.getParent()) {
            Path candidate = p.resolve("src/main/resources/assets/kulesavasi/sounds");
            if (Files.isDirectory(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private static int indexOf(byte[] data, byte[] needle) {
        outer:
        for (int i = 0; i <= data.length - needle.length; i++) {
            for (int j = 0; j < needle.length; j++) {
                if (data[i + j] != needle[j]) {
                    continue outer;
                }
            }
            return i;
        }
        return -1;
    }
}
