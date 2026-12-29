package com.cayadev.kulesavasi.client.show;

/**
 * Sahnelerin çizdiği yer. Sahneler Minecraft'ı tanımaz; oyunda {@link ShowRenderer}, geliştirirken önizleyici bunu
 * doldurur. Yerler gösterinin ortasına (arenanın ortası, zeminin üstü) göredir.
 */
public interface Painter {
    enum Layer {
        /** Düz renkli yüzeyler: bomba, sahne, savrulan parçalar. Doku beyazdır, renk köşeden gelir. */
        SOLID,
        /** Kendi ışığını saçan düz yüzeyler. */
        BRIGHT,
        /** Duman ve ateş topakları, yarı saydam. */
        PUFF,
        /** Işık lekesi ve ışın, yarı saydam ve hep parlak. */
        GLOW,
        /** İşaretler: radyasyon simgesi, yıldız, halka. */
        SIGN
    }

    /** Dört köşe sırayla dolaşılır; doku köşeleri (u0,v1) (u1,v1) (u1,v0) (u0,v0) sırasındadır. */
    void quad(Layer layer, double x0, double y0, double z0, double x1, double y1, double z1, double x2, double y2, double z2,
              double x3, double y3, double z3, float u0, float v0, float u1, float v1, int argb);
}
