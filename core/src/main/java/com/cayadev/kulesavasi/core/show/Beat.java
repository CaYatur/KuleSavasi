package com.cayadev.kulesavasi.core.show;

/** Yüklenen müziğin temposunu bulur ki danslar vuruşa otursun. */
public final class Beat {
    private static final int HOP = 256;

    private Beat() {
    }

    /**
     * Ses gücündeki ani artışların kendini hangi aralıkla yinelediğine bakar.
     *
     * @param pcm kanallar iç içe, {@link Clip#RATE} hızında
     * @return dakikadaki vuruş, 80 ile 160 arasında; vuruş bulunamazsa 120
     */
    public static int find(short[] pcm, int frames, int channels) {
        int count = frames / HOP;
        if (count < 400) {
            return 120;
        }
        float[] rise = new float[count];
        double before = 0;
        double low = 0;
        double mean = 0;
        for (int i = 0; i < count; i++) {
            double power = 0;
            for (int k = 0; k < HOP; k++) {
                int at = (i * HOP + k) * channels;
                double sample = channels == 2 ? (pcm[at] + pcm[at + 1]) / 65536.0 : pcm[at] / 32768.0;
                // Bas vuruşu öne çıkaran basit süzgeç
                low += (sample - low) * .06;
                power += low * low * 6 + sample * sample * .4;
            }
            double level = Math.log(1e-5 + power / HOP);
            rise[i] = i == 0 ? 0 : (float) Math.max(0, level - before);
            before = level;
            mean += rise[i];
        }
        mean /= count;
        double best = 0;
        int found = 120;
        double perMinute = 60.0 * Clip.RATE / HOP;
        for (int bpm = 80; bpm <= 160; bpm++) {
            double lag = perMinute / bpm;
            double sum = 0;
            // Bir, iki ve dört vuruş sonrası birlikte tutmalı.
            for (int times = 1; times <= 4; times *= 2) {
                sum += match(rise, mean, lag * times) / Math.sqrt(times);
            }
            // Eşitlikte orta tempo seçilir.
            sum *= 1 - Math.abs(bpm - 118) / 400.0;
            if (sum > best) {
                best = sum;
                found = bpm;
            }
        }
        return found;
    }

    private static double match(float[] rise, double mean, double lag) {
        int whole = (int) lag;
        double part = lag - whole;
        double sum = 0;
        int count = rise.length - whole - 1;
        for (int i = 0; i < count; i++) {
            sum += (rise[i] - mean) * (rise[i + whole] * (1 - part) + rise[i + whole + 1] * part - mean);
        }
        return sum / Math.max(1, count);
    }
}
