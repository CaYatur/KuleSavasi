import com.cayadev.kulesavasi.client.show.Board;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

/** Gösteri yazılarını resme çizer. Yazı tipi oyununki değildir; yerleşimi görmek içindir. */
final class Tahta implements Board {
    private final BufferedImage image;
    private final Graphics2D g;
    private final double zoom;
    private final Font font = new Font("SansSerif", Font.BOLD, 8);

    Tahta(BufferedImage image, double zoom) {
        this.image = image;
        this.zoom = zoom;
        g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.scale(zoom, zoom);
    }

    @Override
    public int width() {
        return (int) (image.getWidth() / zoom);
    }

    @Override
    public int height() {
        return (int) (image.getHeight() / zoom);
    }

    @Override
    public void fill(double x0, double y0, double x1, double y1, int argb) {
        g.setColor(new Color(argb, true));
        g.fill(new Rectangle2D.Double(x0, y0, x1 - x0, y1 - y0));
    }

    @Override
    public void text(String text, double x, double y, double scale, int argb, int align) {
        AffineTransform before = g.getTransform();
        double wide = width(text) * scale;
        g.translate(x - (align < 0 ? 0 : align == 0 ? wide / 2 : wide), y);
        g.scale(scale, scale);
        g.setFont(font);
        double squeeze = width(text) / Math.max(1, g.getFontMetrics().getStringBounds(text, g).getWidth());
        g.scale(squeeze, 1);
        g.setColor(new Color(0, 0, 0, (argb >>> 24) * 2 / 3));
        g.drawString(text, 1, 8);
        g.setColor(new Color(argb, true));
        g.drawString(text, 0, 7);
        g.setTransform(before);
    }

    @Override
    public int width(String text) {
        double sum = 0;
        for (char c : text.toCharArray()) {
            sum += "iıl.,:'!| ".indexOf(c) >= 0 ? 3.2 : "tkf()I".indexOf(c) >= 0 ? 4.8 : 6;
        }
        return (int) Math.ceil(sum);
    }

    @Override
    public void icon(int cell, double x, double y, double size, int argb) {
        int side = Cizici.TW[2] / 4;
        BufferedImage part = new BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB);
        for (int v = 0; v < side; v++) {
            for (int u = 0; u < side; u++) {
                int c = Cizici.TEX[2][(cell / 4 * side + v) * Cizici.TW[2] + cell % 4 * side + u];
                int a = (c >>> 24) * (argb >>> 24) / 255;
                int r = (c >> 16 & 255) * (argb >> 16 & 255) / 255;
                int gr = (c >> 8 & 255) * (argb >> 8 & 255) / 255;
                int b = (c & 255) * (argb & 255) / 255;
                part.setRGB(u, v, a << 24 | r << 16 | gr << 8 | b);
            }
        }
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(part, new AffineTransform(size / side, 0, 0, size / side, x, y), null);
    }
}
