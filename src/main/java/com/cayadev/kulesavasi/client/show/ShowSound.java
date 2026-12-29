package com.cayadev.kulesavasi.client.show;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.show.Clip;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.CompletableFuture;
import javax.sound.sampled.AudioFormat;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.ConstantFloat;

/** Gösterinin sesleri ve sahne müziği. Dinleyenin yerinden bağımsız çalar; sesi yavaşça açılıp kısılabilir. */
final class ShowSound extends AbstractTickableSoundInstance {
    private final Clip clip;
    private final boolean loop;
    private float level;
    private float target;
    private float step = 1;

    private ShowSound(String name, Clip clip, SoundSource source, float volume, boolean loop) {
        super(SoundEvent.createVariableRangeEvent(KuleSavasi.id("gosteri/" + name)), source, RandomSource.create());
        this.clip = clip;
        this.loop = loop;
        this.level = volume;
        this.target = volume;
        this.volume = volume;
        this.relative = true;
        this.attenuation = SoundInstance.Attenuation.NONE;
    }

    /** Modla gelen ses. */
    static ShowSound of(String name, SoundSource source, float volume, boolean loop) {
        return new ShowSound(name, null, source, volume, loop);
    }

    /** Bir oyuncunun yüklediği müzik. */
    static ShowSound of(Clip clip, float volume) {
        return new ShowSound("kendi", clip, SoundSource.RECORDS, volume, true);
    }

    /** Verilen sürede bu sese gelir; 0 ise sonunda susar. */
    void fade(float to, int ticks) {
        target = to;
        step = Math.max(.001F, Math.abs(to - level) / Math.max(1, ticks));
    }

    @Override
    public void tick() {
        level += Math.clamp(target - level, -step, step);
        volume = level;
        if (level <= 0 && target <= 0) {
            stop();
        }
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    /** Sesler sounds.json yerine doğrudan dosyasından okunur. */
    @Override
    public WeighedSoundEvents getOrResolve(SoundManager manager) {
        if (soundEvent == null) {
            sound = new Sound(identifier, ConstantFloat.of(1), ConstantFloat.of(1), 1, Sound.Type.FILE, true, false, 16);
            soundEvent = new WeighedSoundEvents(identifier, "subtitles.kulesavasi." + identifier.getPath().replace('/', '.'));
            soundEvent.addSound(sound);
        }
        return soundEvent;
    }

    @Override
    public CompletableFuture<AudioStream> getStream(SoundBufferLibrary buffers, Sound file, boolean looping) {
        return clip == null ? buffers.getStream(file.getPath(), loop) : CompletableFuture.completedFuture(new ClipStream(clip));
    }

    /** Yüklenen müziği çözerek verir ve sonuna gelince başa döner. */
    static final class ClipStream implements AudioStream {
        private final Clip clip;
        private final short[] block;
        private int next;

        ClipStream(Clip clip) {
            this.clip = clip;
            this.block = new short[4096];
        }

        @Override
        public AudioFormat getFormat() {
            return new AudioFormat(Clip.RATE, 16, clip.channels(), true, false);
        }

        @Override
        public ByteBuffer read(int size) {
            int bytes = Clip.BLOCK * clip.channels() * 2;
            ByteBuffer out = ByteBuffer.allocateDirect(Math.max(1, size / bytes) * bytes).order(ByteOrder.LITTLE_ENDIAN);
            while (out.remaining() >= bytes) {
                int count = clip.block(next++, block);
                if (count == 0) {
                    next = 0;
                    continue;
                }
                for (int i = 0; i < count * clip.channels(); i++) {
                    out.putShort(block[i]);
                }
            }
            return out.flip();
        }

        @Override
        public void close() {
        }
    }
}
