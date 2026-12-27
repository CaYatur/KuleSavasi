package com.cayadev.kulesavasi.core.trap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TrapStatusTest {
    @Test
    void readyWhenPoweredChargedAndNotWaiting() {
        assertEquals(TrapStatus.State.READY, TrapStatus.of(true, 3, 0, false, 0));
        assertEquals(TrapStatus.State.READY, TrapStatus.of(true, 1, 0, true, 2));
    }

    @Test
    void cooldownWhileWaiting() {
        assertEquals(TrapStatus.State.COOLDOWN, TrapStatus.of(true, 2, 140, false, 0));
        assertEquals(7, TrapStatus.seconds(140));
        assertEquals(1, TrapStatus.seconds(1));
        assertEquals(20, TrapStatus.seconds(400));
        assertEquals(0, TrapStatus.seconds(0));
    }

    @Test
    void emptyWhenNoChargesLeft() {
        assertEquals(TrapStatus.State.EMPTY, TrapStatus.of(true, 0, 0, false, 0));
        // Dolum bittiyse bekleme ya da patlayıcı eksikliği değil, dolum gösterilir.
        assertEquals(TrapStatus.State.EMPTY, TrapStatus.of(true, 0, 100, true, 0));
    }

    @Test
    void missingExplosiveOnlyWhenTrapUsesOne() {
        assertEquals(TrapStatus.State.NO_EXPLOSIVE, TrapStatus.of(true, 2, 0, true, 0));
        assertEquals(TrapStatus.State.READY, TrapStatus.of(true, 2, 0, false, 0));
    }

    @Test
    void generatorOffWinsOverEverything() {
        assertEquals(TrapStatus.State.GENERATOR_OFF, TrapStatus.of(false, 3, 0, false, 0));
        assertEquals(TrapStatus.State.GENERATOR_OFF, TrapStatus.of(false, 0, 50, true, 0));
    }

    @Test
    void negativeChargesAreUnlimited() {
        assertTrue(TrapStatus.unlimited(-1));
        assertFalse(TrapStatus.unlimited(0));
        assertEquals(TrapStatus.State.READY, TrapStatus.of(true, -1, 0, false, 0));
        assertEquals(TrapStatus.State.COOLDOWN, TrapStatus.of(true, -1, 20, false, 0));
    }

    @Test
    void stateKeysAreStable() {
        assertEquals("ready", TrapStatus.State.READY.key());
        assertEquals("cooldown", TrapStatus.State.COOLDOWN.key());
        assertEquals("empty", TrapStatus.State.EMPTY.key());
        assertEquals("no_explosive", TrapStatus.State.NO_EXPLOSIVE.key());
        assertEquals("generator_off", TrapStatus.State.GENERATOR_OFF.key());
    }

    @Test
    void namesAreTrimmedAndCleaned() {
        assertEquals("Kapı Tuzağı", TrapName.clean("  Kapı   Tuzağı  "));
        assertEquals("Kırmızı", TrapName.clean("\u00a7cKır\u00a7lmızı"));
        assertEquals("a b c", TrapName.clean("a\nb\tc"));
        assertNull(TrapName.clean(null));
        assertNull(TrapName.clean("   "));
        assertNull(TrapName.clean("\u00a7a"));
    }

    @Test
    void namesAreCutToThirtyTwoCharacters() {
        String longName = "abcdefghijklmnopqrstuvwxyz0123456789";
        assertEquals(32, TrapName.clean(longName).length());
        assertEquals("abcdefghijklmnopqrstuvwxyz012345", TrapName.clean(longName));
        String emoji = "a".repeat(31) + "\ud83d\ude00";
        assertEquals("a".repeat(31), TrapName.clean(emoji));
    }

    @Test
    void clearWordsRemoveTheName() {
        assertTrue(TrapName.clears(null));
        assertTrue(TrapName.clears(""));
        assertTrue(TrapName.clears("  "));
        assertTrue(TrapName.clears("temizle"));
        assertTrue(TrapName.clears("Clear"));
        assertTrue(TrapName.clears("\"\""));
        assertFalse(TrapName.clears("Temizleyici"));
        assertFalse(TrapName.clears("Kapı"));
        assertEquals("Kapı Önü", TrapName.unquote("\"Kapı Önü\""));
        assertEquals("Kapı", TrapName.unquote(" Kapı "));
    }
}
