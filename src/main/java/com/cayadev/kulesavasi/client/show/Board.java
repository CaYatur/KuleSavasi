package com.cayadev.kulesavasi.client.show;

/** Gösteri yazılarının çizildiği yüzey. Oyunda arayüze, geliştirirken önizleyiciye çizer. */
public interface Board {
    int width();

    int height();

    void fill(double x0, double y0, double x1, double y1, int argb);

    /** @param align -1 sola, 0 ortaya, 1 sağa dayalı */
    void text(String text, double x, double y, double scale, int argb, int align);

    /** Yazının 1 ölçekteki genişliği. */
    int width(String text);

    /** Işık dokusundaki bir işaret; {@link Atlas}. */
    void icon(int cell, double x, double y, double size, int argb);
}
