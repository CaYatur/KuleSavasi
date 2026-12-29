package com.cayadev.kulesavasi.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cayadev.kulesavasi.core.show.Awards;
import com.cayadev.kulesavasi.core.show.Beat;
import com.cayadev.kulesavasi.core.show.Clip;
import com.cayadev.kulesavasi.core.show.ShowClock;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Raunt sonu gösterisinin Minecraft'tan bağımsız kısmı. */
class RoundShowTest {
    private final UUID red1 = new UUID(0, 1);
    private final UUID red2 = new UUID(0, 2);
    private final UUID blue1 = new UUID(0, 3);
    private final UUID blue2 = new UUID(0, 4);

    private Match battle() {
        Roster roster = Roster.withDefaults();
        roster.join(red1, "k1", roster.byColor(TeamColor.RED));
        roster.join(red2, "k2", roster.byColor(TeamColor.RED));
        roster.join(blue1, "m1", roster.byColor(TeamColor.BLUE));
        roster.join(blue2, "m2", roster.byColor(TeamColor.BLUE));
        Match match = new Match(ArenaSettings.defaults(2), 0, 0, new MatchOptions(200, 100, 1, 100, 60, 1200, false));
        match.rules().downed = false;
        match.rules().dogTags = false;
        match.rules().killReward = 0;
        match.rules().killRewardBehind = 0;
        match.setArenaReady(true);
        assertEquals(Match.StartProblem.NONE, match.startBuild(roster, List.of(red1, red2, blue1, blue2), false));
        toBattle(match);
        return match;
    }

    private void toBattle(Match match) {
        for (UUID id : List.of(red1, red2, blue1, blue2)) {
            match.setReady(id, true);
        }
        for (int i = 0; i < 400 && match.phase() != Phase.BATTLE; i++) {
            match.tick();
            match.setWallDown(match.phase() == Phase.OPENING);
        }
        assertEquals(Phase.BATTLE, match.phase());
        match.drainEvents();
    }

    @Test
    void saatOnceBombayiSonraSahneyiSayar() {
        ShowClock clock = new ShowClock(3, 2);
        assertEquals(ShowClock.Scene.BOMB, clock.scene());
        for (int i = 0; i < 3; i++) {
            clock.tick();
        }
        assertEquals(ShowClock.Scene.STAGE, clock.scene());
        assertEquals(0, clock.inScene());
        clock.tick();
        clock.tick();
        assertEquals(ShowClock.Scene.OVER, clock.scene());
        clock.tick();
        assertEquals(5, clock.elapsed(), "saat sonda durur");
        ShowClock skipped = new ShowClock(300, 600);
        skipped.skip();
        assertEquals(ShowClock.Scene.STAGE, skipped.scene());
        skipped.skip();
        assertEquals(ShowClock.Scene.OVER, skipped.scene());
        assertEquals(ShowClock.Scene.STAGE, new ShowClock(0, 5).scene(), "bomba kapalıysa sahneyle başlar");
        assertFalse(ShowClock.skips(0, 0));
        assertFalse(ShowClock.skips(3, 4));
        assertTrue(ShowClock.skips(4, 4));
    }

    @Test
    void mvpYalnizBuRaunttaYapilanlaSecilir() {
        Match match = battle();
        PlayerState k1 = match.player(red1);
        PlayerState k2 = match.player(red2);
        assertNull(Awards.mvp(List.of(k1, k2), 0), "kimse bir şey yapmadıysa MVP yok");
        assertTrue(Awards.awards(match).isEmpty());
        k1.count(Stat.KILLS, 2);
        k2.count(Stat.KILLS, 1);
        k2.count(Stat.DAMAGE, 1504);
        Awards.Mvp mvp = Awards.mvp(List.of(k1, k2), 0);
        assertEquals("k2", mvp.chosen().name(), "150 can hasar iki öldürmeyi geçer");
        assertEquals(250, mvp.score());
        assertEquals(List.of(new Awards.Reason(Stat.DAMAGE, 150), new Awards.Reason(Stat.KILLS, 1)), mvp.reasons());
        assertEquals(Stat.DAMAGE, Awards.proud(k2).stat());
        List<Awards.Entry> awards = Awards.awards(match);
        assertEquals(List.of(Awards.Award.KILLER, Awards.Award.DAMAGE), awards.stream().map(Awards.Entry::award).toList());
        assertEquals(2, awards.getFirst().value());
        assertEquals("k1", awards.getFirst().holders().getFirst().name());

        // İkinci rauntta sayım baştan başlar, maçın toplamı durur.
        match.stop();
        assertTrue(match.stoppedByHand());
        assertTrue(match.nextRound());
        toBattle(match);
        assertFalse(match.stoppedByHand());
        assertEquals(2, k1.stat(Stat.KILLS));
        assertEquals(0, k1.roundStat(Stat.KILLS));
        assertNull(Awards.mvp(List.of(k1, k2), 0));
        k1.count(Stat.TRAPS, 1);
        assertEquals("k1", Awards.mvp(List.of(k1, k2), 5).chosen().name());
    }

    @Test
    void esitlikteBirlikteSecilirler() {
        Match match = battle();
        PlayerState k1 = match.player(red1);
        PlayerState k2 = match.player(red2);
        k1.count(Stat.KILLS, 1);
        k2.count(Stat.KILLS, 1);
        for (int pick : new int[] {0, 1, -1, Integer.MIN_VALUE}) {
            Awards.Mvp mvp = Awards.mvp(List.of(k1, k2), pick);
            assertEquals(2, mvp.tied().size());
            assertTrue(mvp.tied().contains(mvp.chosen()));
        }
        assertEquals(2, Awards.awards(match).getFirst().holders().size());
        k1.count(Stat.DEATHS, 1);
        assertEquals(1, Awards.mvp(List.of(k1, k2), 0).tied().size(), "puan eşitse az ölen öne geçer");
    }

    @Test
    void sahneyeKazananlarinCevrimiciOlanlariCikar() {
        Match match = battle();
        match.player(red2).count(Stat.KILLS, 1);
        assertEquals(4, Awards.stars(match, 32).size(), "kazanan yoksa herkes sahneye çıkabilir");
        assertEquals(3, Awards.stars(match, 3).size());
        for (int i = 0; i < 100 && match.phase() != Phase.ENDED; i++) {
            match.fall(blue1, red2, null, false);
            match.fall(blue2, red2, null, false);
            match.respawn(blue1);
            match.respawn(blue2);
            match.tick();
        }
        assertEquals(Phase.ENDED, match.phase());
        assertFalse(match.stoppedByHand());
        assertEquals(List.of("k2", "k1"), Awards.stars(match, 32).stream().map(PlayerState::name).toList(), "en çok iş yapan başta");
        match.setOnline(red1, false);
        assertEquals(List.of("k2"), Awards.stars(match, 32).stream().map(PlayerState::name).toList());
    }

    private static short[] song(int seconds, int bpm) {
        short[] pcm = new short[Clip.RATE * seconds * 2];
        Random random = new Random(3);
        for (int i = 0; i < pcm.length / 2; i++) {
            double t = i / (double) Clip.RATE;
            double beat = t * bpm / 60 % 1;
            double value = Math.sin(2 * Math.PI * 60 * t) * Math.exp(-beat * 8) * 12000 + (random.nextDouble() - .5) * 6000 * Math.exp(-(beat + .5) % 1 * 20)
                    + Math.sin(2 * Math.PI * 440 * t) * 4000;
            pcm[i * 2] = (short) value;
            pcm[i * 2 + 1] = (short) (value * .7);
        }
        return pcm;
    }

    @Test
    void muzikBicimiSesiKorurVeBozugunuGeriCevirir() {
        short[] pcm = song(6, 128);
        int frames = pcm.length / 2;
        assertEquals(128, Beat.find(pcm, frames, 2));
        Clip clip = Clip.write(pcm, frames, 2, 128);
        assertNotNull(clip);
        assertEquals(frames, clip.frames());
        assertEquals(128, clip.bpm());
        short[] out = new short[2048];
        double error = 0;
        double power = 0;
        int read = 0;
        for (int block = 0, count; (count = clip.block(block, out)) > 0; block++) {
            for (int i = 0; i < count * 2; i++) {
                double want = pcm[read++];
                error += (out[i] - want) * (out[i] - want);
                power += want * want;
            }
        }
        assertEquals(pcm.length, read);
        assertTrue(power / error > 300, "ses bozulmamalı: " + power / error);

        byte[] good = clip.bytes();
        assertNotNull(Clip.read(good));
        assertNull(Clip.read(null));
        assertNull(Clip.read(new byte[0]));
        assertNull(Clip.read(Arrays.copyOf(good, good.length - 1)), "eksik veri");
        assertNull(Clip.read(Arrays.copyOf(good, good.length + 1)), "fazla veri");
        for (int at : new int[] {0, 4, 5, 6, 8, 9}) {
            byte[] bad = good.clone();
            bad[at] = 99;
            assertNull(Clip.read(bad), "bozuk başlık " + at);
        }
        assertNull(Clip.write(new short[Clip.RATE * 8], Clip.RATE * 4, 2, 120), "sessiz dosya müzik değildir");
        assertNull(Clip.write(pcm, Clip.RATE, 2, 120), "çok kısa");
        // Rastgele veri ya geri çevrilir ya da hatasız çözülür.
        Random random = new Random(5);
        for (int i = 0; i < 200; i++) {
            byte[] bad = good.clone();
            for (int k = 0; k < 400; k++) {
                bad[random.nextInt(bad.length)] = (byte) random.nextInt();
            }
            Clip read2 = Clip.read(bad);
            for (int block = 0; read2 != null && read2.block(block, out) > 0; block++) {
                assertTrue(block < 1 << 20);
            }
        }
        assertTrue(Clip.write(song(60, 100), Clip.RATE * 60, 2, 100).bytes().length <= Clip.MAX_BYTES);
    }
}
