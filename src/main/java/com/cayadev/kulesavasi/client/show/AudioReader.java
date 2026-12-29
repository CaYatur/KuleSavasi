package com.cayadev.kulesavasi.client.show;

import com.cayadev.kulesavasi.core.show.Beat;
import com.cayadev.kulesavasi.core.show.Clip;
import java.io.IOException;
import java.util.Arrays;

/**
 * Oyuncunun kendi bilgisayarında seçtiği ses dosyasını okur. Türü adından değil içeriğinden anlaşılır. Bozuk dosya oyunu
 * düşürmez, "okunamadı" olur. Sunucuya hiçbir zaman dosyanın kendisi değil, buradan çıkan {@link Clip} gider.
 */
public final class AudioReader {
    public static final int MAX_FILE = 40 << 20;
    /** Okunan en uzun parça; uzun kayıtların gerisi alınmaz. */
    private static final int MAX_SECONDS = 480;

    /** OGG'yi oyunun kendi çözücüsü okur. */
    public interface Ogg {
        void read(byte[] file, Track into) throws IOException;
    }

    /** Çözülmüş ses, 16 bit, kanallar iç içe. */
    public static final class Track {
        private short[] pcm = new short[1 << 16];
        private int length;
        private int channels;
        private int rate;

        /** @return tür desteklenmiyorsa false */
        public boolean format(int newChannels, int newRate) {
            if (newChannels < 1 || newChannels > 8 || newRate < 8000 || newRate > 192000) {
                return false;
            }
            channels = newChannels;
            rate = newRate;
            return true;
        }

        /** @return yer dolduysa false */
        public boolean add(short sample) {
            if (length >= (long) rate * channels * MAX_SECONDS) {
                return false;
            }
            if (length == pcm.length) {
                pcm = Arrays.copyOf(pcm, (int) Math.min((long) rate * channels * MAX_SECONDS, pcm.length * 2L));
            }
            pcm[length++] = sample;
            return true;
        }

        public boolean add(float sample) {
            return add((short) Math.clamp(Math.round(sample * 32767), Short.MIN_VALUE, Short.MAX_VALUE));
        }

        public int frames() {
            return length / Math.max(1, channels);
        }

        public double seconds() {
            return frames() / (double) Math.max(1, rate);
        }

        /** Dalga resmi: her sütun için en yüksek ses, 0 ile 1 arası. */
        public float[] peaks(int columns) {
            float[] result = new float[columns];
            for (int i = 0; i < columns; i++) {
                int from = (int) ((long) frames() * i / columns);
                int to = Math.max(from + 1, (int) ((long) frames() * (i + 1) / columns));
                int step = Math.max(1, (to - from) / 400);
                int most = 0;
                for (int f = from; f < to && f < frames(); f += step) {
                    most = Math.max(most, Math.abs((int) pcm[f * channels]));
                }
                result[i] = most / 32768F;
            }
            return result;
        }

        /** Seçilen yerden başlayan bölümü gösterinin biçimine çevirir; sessizse null. */
        public Clip clip(double start) {
            int from = (int) Math.clamp(start * rate, 0, Math.max(0, frames() - rate * Clip.MIN_SECONDS));
            int source = Math.min(frames() - from, rate * Clip.MAX_SECONDS);
            int frames = (int) Math.min((long) source * Clip.RATE / rate, (long) Clip.RATE * Clip.MAX_SECONDS);
            int out = Math.min(2, channels);
            if (frames < Clip.RATE * Clip.MIN_SECONDS) {
                return null;
            }
            float[] mixed = new float[frames * out];
            double step = rate / (double) Clip.RATE;
            // Yüksek hızlı kayıtta duyulmayan tizler kısılmadan önce süzülür ki parazit yapmasın.
            double cut = Math.min(1, 1 / step) * .94;
            int reach = (int) Math.ceil(10 / cut);
            double power = 0;
            float peak = 1;
            for (int i = 0; i < frames; i++) {
                double at = i * step;
                int middle = (int) at;
                double weight = 0;
                double left = 0;
                double right = 0;
                for (int k = middle - reach + 1; k <= middle + reach; k++) {
                    double gap = at - k;
                    double x = Math.PI * gap * cut;
                    double window = .5 + .5 * Math.cos(Math.PI * gap / (reach + 1));
                    double w = (Math.abs(x) < 1e-6 ? 1 : Math.sin(x) / x) * window;
                    int frame = from + k;
                    if (frame < 0 || frame >= frames()) {
                        continue;
                    }
                    weight += w;
                    left += w * pcm[frame * channels];
                    if (out == 2) {
                        right += w * pcm[frame * channels + 1];
                    }
                }
                mixed[i * out] = (float) (left / weight);
                peak = Math.max(peak, Math.abs(mixed[i * out]));
                power += mixed[i * out] * (double) mixed[i * out];
                if (out == 2) {
                    mixed[i * 2 + 1] = (float) (right / weight);
                    peak = Math.max(peak, Math.abs(mixed[i * 2 + 1]));
                }
            }
            double loud = Math.sqrt(power / frames);
            if (loud < 30) {
                return null;
            }
            // Bütün müzikler yakın yükseklikte çalsın; tepeler kesilmez.
            double gain = Math.min(8200 / loud, 30000 / peak);
            short[] ready = new short[frames * out];
            for (int i = 0; i < frames; i++) {
                double fade = Math.min(1, i / (Clip.RATE * .01)) * Math.min(1, (frames - i) / (Clip.RATE * .8));
                for (int c = 0; c < out; c++) {
                    ready[i * out + c] = (short) Math.clamp(Math.round(mixed[i * out + c] * gain * fade), Short.MIN_VALUE, Short.MAX_VALUE);
                }
            }
            return Clip.write(ready, frames, out, Beat.find(ready, frames, out));
        }
    }

    private AudioReader() {
    }

    /** @return tanınmayan, bozuk veya çok kısa dosyada null */
    public static Track read(byte[] file, Ogg ogg) {
        Track track = new Track();
        try {
            if (file.length < 64 || file.length > MAX_FILE) {
                return null;
            }
            if (is(file, 0, "OggS")) {
                ogg.read(file, track);
            } else if (is(file, 0, "RIFF") && is(file, 8, "WAVE")) {
                wav(file, track);
            } else {
                mp3(file, track);
            }
        } catch (IOException | RuntimeException e) {
            return null;
        }
        return track.channels == 0 || track.seconds() < Clip.MIN_SECONDS ? null : track;
    }

    private static boolean is(byte[] file, int at, String text) {
        for (int i = 0; i < text.length(); i++) {
            if (file[at + i] != text.charAt(i)) {
                return false;
            }
        }
        return true;
    }

    private static int number(byte[] file, int at, int bytes) {
        int value = 0;
        for (int i = 0; i < bytes; i++) {
            value |= (file[at + i] & 255) << i * 8;
        }
        return value;
    }

    private static void wav(byte[] file, Track track) {
        int kind = 0;
        int bits = 0;
        for (int at = 12; at + 8 <= file.length; ) {
            int size = number(file, at + 4, 4);
            int body = at + 8;
            int end = size < 0 || size > file.length - body ? file.length : body + size;
            if (is(file, at, "fmt ") && end - body >= 16) {
                kind = number(file, body, 2);
                bits = number(file, body + 14, 2);
                if (kind == 0xFFFE && end - body >= 26) {
                    kind = number(file, body + 24, 2);
                }
                if (!track.format(number(file, body + 2, 2), number(file, body + 4, 4))) {
                    return;
                }
            } else if (is(file, at, "data") && track.channels > 0) {
                samples(file, body, end, kind, bits, track);
                return;
            }
            at = end + (size & 1);
        }
    }

    private static void samples(byte[] file, int from, int end, int kind, int bits, Track track) {
        int bytes = bits / 8;
        if (kind == 3 && bits != 32 || kind != 1 && kind != 3 || bytes < 1 || bytes > 4) {
            track.channels = 0;
            return;
        }
        for (int at = from; at + bytes <= end; at += bytes) {
            int raw = number(file, at, bytes);
            boolean room = kind == 3 ? track.add(Float.intBitsToFloat(raw)) : track.add(bytes == 1 ? (short) ((raw - 128) << 8) : (short) (raw >> bits - 16));
            if (!room) {
                return;
            }
        }
    }

    private static void mp3(byte[] file, Track track) {
        Mp3 reader = new Mp3(file);
        short[] frame = new short[Mp3.MAX_SAMPLES * 2];
        int broken = 0;
        while (true) {
            int count;
            try {
                count = reader.next(frame);
            } catch (IndexOutOfBoundsException e) {
                count = 0;
            }
            if (count < 0) {
                return;
            }
            if (count == 0) {
                if (++broken > 500 && track.length == 0) {
                    return;
                }
                continue;
            }
            if (track.channels == 0 && !track.format(reader.channels(), reader.rate())) {
                return;
            }
            if (reader.channels() != track.channels || reader.rate() != track.rate) {
                continue;
            }
            for (int i = 0; i < count * track.channels; i++) {
                if (!track.add(frame[i])) {
                    return;
                }
            }
        }
    }
}
