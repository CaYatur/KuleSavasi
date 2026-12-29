package com.cayadev.kulesavasi.client.show;

import java.util.Arrays;

/**
 * MP3 (MPEG 1/2/2.5, 3. katman) çözücüsü. lieff/minimp3 projesinin (CC0, kamu malı: https://github.com/lieff/minimp3) Java'ya
 * çevrilmiş hâlidir. Yalnız oyuncunun kendi bilgisayarında, kendi seçtiği dosyayı çözmekte kullanılır.
 */
public final class Mp3 {
    /** Bir çerçevenin en çok verdiği örnek, kanal başına. */
    public static final int MAX_SAMPLES = 1152;
    private static final int MAX_RESERVOIR = 511;
    private static final int SHORT = 2;
    private static final int STOP = 3;

    private static final class Bits {
        byte[] buf;
        int start;
        int pos;
        int limit;

        void init(byte[] data, int from, int bytes) {
            buf = data;
            start = from;
            pos = 0;
            limit = bytes * 8;
        }

        int at(int index) {
            return index >= 0 && index * 8 < limit ? buf[start + index] & 255 : 0;
        }

        int get(int n) {
            int value = 0;
            int from = pos;
            pos += n;
            if (pos > limit) {
                return 0;
            }
            for (int i = 0; i < n; i++, from++) {
                value = value << 1 | at(from >> 3) >> 7 - (from & 7) & 1;
            }
            return value;
        }
    }

    private static final class Granule {
        int[] sfb;
        int part23;
        int bigValues;
        int compress;
        int gain;
        int blockType;
        boolean mixed;
        int longBands;
        int shortBands;
        final int[] table = new int[3];
        final int[] region = new int[3];
        final int[] subGain = new int[3];
        boolean preflag;
        int scale;
        int count1;
        int scfsi;
    }

    private final byte[] mp3;
    private int at;
    private final int end;
    private int channels;
    private int rate;
    private byte[] header;
    private final float[] overlap = new float[2 * 9 * 32];
    private final float[] qmf = new float[15 * 64];
    private final byte[] reserve = new byte[MAX_RESERVOIR];
    private int reserved;
    private final Bits main = new Bits();
    private final Granule[] granules = {new Granule(), new Granule(), new Granule(), new Granule()};
    private final int[][] ist = new int[2][39];
    private final float[] freq = new float[2 * 576];
    private final float[] lines = new float[33 * 64];
    private final float[] scf = new float[40];

    /** ID3 etiketleri atlanır. */
    public Mp3(byte[] data) {
        mp3 = data;
        int from = 0;
        while (data.length - from > 10 && data[from] == 'I' && data[from + 1] == 'D' && data[from + 2] == '3') {
            from += 10 + ((data[from + 6] & 127) << 21 | (data[from + 7] & 127) << 14 | (data[from + 8] & 127) << 7 | data[from + 9] & 127);
        }
        at = Math.min(from, data.length);
        int last = data.length;
        if (last - at > 128 && data[last - 128] == 'T' && data[last - 127] == 'A' && data[last - 126] == 'G') {
            last -= 128;
        }
        end = last;
    }

    public int channels() {
        return channels;
    }

    public int rate() {
        return rate;
    }

    // --- Çerçeve başlığı

    private int h(int from, int index) {
        return mp3[from + index] & 255;
    }

    private boolean valid(int f) {
        return f + 4 <= end && h(f, 0) == 255 && ((h(f, 1) & 0xF0) == 0xF0 || (h(f, 1) & 0xFE) == 0xE2) && (h(f, 1) >> 1 & 3) == 1
                && h(f, 2) >> 4 != 15 && h(f, 2) >> 4 != 0 && (h(f, 2) >> 2 & 3) != 3;
    }

    private boolean same(int one, int other) {
        return valid(other) && ((h(one, 1) ^ h(other, 1)) & 0xFE) == 0 && ((h(one, 2) ^ h(other, 2)) & 0x0C) == 0;
    }

    private boolean mpeg1(int f) {
        return (h(f, 1) & 8) != 0;
    }

    private int hz(int f) {
        return HZ[h(f, 2) >> 2 & 3] >> (mpeg1(f) ? 0 : 1) >> ((h(f, 1) & 16) != 0 ? 0 : 1);
    }

    private int size(int f) {
        int kbps = 2 * RATES[mpeg1(f) ? 1 : 0][h(f, 2) >> 4];
        return (mpeg1(f) ? 1152 : 576) * kbps * 125 / hz(f) + (h(f, 2) >> 1 & 1);
    }

    /** Sıradaki çerçevenin yeri; yoksa -1. Arka arkaya uyan başlık aranır ki rastgele veri çerçeve sanılmasın. */
    private int find() {
        for (int f = at; f + 4 <= end; f++) {
            if (!valid(f)) {
                continue;
            }
            int next = f;
            int good = 0;
            for (; good < 4; good++) {
                next += size(next);
                if (next + 4 > end) {
                    break;
                }
                if (!same(f, next)) {
                    good = -1;
                    break;
                }
            }
            if (good > 0 || good == 0 && header != null && f == at) {
                return f;
            }
        }
        return -1;
    }

    /**
     * Sıradaki çerçeveyi çözer.
     *
     * @param pcm kanallar iç içe, en az 2304 yer
     * @return kanal başına örnek sayısı; bozuk çerçevede 0, dosya bitince -1
     */
    public int next(short[] pcm) {
        int f = header != null && valid(at) && at + size(at) <= end ? at : find();
        if (f < 0 || f + size(f) > end) {
            return -1;
        }
        int bytes = size(f);
        at = f + bytes;
        header = Arrays.copyOfRange(mp3, f, f + 4);
        channels = (h(f, 3) & 0xC0) == 0xC0 ? 1 : 2;
        rate = hz(f);
        boolean first = mpeg1(f);
        Bits frame = new Bits();
        frame.init(mp3, f + 4, bytes - 4);
        if ((h(f, 1) & 1) == 0) {
            frame.get(16);
        }
        int begin = sideInfo(frame, first);
        if (begin < 0 || frame.pos > frame.limit) {
            reserved = 0;
            return 0;
        }
        boolean whole = restore(frame, begin);
        int count = first ? 2 : 1;
        if (whole) {
            for (int g = 0; g < count; g++) {
                Arrays.fill(freq, 0);
                decode(g * channels, first);
                synthesize(pcm, g * 576 * channels);
            }
        }
        save();
        return whole ? 576 * count : 0;
    }

    private int sideInfo(Bits bits, boolean first) {
        int mode = (header[1] >> 3 & 1) + (header[1] >> 4 & 1);
        int index = (header[2] >> 2 & 3) + mode * 3;
        index -= index != 0 ? 1 : 0;
        int count = channels;
        int scfsi = 0;
        int begin;
        if (first) {
            count *= 2;
            begin = bits.get(9);
            scfsi = bits.get(7 + count);
        } else {
            begin = bits.get(8 + count) >> count;
        }
        int sum = 0;
        for (int i = 0; i < count; i++) {
            Granule g = granules[i];
            if (channels == 1) {
                scfsi <<= 4;
            }
            g.part23 = bits.get(12);
            sum += g.part23;
            g.bigValues = bits.get(9);
            if (g.bigValues > 288) {
                return -1;
            }
            g.gain = bits.get(8);
            g.compress = bits.get(first ? 4 : 9);
            g.sfb = LONG_BANDS[index];
            g.longBands = 22;
            g.shortBands = 0;
            Arrays.fill(g.subGain, 0);
            int tables;
            if (bits.get(1) != 0) {
                g.blockType = bits.get(2);
                if (g.blockType == 0) {
                    return -1;
                }
                g.mixed = bits.get(1) != 0;
                g.region[0] = 7;
                g.region[1] = 255;
                g.region[2] = 0;
                if (g.blockType == SHORT) {
                    scfsi &= 0x0F0F;
                    if (!g.mixed) {
                        g.region[0] = 8;
                        g.sfb = SHORT_BANDS[index];
                        g.longBands = 0;
                        g.shortBands = 39;
                    } else {
                        g.sfb = MIXED_BANDS[index];
                        g.longBands = first ? 8 : 6;
                        g.shortBands = 30;
                    }
                }
                tables = bits.get(10) << 5;
                for (int k = 0; k < 3; k++) {
                    g.subGain[k] = bits.get(3);
                }
            } else {
                g.blockType = 0;
                g.mixed = false;
                tables = bits.get(15);
                g.region[0] = bits.get(4);
                g.region[1] = bits.get(3);
                g.region[2] = 255;
            }
            g.table[0] = tables >> 10;
            g.table[1] = tables >> 5 & 31;
            g.table[2] = tables & 31;
            g.preflag = first ? bits.get(1) != 0 : g.compress >= 500;
            g.scale = bits.get(1);
            g.count1 = bits.get(1);
            g.scfsi = scfsi >> 12 & 15;
            scfsi <<= 4;
        }
        return sum + bits.pos > bits.limit + begin * 8 ? -1 : begin;
    }

    private boolean restore(Bits frame, int begin) {
        int bytes = (frame.limit - frame.pos) / 8;
        int have = Math.min(reserved, begin);
        byte[] data = new byte[have + bytes];
        System.arraycopy(reserve, Math.max(0, reserved - begin), data, 0, have);
        System.arraycopy(frame.buf, frame.start + frame.pos / 8, data, have, bytes);
        main.init(data, 0, data.length);
        return reserved >= begin;
    }

    private void save() {
        int pos = (main.pos + 7) / 8;
        int left = main.limit / 8 - pos;
        if (left > MAX_RESERVOIR) {
            pos += left - MAX_RESERVOIR;
            left = MAX_RESERVOIR;
        }
        if (left > 0) {
            System.arraycopy(main.buf, pos, reserve, 0, left);
        }
        reserved = Math.max(0, left);
    }

    // --- 3. katman

    private void decode(int from, boolean first) {
        boolean intensity = (header[3] & 0x10) != 0;
        boolean middle = (header[3] & 0xE0) == 0x60;
        for (int ch = 0; ch < channels; ch++) {
            Granule g = granules[from + ch];
            int limit = main.pos + g.part23;
            scaleFactors(ist[ch], g, ch, first, middle, intensity);
            huffman(ch * 576, g, limit);
        }
        if (channels == 2 && intensity) {
            intensityStereo(granules[from], granules[from + 1], first);
        } else if (channels == 2 && middle) {
            midSide(0, 576);
        }
        int rateIndex = (header[2] >> 2 & 3) + ((header[1] >> 3 & 1) + (header[1] >> 4 & 1)) * 3;
        for (int ch = 0; ch < channels; ch++) {
            Granule g = granules[from + ch];
            int bands = 31;
            int longs = (g.mixed ? 2 : 0) << (rateIndex == 2 ? 1 : 0);
            if (g.shortBands != 0) {
                bands = longs - 1;
                reorder(ch * 576 + longs * 18, g.sfb, g.longBands);
            }
            antialias(ch * 576, bands);
            transform(ch * 576, ch * 288, g.blockType, longs);
            for (int b = 18; b < 576; b += 36) {
                for (int i = 1; i < 18; i += 2) {
                    freq[ch * 576 + b + i] = -freq[ch * 576 + b + i];
                }
            }
        }
    }

    private static float ldexp(float y, int exp) {
        do {
            int e = Math.min(120, exp);
            y *= FRACTIONS[e & 3] * (1 << 30 >>> (e >> 2));
            exp -= e;
        } while (exp > 0);
        return y;
    }

    private void scaleFactors(int[] positions, Granule g, int ch, boolean first, boolean middle, boolean intensity) {
        int[] parts = PARTITIONS[(g.shortBands != 0 ? 1 : 0) + (g.longBands == 0 ? 1 : 0)];
        int part = 0;
        int[] sizes = new int[4];
        int scfsi = g.scfsi;
        if (first) {
            int code = COMPRESS[g.compress];
            sizes[0] = sizes[1] = code >> 2;
            sizes[2] = sizes[3] = code & 3;
        } else {
            int right = intensity && ch == 1 ? 1 : 0;
            int code = g.compress >> right;
            int k = right * 12;
            while (true) {
                int product = 1;
                for (int i = 3; i >= 0; i--) {
                    sizes[i] = code / product % MODS[k + i];
                    product *= MODS[k + i];
                }
                k += 4;
                code -= product;
                if (code < 0) {
                    break;
                }
            }
            part = k;
            scfsi = -16;
        }
        int[] values = new int[40];
        int at = 0;
        for (int i = 0; i < 4 && parts[part + i] != 0; i++, scfsi *= 2) {
            int count = parts[part + i];
            if ((scfsi & 8) != 0) {
                System.arraycopy(positions, at, values, at, count);
            } else if (sizes[i] == 0) {
                Arrays.fill(positions, at, at + count, 0);
            } else {
                int most = scfsi < 0 ? (1 << sizes[i]) - 1 : -1;
                for (int k = 0; k < count; k++) {
                    int s = main.get(sizes[i]);
                    positions[at + k] = s == most ? 255 : s;
                    values[at + k] = s;
                }
            }
            at += count;
        }
        values[at] = values[Math.min(39, at + 1)] = values[Math.min(39, at + 2)] = 0;
        int shift = g.scale + 1;
        if (g.shortBands != 0) {
            for (int i = 0; i < g.shortBands; i += 3) {
                for (int k = 0; k < 3; k++) {
                    values[g.longBands + i + k] += g.subGain[k] << 3 - shift;
                }
            }
        } else if (g.preflag) {
            for (int i = 0; i < 10; i++) {
                values[11 + i] += PREAMP[i];
            }
        }
        int exp = g.gain - 4 - 210 - (middle ? 2 : 0);
        float gain = ldexp(1 << 11, 44 - exp);
        for (int i = 0; i < g.longBands + g.shortBands; i++) {
            scf[i] = ldexp(gain, values[i] << shift);
        }
    }

    private static float pow43(int x) {
        if (x < 129) {
            return POW43[16 + x];
        }
        int mult = 256;
        if (x < 1024) {
            mult = 16;
            x <<= 3;
        }
        int sign = 2 * x & 64;
        float frac = (float) ((x & 63) - sign) / ((x & ~63) + sign);
        return POW43[16 + (x + sign >> 6)] * (1f + frac * (4f / 3 + frac * (2f / 9))) * mult;
    }

    // Huffman okuyucusunun durumu
    private int cache;
    private int shift;
    private int nextByte;

    private void flush(int n) {
        cache <<= n;
        shift += n;
    }

    private void refill() {
        while (shift >= 0) {
            cache |= main.at(nextByte++) << shift;
            shift -= 8;
        }
    }

    private int peek(int n) {
        return cache >>> 32 - n;
    }

    private int position() {
        return nextByte * 8 - 24 + shift;
    }

    private void huffman(int dst, Granule g, int limit) {
        nextByte = main.pos / 8;
        shift = (main.pos & 7) - 8;
        cache = main.at(nextByte) << 24 | main.at(nextByte + 1) << 16 | main.at(nextByte + 2) << 8 | main.at(nextByte + 3);
        cache <<= main.pos & 7;
        nextByte += 4;
        int stop = dst + 576;
        int band = 0;
        int scale = 0;
        int region = 0;
        int big = g.bigValues;
        int np = 0;
        float one = 0;
        while (big > 0 && position() <= limit && region < 3) {
            int table = g.table[region];
            int left = g.region[region++];
            int book = INDEX[table];
            int extra = LINBITS[table];
            do {
                np = g.sfb[band++] / 2;
                if (np == 0) {
                    big = 0;
                    break;
                }
                int pairs = Math.min(big, np);
                one = scf[scale++];
                do {
                    int w = 5;
                    int leaf = CODES.charAt(book + peek(w));
                    leaf = (short) leaf;
                    if (position() > limit) {
                        break;
                    }
                    while (leaf < 0) {
                        flush(w);
                        w = leaf & 7;
                        leaf = (short) CODES.charAt(book + peek(w) - (leaf >> 3));
                    }
                    flush(leaf >> 8);
                    for (int j = 0; j < 2 && dst < stop; j++, dst++, leaf >>= 4) {
                        int lsb = leaf & 15;
                        if (lsb == 15 && extra != 0) {
                            lsb += peek(extra);
                            flush(extra);
                            refill();
                            freq[dst] = one * pow43(lsb) * (cache < 0 ? -1 : 1);
                        } else {
                            freq[dst] = POW43[16 + lsb - 16 * (cache >>> 31)] * one;
                        }
                        flush(lsb != 0 ? 1 : 0);
                    }
                    refill();
                } while (--pairs > 0);
                big -= np;
            } while (big > 0 && --left >= 0);
        }
        np = 1 - big;
        for (; dst + 4 <= stop; dst += 4) {
            int[] book = g.count1 != 0 ? QUADS_B : QUADS_A;
            int leaf = book[peek(4)];
            if ((leaf & 8) == 0) {
                leaf = book[(leaf >> 3) + (cache << 4 >>> 32 - (leaf & 3))];
            }
            flush(leaf & 7);
            if (position() > limit) {
                break;
            }
            boolean done = false;
            for (int s = 0; s < 4; s++) {
                if ((s & 1) == 0 && --np == 0) {
                    np = band < g.sfb.length ? g.sfb[band++] / 2 : 0;
                    if (np == 0) {
                        done = true;
                        break;
                    }
                    one = scf[scale++];
                }
                if ((leaf & 128 >> s) != 0) {
                    freq[dst + s] = cache < 0 ? -one : one;
                    flush(1);
                }
            }
            if (done) {
                break;
            }
            refill();
        }
        main.pos = limit;
    }

    private void midSide(int from, int count) {
        for (int i = from; i < from + count; i++) {
            float a = freq[i];
            float b = freq[i + 576];
            freq[i] = a + b;
            freq[i + 576] = a - b;
        }
    }

    private void intensityStereo(Granule left, Granule right, boolean first) {
        int[] positions = ist[1];
        int bands = left.longBands + left.shortBands;
        int[] top = {-1, -1, -1};
        int from = 576;
        for (int i = 0; i < bands; i++) {
            for (int k = 0; k < left.sfb[i]; k++) {
                if (freq[from + k] != 0) {
                    top[i % 3] = i;
                    break;
                }
            }
            from += left.sfb[i];
        }
        if (left.longBands != 0) {
            top[0] = top[1] = top[2] = Math.max(Math.max(top[0], top[1]), top[2]);
        }
        int blocks = left.shortBands != 0 ? 3 : 1;
        for (int i = 0; i < blocks; i++) {
            int usual = first ? 3 : 0;
            int last = bands - blocks + i;
            int prev = last - blocks;
            positions[last] = top[i] >= prev ? usual : positions[prev];
        }
        boolean middle = (header[3] & 0x20) != 0;
        int most = first ? 7 : 64;
        int at = 0;
        for (int i = 0; i < left.sfb.length && left.sfb[i] != 0; i++) {
            int pos = positions[i];
            if (i > top[i % 3] && pos < most) {
                float kl;
                float kr;
                float s = middle ? 1.41421356f : 1;
                if (first) {
                    kl = PAN[2 * pos];
                    kr = PAN[2 * pos + 1];
                } else {
                    kl = 1;
                    kr = ldexp(1, pos + 1 >> 1 << (right.compress & 1));
                    if ((pos & 1) != 0) {
                        kl = kr;
                        kr = 1;
                    }
                }
                for (int k = 0; k < left.sfb[i]; k++) {
                    freq[at + k + 576] = freq[at + k] * kr * s;
                    freq[at + k] = freq[at + k] * kl * s;
                }
            } else if (middle) {
                midSide(at, left.sfb[i]);
            }
            at += left.sfb[i];
        }
    }

    private void reorder(int from, int[] sfb, int band) {
        float[] sorted = new float[576];
        int out = 0;
        int src = from;
        for (; band < sfb.length && sfb[band] != 0; band += 3) {
            int len = sfb[band];
            for (int i = 0; i < len; i++, src++) {
                sorted[out++] = freq[src];
                sorted[out++] = freq[src + len];
                sorted[out++] = freq[src + 2 * len];
            }
            src += 2 * len;
        }
        System.arraycopy(sorted, 0, freq, from, out);
    }

    private void antialias(int at, int bands) {
        for (; bands > 0; bands--, at += 18) {
            for (int i = 0; i < 8; i++) {
                float u = freq[at + 18 + i];
                float d = freq[at + 17 - i];
                freq[at + 18 + i] = u * ALIAS[0][i] - d * ALIAS[1][i];
                freq[at + 17 - i] = u * ALIAS[1][i] + d * ALIAS[0][i];
            }
        }
    }

    private static void dct9(float[] y) {
        float s0 = y[0];
        float s2 = y[2];
        float s4 = y[4];
        float s6 = y[6];
        float s8 = y[8];
        float t0 = s0 + s6 * 0.5f;
        s0 -= s6;
        float t4 = (s4 + s2) * 0.93969262f;
        float t2 = (s8 + s2) * 0.76604444f;
        s6 = (s4 - s8) * 0.17364818f;
        s4 += s8 - s2;
        s2 = s0 - s4 * 0.5f;
        y[4] = s4 + s0;
        s8 = t0 - t2 + s6;
        s0 = t0 - t4 + t2;
        s4 = t0 + t4 - s6;
        float s1 = y[1];
        float s3 = y[3];
        float s5 = y[5];
        float s7 = y[7];
        s3 *= 0.86602540f;
        t0 = (s5 + s1) * 0.98480775f;
        t4 = (s5 - s7) * 0.34202014f;
        t2 = (s1 + s7) * 0.64278761f;
        s1 = (s1 - s5 - s7) * 0.86602540f;
        s5 = t0 - s3 - t2;
        s7 = t4 - s3 - t0;
        s3 = t4 + s3 - t2;
        y[0] = s4 - s7;
        y[1] = s2 + s1;
        y[2] = s0 - s3;
        y[3] = s8 + s5;
        y[5] = s8 - s5;
        y[6] = s0 + s3;
        y[7] = s2 - s1;
        y[8] = s4 + s7;
    }

    private void imdct36(int at, int over, float[] window, int bands) {
        float[] co = new float[9];
        float[] si = new float[9];
        for (int j = 0; j < bands; j++, at += 18, over += 9) {
            co[0] = -freq[at];
            si[0] = freq[at + 17];
            for (int i = 0; i < 4; i++) {
                si[8 - 2 * i] = freq[at + 4 * i + 1] - freq[at + 4 * i + 2];
                co[1 + 2 * i] = freq[at + 4 * i + 1] + freq[at + 4 * i + 2];
                si[7 - 2 * i] = freq[at + 4 * i + 4] - freq[at + 4 * i + 3];
                co[2 + 2 * i] = -(freq[at + 4 * i + 3] + freq[at + 4 * i + 4]);
            }
            dct9(co);
            dct9(si);
            for (int i = 1; i < 8; i += 2) {
                si[i] = -si[i];
            }
            for (int i = 0; i < 9; i++) {
                float ovl = overlap[over + i];
                float sum = co[i] * TWID9[9 + i] + si[i] * TWID9[i];
                overlap[over + i] = co[i] * TWID9[i] - si[i] * TWID9[9 + i];
                freq[at + i] = ovl * window[i] - sum * window[9 + i];
                freq[at + 17 - i] = ovl * window[9 + i] + sum * window[i];
            }
        }
    }

    private static void idct3(float x0, float x1, float x2, float[] dst) {
        float m1 = x1 * 0.86602540f;
        float a1 = x0 - x2 * 0.5f;
        dst[1] = x0 + x2;
        dst[0] = a1 + m1;
        dst[2] = a1 - m1;
    }

    private void imdct12(float[] x, int from, float[] dst, int at, int over) {
        float[] co = new float[3];
        float[] si = new float[3];
        idct3(-x[from], x[from + 6] + x[from + 3], x[from + 12] + x[from + 9], co);
        idct3(x[from + 15], x[from + 12] - x[from + 9], x[from + 6] - x[from + 3], si);
        si[1] = -si[1];
        for (int i = 0; i < 3; i++) {
            float ovl = overlap[over + i];
            float sum = co[i] * TWID3[3 + i] + si[i] * TWID3[i];
            overlap[over + i] = co[i] * TWID3[i] - si[i] * TWID3[3 + i];
            dst[at + i] = ovl * TWID3[2 - i] - sum * TWID3[5 - i];
            dst[at + 5 - i] = ovl * TWID3[5 - i] + sum * TWID3[2 - i];
        }
    }

    private void transform(int at, int over, int type, int longs) {
        if (longs != 0) {
            imdct36(at, over, WINDOW[0], longs);
            at += 18 * longs;
            over += 9 * longs;
        }
        if (type != SHORT) {
            imdct36(at, over, WINDOW[type == STOP ? 1 : 0], 32 - longs);
            return;
        }
        float[] block = new float[18];
        for (int band = longs; band < 32; band++, at += 18, over += 9) {
            System.arraycopy(freq, at, block, 0, 18);
            System.arraycopy(overlap, over, freq, at, 6);
            imdct12(block, 0, freq, at + 6, over + 6);
            imdct12(block, 1, freq, at + 12, over + 6);
            imdct12(block, 2, overlap, over, over + 6);
        }
    }

    // --- Süzgeç

    private void dct2(int from) {
        float[][] t = new float[4][8];
        for (int k = 0; k < 18; k++) {
            int y = from + k;
            for (int i = 0; i < 8; i++) {
                float x0 = freq[y + i * 18];
                float x1 = freq[y + (15 - i) * 18];
                float x2 = freq[y + (16 + i) * 18];
                float x3 = freq[y + (31 - i) * 18];
                float t0 = x0 + x3;
                float t1 = x1 + x2;
                float t2 = (x1 - x2) * SEC[3 * i];
                float t3 = (x0 - x3) * SEC[3 * i + 1];
                t[0][i] = t0 + t1;
                t[1][i] = (t0 - t1) * SEC[3 * i + 2];
                t[2][i] = t3 + t2;
                t[3][i] = (t3 - t2) * SEC[3 * i + 2];
            }
            for (float[] x : t) {
                float x0 = x[0];
                float x1 = x[1];
                float x2 = x[2];
                float x3 = x[3];
                float x4 = x[4];
                float x5 = x[5];
                float x6 = x[6];
                float x7 = x[7];
                float xt = x0 - x7;
                x0 += x7;
                x7 = x1 - x6;
                x1 += x6;
                x6 = x2 - x5;
                x2 += x5;
                x5 = x3 - x4;
                x3 += x4;
                x4 = x0 - x3;
                x0 += x3;
                x3 = x1 - x2;
                x1 += x2;
                x[0] = x0 + x1;
                x[4] = (x0 - x1) * 0.70710677f;
                x5 = x5 + x6;
                x6 = (x6 + x7) * 0.70710677f;
                x7 = x7 + xt;
                x3 = (x3 + x4) * 0.70710677f;
                x5 -= x7 * 0.198912367f;
                x7 += x5 * 0.382683432f;
                x5 -= x7 * 0.198912367f;
                x0 = xt - x6;
                xt += x6;
                x[1] = (xt + x7) * 0.50979561f;
                x[2] = (x4 + x3) * 0.54119611f;
                x[3] = (x0 - x5) * 0.60134488f;
                x[5] = (x0 + x5) * 0.89997619f;
                x[6] = (x4 - x3) * 1.30656302f;
                x[7] = (xt - x7) * 2.56291556f;
            }
            for (int i = 0; i < 7; i++, y += 72) {
                freq[y] = t[0][i];
                freq[y + 18] = t[2][i] + t[3][i] + t[3][i + 1];
                freq[y + 36] = t[1][i] + t[1][i + 1];
                freq[y + 54] = t[2][i + 1] + t[3][i] + t[3][i + 1];
            }
            freq[y] = t[0][7];
            freq[y + 18] = t[2][7] + t[3][7];
            freq[y + 36] = t[1][7];
            freq[y + 54] = t[3][7];
        }
    }

    private static short clip(float sample) {
        return (short) Math.clamp(Math.round(sample), Short.MIN_VALUE, Short.MAX_VALUE);
    }

    private void pair(short[] pcm, int at, int z) {
        float[] l = lines;
        float a = (l[z + 14 * 64] - l[z]) * 29;
        a += (l[z + 64] + l[z + 13 * 64]) * 213;
        a += (l[z + 12 * 64] - l[z + 2 * 64]) * 459;
        a += (l[z + 3 * 64] + l[z + 11 * 64]) * 2037;
        a += (l[z + 10 * 64] - l[z + 4 * 64]) * 5153;
        a += (l[z + 5 * 64] + l[z + 9 * 64]) * 6574;
        a += (l[z + 8 * 64] - l[z + 6 * 64]) * 37489;
        a += l[z + 7 * 64] * 75038;
        pcm[at] = clip(a);
        z += 2;
        a = l[z + 14 * 64] * 104;
        a += l[z + 12 * 64] * 1567;
        a += l[z + 10 * 64] * 9727;
        a += l[z + 8 * 64] * 64019;
        a += l[z + 6 * 64] * -9975;
        a += l[z + 4 * 64] * -45;
        a += l[z + 2 * 64] * 146;
        a += l[z] * -5;
        pcm[at + 16 * channels] = clip(a);
    }

    private void synth(int xl, short[] pcm, int left, int base) {
        int nch = channels;
        int xr = xl + 576 * (nch - 1);
        int right = left + nch - 1;
        int zlin = base + 15 * 64;
        float[] l = lines;
        l[zlin + 60] = freq[xl + 288];
        l[zlin + 61] = freq[xr + 288];
        l[zlin + 62] = freq[xl];
        l[zlin + 63] = freq[xr];
        l[zlin + 124] = freq[xl + 289];
        l[zlin + 125] = freq[xr + 289];
        l[zlin + 126] = freq[xl + 1];
        l[zlin + 127] = freq[xr + 1];
        pair(pcm, right, base + 61);
        pair(pcm, right + 32 * nch, base + 125);
        pair(pcm, left, base + 60);
        pair(pcm, left + 32 * nch, base + 124);
        float[] a = new float[4];
        float[] b = new float[4];
        int w = 0;
        for (int i = 14; i >= 0; i--) {
            l[zlin + 4 * i] = freq[xl + 18 * (31 - i)];
            l[zlin + 4 * i + 1] = freq[xr + 18 * (31 - i)];
            l[zlin + 4 * i + 2] = freq[xl + 1 + 18 * (31 - i)];
            l[zlin + 4 * i + 3] = freq[xr + 1 + 18 * (31 - i)];
            l[zlin + 4 * (i + 16)] = freq[xl + 1 + 18 * (1 + i)];
            l[zlin + 4 * (i + 16) + 1] = freq[xr + 1 + 18 * (1 + i)];
            l[zlin + 4 * (i - 16) + 2] = freq[xl + 18 * (1 + i)];
            l[zlin + 4 * (i - 16) + 3] = freq[xr + 18 * (1 + i)];
            for (int k = 0; k < 8; k++) {
                float w0 = WIN[w++];
                float w1 = WIN[w++];
                int vz = zlin + 4 * i - k * 64;
                int vy = zlin + 4 * i - (15 - k) * 64;
                for (int j = 0; j < 4; j++) {
                    float sum = l[vz + j] * w1 + l[vy + j] * w0;
                    float gap = l[vz + j] * w0 - l[vy + j] * w1;
                    b[j] = k == 0 ? sum : b[j] + sum;
                    a[j] = k == 0 ? gap : (k & 1) != 0 ? a[j] - gap : a[j] + gap;
                }
            }
            pcm[right + (15 - i) * nch] = clip(a[1]);
            pcm[right + (17 + i) * nch] = clip(b[1]);
            pcm[left + (15 - i) * nch] = clip(a[0]);
            pcm[left + (17 + i) * nch] = clip(b[0]);
            pcm[right + (47 - i) * nch] = clip(a[3]);
            pcm[right + (49 + i) * nch] = clip(b[3]);
            pcm[left + (47 - i) * nch] = clip(a[2]);
            pcm[left + (49 + i) * nch] = clip(b[2]);
        }
    }

    private void synthesize(short[] pcm, int out) {
        for (int ch = 0; ch < channels; ch++) {
            dct2(ch * 576);
        }
        System.arraycopy(qmf, 0, lines, 0, 15 * 64);
        Arrays.fill(lines, 15 * 64, 33 * 64, 0);
        for (int i = 0; i < 18; i += 2) {
            synth(i, pcm, out + 32 * channels * i, i * 64);
        }
        System.arraycopy(lines, 18 * 64, qmf, 0, 15 * 64);
    }

    // --- Tablolar

    private static final int[] HZ = { 44100, 48000, 32000 };
    private static final int[][] RATES = {
            {0, 4, 8, 12, 16, 20, 24, 28, 32, 40, 48, 56, 64, 72, 80},
            {0, 16, 20, 24, 28, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160}};
    private static final int[][] LONG_BANDS = { { 6,6,6,6,6,6,8,10,12,14,16,20,24,28,32,38,46,52,60,68,58,54,0 }, { 12,12,12,12,12,12,16,20,24,28,32,40,48,56,64,76,90,2,2,2,2,2,0 }, { 6,6,6,6,6,6,
            8,10,12,14,16,20,24,28,32,38,46,52,60,68,58,54,0 }, { 6,6,6,6,6,6,8,10,12,14,16,18,22,26,32,38,46,54,62,70,76,36,0 }, { 6,6,6,6,6,6,8,10,12,14,16,20,
            24,28,32,38,46,52,60,68,58,54,0 }, { 4,4,4,4,4,4,6,6,8,8,10,12,16,20,24,28,34,42,50,54,76,158,0 }, { 4,4,4,4,4,4,6,6,6,8,10,12,16,18,22,28,34,40,46,
            54,54,192,0 }, { 4,4,4,4,4,4,6,6,8,10,12,16,20,24,30,38,46,56,68,84,102,26,0 } };
    private static final int[][] SHORT_BANDS = { { 4,4,4,4,4,4,4,4,4,6,6,6,8,8,8,10,10,10,12,12,12,14,14,14,18,18,18,24,24,24,30,30,30,40,40,40,18,18,18,0 }, { 8,8,8,8,8,8,8,8,8,12,12,12,16,16,16,
            20,20,20,24,24,24,28,28,28,36,36,36,2,2,2,2,2,2,2,2,2,26,26,26,0 }, { 4,4,4,4,4,4,4,4,4,6,6,6,6,6,6,8,8,8,10,10,10,14,14,14,18,18,18,26,26,26,32,32,
            32,42,42,42,18,18,18,0 }, { 4,4,4,4,4,4,4,4,4,6,6,6,8,8,8,10,10,10,12,12,12,14,14,14,18,18,18,24,24,24,32,32,32,44,44,44,12,12,12,0 }, { 4,4,4,4,4,4,
            4,4,4,6,6,6,8,8,8,10,10,10,12,12,12,14,14,14,18,18,18,24,24,24,30,30,30,40,40,40,18,18,18,0 }, { 4,4,4,4,4,4,4,4,4,4,4,4,6,6,6,8,8,8,10,10,10,12,12,
            12,14,14,14,18,18,18,22,22,22,30,30,30,56,56,56,0 }, { 4,4,4,4,4,4,4,4,4,4,4,4,6,6,6,6,6,6,10,10,10,12,12,12,14,14,14,16,16,16,20,20,20,26,26,26,66,
            66,66,0 }, { 4,4,4,4,4,4,4,4,4,4,4,4,6,6,6,8,8,8,12,12,12,16,16,16,20,20,20,26,26,26,34,34,34,42,42,42,12,12,12,0 } };
    private static final int[][] MIXED_BANDS = { { 6,6,6,6,6,6,6,6,6,8,8,8,10,10,10,12,12,12,14,14,14,18,18,18,24,24,24,30,30,30,40,40,40,18,18,18,0 }, { 12,12,12,12,12,12,12,12,12,16,16,16,20,20,
            20,24,24,24,28,28,28,36,36,36,2,2,2,2,2,2,2,2,2,26,26,26,0 }, { 6,6,6,6,6,6,6,6,6,6,6,6,8,8,8,10,10,10,14,14,14,18,18,18,26,26,26,32,32,32,42,42,42,
            18,18,18,0 }, { 6,6,6,6,6,6,6,6,6,8,8,8,10,10,10,12,12,12,14,14,14,18,18,18,24,24,24,32,32,32,44,44,44,12,12,12,0 }, { 6,6,6,6,6,6,6,6,6,8,8,8,10,10,
            10,12,12,12,14,14,14,18,18,18,24,24,24,30,30,30,40,40,40,18,18,18,0 }, { 4,4,4,4,4,4,6,6,4,4,4,6,6,6,8,8,8,10,10,10,12,12,12,14,14,14,18,18,18,22,22,
            22,30,30,30,56,56,56,0 }, { 4,4,4,4,4,4,6,6,4,4,4,6,6,6,6,6,6,10,10,10,12,12,12,14,14,14,16,16,16,20,20,20,26,26,26,66,66,66,0 }, { 4,4,4,4,4,4,6,6,4,
            4,4,6,6,6,8,8,8,12,12,12,16,16,16,20,20,20,26,26,26,34,34,34,42,42,42,12,12,12,0 } };
    private static final float[] FRACTIONS = { 9.31322575e-10f,7.83145814e-10f,6.58544508e-10f,5.53767716e-10f };
    private static final int[][] PARTITIONS = { { 6,5,5, 5,6,5,5,5,6,5, 7,3,11,10,0,0, 7, 7, 7,0, 6, 6,6,3, 8, 8,5,0 }, { 8,9,6,12,6,9,9,9,6,9,12,6,15,18,0,0, 6,15,12,0, 6,12,9,6, 6,18,9,0 }, { 9,
            9,6,12,9,9,9,9,9,9,12,6,18,18,0,0,12,12,12,0,12, 9,9,6,15,12,9,0 } };
    private static final int[] COMPRESS = { 0,1,2,3, 12,5,6,7, 9,10,11,13, 14,15,18,19 };
    private static final int[] MODS = { 5,5,4,4,5,5,4,1,4,3,1,1,5,6,6,1,4,4,4,1,4,3,1,1 };
    private static final int[] PREAMP = { 1,1,1,1,2,2,3,3,3,2 };
    private static final float[] POW43 = { 0,-1,-2.519842f,-4.326749f,-6.349604f,-8.549880f,-10.902724f,-13.390518f,-16.000000f,-18.720754f,-21.544347f,-24.463781f,-27.473142f,-30.567351f,
            -33.741992f,-36.993181f, 0,1,2.519842f,4.326749f,6.349604f,8.549880f,10.902724f,13.390518f,16.000000f,18.720754f,21.544347f,24.463781f,27.473142f,
            30.567351f,33.741992f,36.993181f,40.317474f,43.711787f,47.173345f,50.699631f,54.288352f,57.937408f,61.644865f,65.408941f,69.227979f,73.100443f,
            77.024898f,81.000000f,85.024491f,89.097188f,93.216975f,97.382800f,101.593667f,105.848633f,110.146801f,114.487321f,118.869381f,123.292209f,127.755065f,
            132.257246f,136.798076f,141.376907f,145.993119f,150.646117f,155.335327f,160.060199f,164.820202f,169.614826f,174.443577f,179.305980f,184.201575f,
            189.129918f,194.090580f,199.083145f,204.107210f,209.162385f,214.248292f,219.364564f,224.510845f,229.686789f,234.892058f,240.126328f,245.389280f,
            250.680604f,256.000000f,261.347174f,266.721841f,272.123723f,277.552547f,283.008049f,288.489971f,293.998060f,299.532071f,305.091761f,310.676898f,
            316.287249f,321.922592f,327.582707f,333.267377f,338.976394f,344.709550f,350.466646f,356.247482f,362.051866f,367.879608f,373.730522f,379.604427f,
            385.501143f,391.420496f,397.362314f,403.326427f,409.312672f,415.320884f,421.350905f,427.402579f,433.475750f,439.570269f,445.685987f,451.822757f,
            457.980436f,464.158883f,470.357960f,476.577530f,482.817459f,489.077615f,495.357868f,501.658090f,507.978156f,514.317941f,520.677324f,527.056184f,
            533.454404f,539.871867f,546.308458f,552.764065f,559.238575f,565.731879f,572.243870f,578.774440f,585.323483f,591.890898f,598.476581f,605.080431f,
            611.702349f,618.342238f,625.000000f,631.675540f,638.368763f,645.079578f };
    private static final int[] QUADS_A = { 130,162,193,209,44,28,76,140,9,9,9,9,9,9,9,9,190,254,222,238,126,94,157,157,109,61,173,205 };
    private static final int[] QUADS_B = { 252,236,220,204,188,172,156,140,124,108,92,76,60,44,28,12 };
    private static final int[] INDEX = { 0,32,64,98,0,132,180,218,292,364,426,538,648,746,0,1126,1460,1460,1460,1460,1460,1460,1460,1460,1842,1842,1842,1842,1842,1842,1842,1842 };
    private static final int[] LINBITS = { 0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,1,2,3,4,6,8,10,13,4,5,6,7,8,9,11,13 };
    private static final float[] PAN = { 0,1,0.21132487f,0.78867513f,0.36602540f,0.63397460f,0.5f,0.5f,0.63397460f,0.36602540f,0.78867513f,0.21132487f,1,0 };
    private static final float[][] ALIAS = { {0.85749293f,0.88174200f,0.94962865f,0.98331459f,0.99551782f,0.99916056f,0.99989920f,0.99999316f}, {0.51449576f,0.47173197f,0.31337745f,0.18191320f,
            0.09457419f,0.04096558f,0.01419856f,0.00369997f} };
    private static final float[] TWID9 = { 0.73727734f,0.79335334f,0.84339145f,0.88701083f,0.92387953f,0.95371695f,0.97629601f,0.99144486f,0.99904822f,0.67559021f,0.60876143f,0.53729961f,
            0.46174861f,0.38268343f,0.30070580f,0.21643961f,0.13052619f,0.04361938f };
    private static final float[] TWID3 = { 0.79335334f,0.92387953f,0.99144486f, 0.60876143f,0.38268343f,0.13052619f };
    private static final float[][] WINDOW = { { 0.99904822f,0.99144486f,0.97629601f,0.95371695f,0.92387953f,0.88701083f,0.84339145f,0.79335334f,0.73727734f,0.04361938f,0.13052619f,0.21643961f,
            0.30070580f,0.38268343f,0.46174861f,0.53729961f,0.60876143f,0.67559021f }, { 1,1,1,1,1,1,0.99144486f,0.92387953f,0.79335334f,0,0,0,0,0,0,0.13052619f,
            0.38268343f,0.60876143f } };
    private static final float[] SEC = { 10.19000816f,0.50060302f,0.50241929f,3.40760851f,0.50547093f,0.52249861f,2.05778098f,0.51544732f,0.56694406f,1.48416460f,0.53104258f,0.64682180f,
            1.16943991f,0.55310392f,0.78815460f,0.97256821f,0.58293498f,1.06067765f,0.83934963f,0.62250412f,1.72244716f,0.74453628f,0.67480832f,5.10114861f };
    private static final float[] WIN = { -1,26,-31,208,218,401,-519,2063,2000,4788,-5517,7134,5959,35640,-39336,74992, -1,24,-35,202,222,347,-581,2080,1952,4425,-5879,7640,5288,33791,
            -41176,74856, -1,21,-38,196,225,294,-645,2087,1893,4063,-6237,8092,4561,31947,-43006,74630, -1,19,-41,190,227,244,-711,2085,1822,3705,-6589,8492,3776,
            30112,-44821,74313, -1,17,-45,183,228,197,-779,2075,1739,3351,-6935,8840,2935,28289,-46617,73908, -1,16,-49,176,228,153,-848,2057,1644,3004,-7271,
            9139,2037,26482,-48390,73415, -2,14,-53,169,227,111,-919,2032,1535,2663,-7597,9389,1082,24694,-50137,72835, -2,13,-58,161,224,72,-991,2001,1414,2330,
            -7910,9592,70,22929,-51853,72169, -2,11,-63,154,221,36,-1064,1962,1280,2006,-8209,9750,-998,21189,-53534,71420, -2,10,-68,147,215,2,-1137,1919,1131,
            1692,-8491,9863,-2122,19478,-55178,70590, -3,9,-73,139,208,-29,-1210,1870,970,1388,-8755,9935,-3300,17799,-56778,69679, -3,8,-79,132,200,-57,-1283,
            1817,794,1095,-8998,9966,-4533,16155,-58333,68692, -4,7,-85,125,189,-83,-1356,1759,605,814,-9219,9959,-5818,14548,-59838,67629, -4,7,-91,117,177,-106,
            -1428,1698,402,545,-9416,9916,-7154,12980,-61289,66494, -5,6,-97,111,163,-127,-1498,1634,185,288,-9585,9838,-8540,11455,-62684,65290 };
    /** Huffman ağaçları; sayılar 16 bitlik karakterlerdir. */
    private static final String CODES = "\000\000\000\000\000\000\000\000\000\000\000\000\000\000\000\000\000\000\000\000\000\000\000\000"
            + "\000\000\000\000\000\000\000\000\u0311\u0311\u0311\u0311\u0310\u0310\u0310\u0310\u0201\u0201\u0201\u0201\u0201\u0201\u0201\u0201"
            + "\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\uff01\u0521\u0512\u0502\u0311\u0311\u0311\u0311"
            + "\u0310\u0310\u0310\u0310\u0301\u0301\u0301\u0301\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100"
            + "\u0122\u0120\uff01\u0521\u0512\u0502\u0301\u0301\u0301\u0301\u0211\u0211\u0211\u0211\u0211\u0211\u0211\u0211\u0210\u0210\u0210\u0210\u0210\u0210"
            + "\u0210\u0210\u0200\u0200\u0200\u0200\u0200\u0200\u0200\u0200\u0122\u0120\uff03\ufec2\ufea1\ufe91\u0311\u0311\u0311\u0311\u0310\u0310\u0310\u0310"
            + "\u0301\u0301\u0301\u0301\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0333\u0332\u0223\u0223"
            + "\u0113\u0113\u0113\u0113\u0231\u0230\u0203\u0222\u0121\u0112\u0120\u0102\uff02\ufee1\u0531\u0513\u0522\u0520\u0421\u0421\u0412\u0412\u0402\u0402"
            + "\u0310\u0310\u0310\u0310\u0211\u0211\u0211\u0211\u0211\u0211\u0211\u0211\u0301\u0301\u0301\u0301\u0300\u0300\u0300\u0300\u0233\u0230\u0132\u0132"
            + "\u0123\u0103\uff04\ufe63\ufe23\ufde2\u0512\ufdc1\u0411\u0411\u0310\u0310\u0310\u0310\u0301\u0301\u0301\u0301\u0100\u0100\u0100\u0100\u0100\u0100"
            + "\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\ufe81\ufe71\u0453\u0444\u0452\u0425\u0351\u0351\u0315\u0315\u0450\u0443\u0305\u0305"
            + "\u0434\u0433\u0155\u0154\u0145\u0135\u0342\u0324\u0241\u0241\u0214\u0214\u0204\u0204\u0340\u0332\u0323\u0330\u0231\u0231\u0213\u0213\u0203\u0222"
            + "\u0121\u0121\u0120\u0102\uff04\ufe53\ufe13\ufdd1\u0421\u0421\u0412\u0412\u0211\u0211\u0211\u0211\u0211\u0211\u0211\u0211\u0310\u0310\u0310\u0310"
            + "\u0301\u0301\u0301\u0301\u0200\u0200\u0200\u0200\u0200\u0200\u0200\u0200\ufe82\u0435\ufe61\u0452\u0425\u0450\u0351\u0351\u0315\u0315\u0443\u0434"
            + "\u0405\u0433\u0342\u0342\u0255\u0245\u0154\u0154\u0153\u0144\u0324\u0341\u0214\u0214\u0340\u0304\u0332\u0323\u0331\u0313\u0330\u0303\u0122\u0122"
            + "\u0122\u0122\u0120\u0102\uff03\ufea3\ufe62\ufe41\ufe31\u0531\u0513\ufe21\u0522\u0520\u0421\u0421\u0412\u0412\u0402\u0402\u0311\u0311\u0311\u0311"
            + "\u0310\u0310\u0310\u0310\u0301\u0301\u0301\u0301\u0300\u0300\u0300\u0300\ufec1\u0353\u0335\ufeb1\u0344\u0352\u0325\u0351\u0155\u0154\u0145\u0150"
            + "\u0215\u0215\u0243\u0243\u0234\u0234\u0305\u0340\u0242\u0224\u0233\u0204\u0141\u0114\u0132\u0123\u0130\u0103\uff05\ufdc4\ufd23\ufcc2\ufca1\ufc91"
            + "\u0411\u0411\u0310\u0310\u0310\u0310\u0301\u0301\u0301\u0301\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100"
            + "\u0100\u0100\ufe01\ufdf1\ufde1\u0574\u0547\u0565\u0556\u0573\u0537\u0564\ufdd1\u0536\u0472\u0472\u0427\u0427\u0546\u0570\u0407\u0407\u0426\u0426"
            + "\u0554\u0553\u0460\u0460\u0535\u0544\u0371\u0371\u0371\u0371\u0177\u0176\u0167\u0175\u0157\u0166\u0155\u0145\u0317\u0317\u0463\u0462\ufd41\u0451"
            + "\u0415\ufd31\u0361\u0361\u0316\u0316\u0306\u0306\u0450\u0405\u0152\u0125\u0143\u0134\ufce1\ufcd1\u0341\u0314\u0304\u0332\u0323\u0330\u0142\u0124"
            + "\u0133\u0140\u0231\u0213\u0203\u0222\u0121\u0112\u0120\u0102\uff05\ufdf3\ufda3\ufd53\ufd03\ufcc1\ufcb2\u0512\u0421\u0421\u0520\u0502\u0311\u0311"
            + "\u0311\u0311\u0310\u0310\u0310\u0310\u0301\u0301\u0301\u0301\u0200\u0200\u0200\u0200\u0200\u0200\u0200\u0200\u0577\u0576\u0567\u0557\u0566\u0574"
            + "\u0547\ufe01\u0565\u0556\u0473\u0473\u0437\u0437\u0464\u0464\u0554\u0545\u0553\u0535\u0372\u0372\u0372\u0372\u0327\u0327\u0327\u0327\u0446\u0446"
            + "\u0470\u0470\u0175\u0155\u0217\u0217\u0371\u0307\u0363\u0336\u0306\ufdb1\u0144\u0152\ufd61\u0351\u0226\u0226\u0362\u0360\u0261\u0261\u0125\u0150"
            + "\u0216\u0216\u0315\u0343\u0305\ufd11\u0342\u0324\u0134\u0133\u0341\u0314\u0340\u0304\u0232\u0232\u0223\u0223\u0131\u0113\u0230\u0203\u0122\u0122"
            + "\uff04\ufe73\ufe23\ufdd3\ufd92\ufd73\ufd31\ufd21\ufd12\u0531\u0513\u0522\u0421\u0421\u0412\u0412\u0520\u0502\u0400\u0400\u0311\u0311\u0311\u0311"
            + "\u0310\u0310\u0310\u0310\u0301\u0301\u0301\u0301\ufe81\u0467\u0475\u0457\u0466\u0474\u0447\u0456\u0365\u0365\u0373\u0373\u0437\u0455\u0372\u0372"
            + "\u0177\u0176\u0327\u0364\u0346\u0371\u0317\ufe31\u0363\u0336\u0170\u0107\u0354\u0345\u0344\ufde1\u0262\u0262\u0226\u0226\u0160\u0150\u0216\u0216"
            + "\u0361\u0306\u0353\u0335\u0352\u0325\u0251\u0215\u0243\u0234\u0305\u0340\u0242\u0242\u0224\u0224\u0241\u0241\u0133\u0114\u0132\u0123\u0204\u0230"
            + "\u0103\u0103\uff06\uf7c5\uf635\uf534\uf4a3\uf462\uf441\uf431\u0411\u0411\u0410\u0410\u0301\u0301\u0301\u0301\u0100\u0100\u0100\u0100\u0100\u0100"
            + "\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\ufd01\ufbe4\ufb43\ufb03\ufab2\ufa83\ufa43\ufa01\uf9f2\uf9d2\uf9b2\uf991\uf982\uf962"
            + "\uf942\uf921\uf912\uf8f1\uf8e2\uf8c2\uf8a2\u061d\uf881\uf871\uf861\uf851\u06c3\u06c2\u062c\u06b5\uf841\u06c1\u061c\uf831\u060c\uf821\uf811\u06b3"
            + "\u063b\uf801\u06b2\uf7f1\u064a\uf7e1\u0649\uf7d1\u052b\u052b\u05b1\u05b1\u051b\u051b\u06b0\u060b\u0669\u06a4\u06a3\u063a\u0695\u0659\u05a2\u05a2"
            + "\u052a\u052a\ufcf4\ufc33\ufc72\u04ff\u04fe\u04fd\u04ee\u04fc\u04ed\u04fb\u04bf\u04ec\u04cd\ufc41\u03ce\u03ce\u03dd\u03dd\ufc51\u02df\u01de\u01de"
            + "\u01ef\u01cf\u01fa\u019e\ufbf1\u03eb\u03be\u03f9\u039f\u03ae\u03db\u03bd\u01af\u01dc\u04f8\u048f\u04cc\ufb61\u04e8\ufb51\u037f\u037f\u03ad\u03ad"
            + "\u04da\u04cb\u04bc\u046f\u03f6\u03f6\u01ea\u01e9\u01f7\u01e7\u038e\u03f5\u03d9\u039d\u035f\u037e\u03ca\u03bb\u03f4\u034f\ufac1\u033f\u02f3\u02f3"
            + "\u03d8\u038d\u01ac\u016e\u02f2\u022f\ufa91\u02f0\u01e6\u01c9\u039c\u03e5\u02ba\u02ba\u03d7\u037d\u02e4\u02e4\u038c\u036d\u02e3\u02e3\u029b\u029b"
            + "\u03b9\u03aa\u01f1\u011f\u010f\u010f\u02ab\u025e\u024e\u02c8\u02d6\u023e\u012e\u012e\u02e2\u02e0\u01e1\u011e\u020e\u02d5\u025d\u02c7\u027c\u02d4"
            + "\u02b8\u028b\u024d\u02a9\u029a\u02c6\u016c\u01d3\u023d\u02b7\u01d2\u01d2\u012d\u01d1\u017b\u017b\u02c5\u025c\u0299\u02a7\u013c\u013c\u027a\u0279"
            + "\u01b4\u01b4\u01d0\u010d\u01a8\u018a\u01c4\u014c\u01b6\u016b\u015b\u0198\u0189\u01c0\u014b\u01a6\u016a\u0197\u0188\u01a5\u015a\u0196\u0187\u0178"
            + "\u0177\u0167\u05a1\u051a\uf6c1\u050a\uf6b1\u0539\uf6a1\uf691\u0592\u0529\uf681\u0583\u0538\uf671\uf661\uf651\u0491\u0491\u0419\u0419\u0590\u0509"
            + "\u0584\u0548\u0527\uf641\u0482\u0482\u0428\u0428\u0481\u0481\u01a0\u0186\u0168\u0194\u0193\u0185\u0158\u0176\u0175\u0157\u0166\u0174\u0147\u0165"
            + "\u0156\u0137\u0164\u0146\u0573\u0572\u0471\u0471\u0417\u0417\u0555\u0570\u0507\u0563\u0536\u0554\u0545\u0562\u0526\u0553\u0318\u0318\u0318\u0318"
            + "\u0480\u0480\u0408\u0408\u0461\u0461\u0416\u0416\u0460\u0460\u0406\u0406\uf4b1\u0452\u0425\u0450\u0351\u0351\u0315\u0315\u0443\u0434\u0405\u0442"
            + "\u0424\u0433\u0341\u0341\u0135\u0144\u0214\u0214\u0340\u0304\u0332\u0323\u0231\u0231\u0213\u0230\u0203\u0222\u0121\u0112\u0120\u0102\uff06\ufb65"
            + "\uf9d5\uf8d4\uf834\uf7b4\uf733\uf6e3\uf693\uf653\uf612\uf5f2\uf5d1\uf5c2\uf5a1\u0522\u0521\u0512\u0520\u0502\u0311\u0311\u0311\u0311\u0410\u0410"
            + "\u0401\u0401\u0300\u0300\u0300\u0300\ufd02\ufce2\ufcc2\ufca2\ufc81\ufc71\ufc61\ufc51\ufc41\ufc31\ufc21\ufc11\ufc01\ufbf1\ufbe1\ufbd2\u06bc\u066f"
            + "\ufbb1\ufba1\u065f\u06e7\u067e\u06ca\u06ac\u06bb\ufb91\u06f4\u064f\u06f3\u063f\u068d\u066e\u06f2\u062f\ufb81\u06f1\u061f\u06c9\u069c\u06e5\u06ba"
            + "\u06ab\u065e\u06d7\u067d\u06e4\u064e\u06c8\u068c\u06e3\u06d6\u066d\u063e\u06b9\u069b\u06e2\u06aa\u062e\u06e1\u061e\ufb71\u06d5\u065d\u02ff\u02fe"
            + "\u02ef\u02fd\u01ee\u01ee\u02df\u02fc\u02cf\u02ed\u02de\u02fb\u01bf\u01bf\u02ec\u02ce\u01dd\u01fa\u01af\u01eb\u01be\u01dc\u01cd\u01f9\u019f\u01ae"
            + "\u01db\u01bd\u01f8\u018f\u01cc\u01e9\u019e\u01f7\u017f\u01da\u01ad\u01cb\u01f6\u01f6\u02ea\u02f0\u01e8\u018e\u01f5\u01d9\u019d\u01d8\u01e6\u010f"
            + "\u01e0\u010e\ufa61\ufa51\u054d\ufa41\ufa31\ufa21\u053d\u052d\ufa11\u05d1\u05b7\u057b\u051d\ufa01\u055c\u05a8\u058a\u05c4\u054c\u05b6\u056b\uf9f1"
            + "\u05c3\u053c\u05a7\u057a\u056a\uf9e1\u042c\u042c\u05c2\u05b5\u01c7\u017c\u01d4\u01b8\u018b\u01a9\u019a\u01c6\u016c\u01d3\u01d2\u01d0\u01c5\u010d"
            + "\u0199\u01c0\u010c\u01b0\u055b\u05c1\u0598\u0589\u051c\u05b4\u054b\u05a6\u05b3\u0597\u043b\u043b\u0579\u0588\u05b2\u05a5\u042b\u042b\u055a\u05b1"
            + "\u041b\u041b\u050b\u0596\u0569\u05a4\u054a\u0587\u0578\u05a3\u043a\u043a\u0495\u0459\u04a2\u042a\u04a1\u041a\uf851\u0486\u0468\u0494\u0449\u0493"
            + "\u0439\uf841\u0485\u0458\u01a0\u010a\u0177\u0190\u0492\u0476\u0467\u0429\u0319\u0319\u0491\u0409\u0484\u0448\u0475\u0457\u0483\u0438\u0466\u0474"
            + "\u0382\u0382\u0328\u0328\u0381\u0381\u0318\u0318\u0447\u0480\u0408\u0465\u0456\u0473\u0437\u0464\u0372\u0327\u0346\u0371\u0355\u0317\uf6f1\u0363"
            + "\u0170\u0107\u0336\u0354\u0345\u0362\u0326\u0361\uf6a1\u0353\u0160\u0106\u0216\u0216\u0335\u0344\u0252\u0252\u0225\u0225\u0251\u0251\u0215\u0215"
            + "\u0350\u0305\u0243\u0243\u0234\u0242\u0224\u0233\u0114\u0114\u0241\u0240\u0132\u0123\u0204\u0230\u0131\u0131\u0113\u0103\uff05\ufc84\uf7f6\uf5c4"
            + "\uf4f4\uf473\uf431\uf421\u0411\u0411\u0410\u0410\u0301\u0301\u0301\u0301\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100\u0100"
            + "\u0100\u0100\u0100\u0100\ufe01\ufdf1\ufde1\ufdd1\u05fa\ufdc1\ufdb1\u05f8\u05f7\u057f\u05f6\u056f\u03ff\u03ff\u03ff\u03ff\u05f5\u055f\u04f4\u04f4"
            + "\u044f\u044f\u043f\u043f\u040f\u040f\u05f3\ufda4\u032f\u032f\u032f\u032f\u01fe\u01ef\u01fd\u01df\u01fc\u01cf\u01fb\u01bf\u01af\u01f9\u019f\u018f"
            + "\ufd22\ufcf2\u04ee\ufcd1\u04eb\u04dc\ufcc1\u04ea\u04cc\ufcb1\ufca1\u04ac\ufc91\u04e5\u03db\u03db\u02ec\ufd01\u01ed\u01ed\u01ce\u01dd\u019e\u019e"
            + "\u02ae\u029d\u01de\u01be\u01cd\u01bd\u01da\u01ad\u01e7\u01ca\u019c\u01d7\u04f2\u04f0\u03f1\u03f1\u031f\u031f\ufc05\ufb04\ufa54\uf9d3\uf973\uf923"
            + "\uf8e3\uf8a2\uf873\uf833\u04e9\u04e9\u05cb\u05bc\u05e8\u058e\u05d9\u057e\u05bb\u05d8\u058d\u05e6\u046e\u046e\u04c9\u04c9\u05ba\u05ab\u055e\u057d"
            + "\u04e4\u04e4\u054e\u05c8\u048c\u048c\u04e3\u04e3\u04d6\u04d6\u056d\u05b9\ufa81\u041e\u044d\ufa71\u04b7\ufa61\u033e\u033e\u04e0\u040e\u04d5\u045d"
            + "\u04c7\u047c\u04d4\u04b8\u019b\u01aa\u018b\u019a\u017b\u010d\u04a9\u04c6\u046c\u04d3\u04c5\u045c\u03d0\u03d0\u04a8\u048a\u0499\u04c4\u046b\u04a7"
            + "\u03c3\u03c3\uf991\u03c1\u030c\uf981\u022e\u022e\u03e2\u03e1\u01b5\u0198\u0189\u0197\u033d\u03d2\u032d\u031d\u03b3\uf931\u02d1\u02d1\u0179\u0188"
            + "\u034c\u03b6\u033c\u037a\u02c2\u02c2\u032c\u035b\u031c\u03c0\u03b4\u034b\u03a6\u036a\u023b\u023b\uf881\u02b2\u022b\u02b1\u01a5\u015a\u021b\u021b"
            + "\u03b0\u030b\u0396\u0369\u03a4\u034a\u0387\u0378\u023a\u023a\u03a3\u0395\u02a2\u02a2\uf5f1\u061a\uf5e1\u0649\uf5d1\u0676\u052a\u052a\u05a1\u05a1"
            + "\u06a0\u060a\u0693\u0639\u0685\u0658\u0592\u0592\u0529\u0529\u0667\u0690\u0591\u0591\u0519\u0519\u0609\u0684\u0648\u0657\u0683\u0638\u0666\u0682"
            + "\u0528\u0528\u0674\u0647\u0581\u0581\u0518\u0518\u0508\u0508\u0680\u0665\u0573\u0573\u0537\u0537\u0656\u0664\u0572\u0572\u0527\u0527\u0646\u0655"
            + "\u0570\u0570\u0471\u0471\u0471\u0471\u0159\u0186\u0168\u0177\u0194\u0175\u0417\uf541\uf531\uf521\u0426\u0461\u0416\uf511\u0435\uf501\u0452\u0425"
            + "\u0315\u0315\u0451\u0450\u0107\u0163\u0136\u0154\u0145\u0162\u0160\u0106\u0153\u0144\u0443\u0434\u0405\u0442\u0424\u0433\u0341\u0341\u0314\u0314"
            + "\u0440\u0404\u0332\u0332\u0323\u0323\u0231\u0231\u0213\u0213\u0330\u0303\u0222\u0222\u0121\u0112\u0120\u0102\uff03\ufec3\ufe83\ufe42\ufe22\ufe03"
            + "\u04ff\u04ff\ufcd5\ufb65\ufa55\uf924\uf894\uf814\uf773\uf733\uf6e3\uf692\uf673\uf631\uf622\u0521\u0512\uf601\u0411\u0411\u0410\u0410\u0401\u0401"
            + "\u0400\u0400\u03fe\u03ef\u03fd\u03df\u03fc\u03cf\u03fb\u03bf\u02af\u02af\u03fa\u03f9\u029f\u029f\u028f\u028f\u03f8\u03f7\u027f\u027f\u02f6\u02f6"
            + "\u026f\u026f\u02f5\u025f\u02f4\u024f\u02f3\u023f\u02f2\u022f\u021f\u021f\u03f1\u030f\ufdc1\ufd93\ufd53\ufd13\u01f0\ufdb2\u02ee\u02ed\u02de\u02ec"
            + "\u03ce\u03dd\u03eb\u03be\u03dc\u03cd\u03ea\u03ae\u03db\u03bd\u03cc\u03e9\u039e\u03da\u03ad\u03cb\u03bc\u03e8\u038e\u03d9\u039d\u03e7\u037e\u03ca"
            + "\ufbd1\ufbc1\ufbb2\u056e\ufb91\u059c\u05e5\u05ab\u055e\ufb81\u057d\u054e\u05c8\u058c\ufb71\u05e3\u05d6\u056d\u053e\u05b9\u059b\u05aa\u052e\u05e1"
            + "\u051e\u05d5\u055d\u05c7\u057c\u05d4\u05b8\u058b\u01ac\u01bb\u01d8\u018d\u02e0\u020e\u01d0\u01d0\u01e6\u01c9\u01ba\u01d7\u01e4\u01e2\u054d\u05a9"
            + "\u059a\u05c6\u056c\u05d3\u053d\u05d2\u052d\u05d1\u05b7\u057b\u051d\u05c5\u055c\u05a8\u058a\u0599\u05c4\u054c\u05b6\u056b\ufa61\u05c3\u053c\u05a7"
            + "\u057a\u05c2\u052c\u05b5\u055b\u05c1\u010d\u01c0\u0598\u0589\u051c\u05b4\uf951\u05b3\uf941\u05a1\u044b\u044b\u05a6\u056a\u0597\u0579\uf931\u0509"
            + "\u043b\u043b\u0488\u0488\u05b2\u05a5\u042b\u042b\u055a\u05b1\u051b\u0596\u0469\u0469\u044a\u044a\u010c\u01b0\u010b\u01a0\u010a\u0190\uf8a1\u0478"
            + "\u04a3\u043a\u0495\u0459\u04a2\u042a\u041a\u0486\u0468\u0477\u0494\u0449\u0493\u0439\u01a4\u0187\u0485\u0458\u0492\u0476\u0467\u0429\u0491\u0419"
            + "\u0484\u0448\u0475\u0457\u0483\u0438\u0466\u0482\u0428\u0481\u0474\u0447\u0418\uf791\u0465\u0456\u0471\uf781\u0337\u0337\u0473\u0472\u0327\u0327"
            + "\u0180\u0108\u0170\u0107\u0364\u0346\u0355\u0317\u0363\u0336\u0354\u0345\u0362\u0326\u0361\u0316\uf6f1\u0353\u0335\u0344\u0160\u0106\u0352\u0325"
            + "\u0351\uf6a1\u0215\u0215\u0343\u0334\u0150\u0105\u0242\u0224\u0233\u0241\u0214\u0214\u0340\u0304\u0232\u0232\u0223\u0223\u0131\u0113\u0230\u0203"
            + "\u0122\u0122\u0120\u0102";
}
