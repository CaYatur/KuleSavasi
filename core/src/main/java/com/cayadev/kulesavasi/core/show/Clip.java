package com.cayadev.kulesavasi.core.show;

/**
 * Oyuncunun yüklediği sahne müziği. Yükleyenin bilgisayarı dosyasını çözüp seçtiği bölümü bu biçime çevirir; sunucu ve
 * öteki oyuncular MP3, OGG veya WAV'ı hiç görmez. Böylece yabancı bir dosya kimsede karmaşık bir çözücüden geçmez: biçim
 * sabit boylu parçalardan oluşan IMA ADPCM'dir ve uzunluğu baştan bellidir, ne yazılı olursa olsun en kötü gürültü çıkar.
 *
 * <pre>
 * 0  "KSM1"
 * 4  kanal sayısı (1 veya 2)
 * 5  0
 * 6  dakikadaki vuruş (büyük uçlu, 16 bit)
 * 8  kanal başına örnek (büyük uçlu, 32 bit)
 * 12 parçalar: her kanal için 2 bayt ilk değer, 1 bayt adım, 1 bayt 0 ve 512 bayt örnek
 * </pre>
 */
public final class Clip {
    public static final int RATE = 32000;
    /** Müziğin en uzun hâli, saniye. Sahne daha uzunsa başa döner. */
    public static final int MAX_SECONDS = 45;
    public static final int MIN_SECONDS = 3;
    private static final int HEADER = 12;
    /** Parçadaki örnek sayısı, kanal başına. */
    public static final int BLOCK = 1024;
    private static final int CHANNEL_BYTES = 4 + BLOCK / 2;
    public static final int MAX_BYTES = HEADER + blocks(RATE * MAX_SECONDS) * CHANNEL_BYTES * 2;

    private static final int[] STEPS = {7, 8, 9, 10, 11, 12, 13, 14, 16, 17, 19, 21, 23, 25, 28, 31, 34, 37, 41, 45, 50, 55, 60, 66, 73, 80, 88, 97, 107, 118,
            130, 143, 157, 173, 190, 209, 230, 253, 279, 307, 337, 371, 408, 449, 494, 544, 598, 658, 724, 796, 876, 963, 1060, 1166, 1282, 1411, 1552, 1707,
            1878, 2066, 2272, 2499, 2749, 3024, 3327, 3660, 4026, 4428, 4871, 5358, 5894, 6484, 7132, 7845, 8630, 9493, 10442, 11487, 12635, 13899, 15289,
            16818, 18500, 20350, 22385, 24623, 27086, 29794, 32767};
    private static final int[] MOVES = {-1, -1, -1, -1, 2, 4, 6, 8};

    private final byte[] data;
    private final int channels;
    private final int frames;
    private final int bpm;

    private Clip(byte[] data) {
        this.data = data;
        this.channels = data[4];
        this.bpm = (data[6] & 255) << 8 | data[7] & 255;
        this.frames = (data[8] & 255) << 24 | (data[9] & 255) << 16 | (data[10] & 255) << 8 | data[11] & 255;
    }

    private static int blocks(int frames) {
        return (frames + BLOCK - 1) / BLOCK;
    }

    /** Biçime harfiyen uymayan veri için null. */
    public static Clip read(byte[] data) {
        if (data == null || data.length < HEADER || data.length > MAX_BYTES || data[0] != 'K' || data[1] != 'S' || data[2] != 'M' || data[3] != '1'
                || data[4] < 1 || data[4] > 2 || data[5] != 0) {
            return null;
        }
        Clip clip = new Clip(data);
        if (clip.bpm < 40 || clip.bpm > 240 || clip.frames < RATE * MIN_SECONDS || clip.frames > RATE * MAX_SECONDS
                || data.length != HEADER + blocks(clip.frames) * clip.channels * CHANNEL_BYTES) {
            return null;
        }
        boolean sounding = false;
        for (int at = HEADER; at < data.length; at += CHANNEL_BYTES) {
            if (data[at + 2] < 0 || data[at + 2] >= STEPS.length || data[at + 3] != 0) {
                return null;
            }
            sounding |= data[at + 2] > 20;
        }
        return sounding ? clip : null;
    }

    public byte[] bytes() {
        return data;
    }

    public int channels() {
        return channels;
    }

    /** Kanal başına örnek sayısı. */
    public int frames() {
        return frames;
    }

    public int bpm() {
        return bpm;
    }

    public double seconds() {
        return frames / (double) RATE;
    }

    /**
     * Sıradaki parçayı çözer.
     *
     * @param out kanallar iç içe, en az {@code BLOCK * channels} yer
     * @return kanal başına yazılan örnek; bittiyse 0
     */
    public int block(int index, short[] out) {
        int count = Math.min(BLOCK, frames - index * BLOCK);
        if (index < 0 || count <= 0) {
            return 0;
        }
        for (int channel = 0; channel < channels; channel++) {
            int at = HEADER + (index * channels + channel) * CHANNEL_BYTES;
            int value = (short) ((data[at] & 255) << 8 | data[at + 1] & 255);
            int step = data[at + 2];
            for (int i = 0; i < count; i++) {
                int code = data[at + 4 + (i >> 1)] >> ((i & 1) == 0 ? 4 : 0) & 15;
                value = next(value, STEPS[step], code);
                step = Math.clamp(step + MOVES[code & 7], 0, STEPS.length - 1);
                out[i * channels + channel] = (short) value;
            }
        }
        return count;
    }

    private static int next(int value, int step, int code) {
        int change = step >> 3;
        if ((code & 4) != 0) {
            change += step;
        }
        if ((code & 2) != 0) {
            change += step >> 1;
        }
        if ((code & 1) != 0) {
            change += step >> 2;
        }
        return Math.clamp((code & 8) != 0 ? value - change : value + change, Short.MIN_VALUE, Short.MAX_VALUE);
    }

    /**
     * Ham sesi bu biçime çevirir.
     *
     * @param pcm    kanallar iç içe, {@link #RATE} hızında
     * @param frames kanal başına örnek
     */
    public static Clip write(short[] pcm, int frames, int channels, int bpm) {
        frames = Math.min(frames, RATE * MAX_SECONDS);
        byte[] data = new byte[HEADER + blocks(frames) * channels * CHANNEL_BYTES];
        data[0] = 'K';
        data[1] = 'S';
        data[2] = 'M';
        data[3] = '1';
        data[4] = (byte) channels;
        data[6] = (byte) (bpm >> 8);
        data[7] = (byte) bpm;
        for (int i = 0; i < 4; i++) {
            data[8 + i] = (byte) (frames >> 24 - i * 8);
        }
        for (int channel = 0; channel < channels; channel++) {
            int value = frames > 0 ? pcm[channel] : 0;
            int step = 16;
            for (int block = 0; block < blocks(frames); block++) {
                int at = HEADER + (block * channels + channel) * CHANNEL_BYTES;
                data[at] = (byte) (value >> 8);
                data[at + 1] = (byte) value;
                data[at + 2] = (byte) step;
                for (int i = 0; i < BLOCK; i++) {
                    int frame = block * BLOCK + i;
                    int want = frame < frames ? pcm[frame * channels + channel] : 0;
                    int size = STEPS[step];
                    int gap = want - value;
                    int code = gap < 0 ? 8 : 0;
                    gap = Math.abs(gap);
                    if (gap >= size) {
                        code |= 4;
                        gap -= size;
                    }
                    if (gap >= size >> 1) {
                        code |= 2;
                        gap -= size >> 1;
                    }
                    if (gap >= size >> 2) {
                        code |= 1;
                    }
                    value = next(value, size, code);
                    step = Math.clamp(step + MOVES[code & 7], 0, STEPS.length - 1);
                    data[at + 4 + (i >> 1)] |= (byte) (code << ((i & 1) == 0 ? 4 : 0));
                }
            }
        }
        return read(data);
    }
}
