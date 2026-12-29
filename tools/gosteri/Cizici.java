import com.cayadev.kulesavasi.client.show.Painter;
import com.cayadev.kulesavasi.client.show.Shot;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Arrays;
import javax.imageio.ImageIO;

/** Oyunu açmadan sahnelere bakmak için küçük yazılımsal çizici. Derinlik, doku, saydamlık ve sis bilir. */
final class Cizici implements Painter {
    final int w;
    final int h;
    final float[] rgb;
    final float[] depth;
    private final double[] r;
    private final double[] u;
    private final double[] f;
    private final Shot shot;
    private final double zoom;
    double fogNear = 1e9;
    double fogFar = 2e9;
    double[] fog = {.75, .85, 1};
    static final int[][] TEX = new int[3][];
    static final int[] TW = new int[3];
    static final int[] TH = new int[3];

    static void load(String folder) throws Exception {
        String[] names = {"duz", "duman", "isik"};
        for (int i = 0; i < 3; i++) {
            BufferedImage image = ImageIO.read(new File(folder, names[i] + ".png"));
            TW[i] = image.getWidth();
            TH[i] = image.getHeight();
            TEX[i] = image.getRGB(0, 0, TW[i], TH[i], null, 0, TW[i]);
        }
    }

    Cizici(int w, int h, Shot shot) {
        this.w = w;
        this.h = h;
        this.shot = shot;
        rgb = new float[w * h * 3];
        depth = new float[w * h];
        Arrays.fill(depth, 1e9f);
        double[] right = axis(shot, 0);
        double[] up = axis(shot, 1);
        f = axis(shot, 2);
        double c = Math.cos(Math.toRadians(shot.roll()));
        double s = Math.sin(Math.toRadians(shot.roll()));
        r = new double[] {right[0] * c + up[0] * s, right[1] * c + up[1] * s, right[2] * c + up[2] * s};
        u = new double[] {up[0] * c - right[0] * s, up[1] * c - right[1] * s, up[2] * c - right[2] * s};
        zoom = h / 2.0 / Math.tan(Math.toRadians(shot.fov() / 2));
    }

    static double[] axis(Shot shot, int kind) {
        double a = Math.toRadians(shot.yaw());
        double b = Math.toRadians(shot.pitch());
        double[] right = {-Math.cos(a), 0, -Math.sin(a)};
        double[] forward = {-Math.sin(a) * Math.cos(b), -Math.sin(b), Math.cos(a) * Math.cos(b)};
        if (kind == 0) {
            return right;
        }
        if (kind == 2) {
            return forward;
        }
        return new double[] {right[1] * forward[2] - right[2] * forward[1], right[2] * forward[0] - right[0] * forward[2],
                right[0] * forward[1] - right[1] * forward[0]};
    }

    void sky(double[] top, double[] low) {
        for (int y = 0; y < h; y++) {
            double angle = (h / 2.0 - y) / zoom;
            double part = Math.clamp((f[1] + u[1] * angle) * 1.6 + .1, 0, 1);
            for (int x = 0; x < w; x++) {
                for (int k = 0; k < 3; k++) {
                    rgb[(y * w + x) * 3 + k] = (float) (low[k] + (top[k] - low[k]) * part);
                }
            }
        }
    }

    @Override
    public void quad(Layer layer, double x0, double y0, double z0, double x1, double y1, double z1, double x2, double y2, double z2,
                     double x3, double y3, double z3, float u0, float v0, float u1, float v1, int argb) {
        double[][] p = {{x0, y0, z0, u0, v1}, {x1, y1, z1, u1, v1}, {x2, y2, z2, u1, v0}, {x3, y3, z3, u0, v0}};
        int tex = layer == Layer.SOLID || layer == Layer.BRIGHT ? 0 : layer == Layer.PUFF ? 1 : 2;
        // Göz uzayı ve yakın düzlem kırpması
        double[][] e = new double[4][];
        for (int i = 0; i < 4; i++) {
            double dx = p[i][0] - shot.x();
            double dy = p[i][1] - shot.y();
            double dz = p[i][2] - shot.z();
            e[i] = new double[] {dx * r[0] + dy * r[1] + dz * r[2], dx * u[0] + dy * u[1] + dz * u[2], dx * f[0] + dy * f[1] + dz * f[2], p[i][3], p[i][4]};
        }
        double[][] out = new double[8][];
        int n = 0;
        double near = .05;
        for (int i = 0; i < 4; i++) {
            double[] a = e[i];
            double[] b = e[(i + 1) % 4];
            if (a[2] >= near) {
                out[n++] = a;
            }
            if (a[2] >= near != b[2] >= near) {
                double t = (near - a[2]) / (b[2] - a[2]);
                double[] c = new double[5];
                for (int k = 0; k < 5; k++) {
                    c[k] = a[k] + (b[k] - a[k]) * t;
                }
                out[n++] = c;
            }
        }
        if (n < 3) {
            return;
        }
        double[][] s = new double[n][];
        for (int i = 0; i < n; i++) {
            double iz = 1 / out[i][2];
            s[i] = new double[] {w / 2.0 + out[i][0] * iz * zoom, h / 2.0 - out[i][1] * iz * zoom, iz, out[i][3] * iz, out[i][4] * iz};
        }
        for (int i = 1; i + 1 < n; i++) {
            triangle(tex, layer, s[0], s[i], s[i + 1], argb);
        }
    }

    private void triangle(int tex, Layer layer, double[] a, double[] b, double[] c, int argb) {
        double area = (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
        if (Math.abs(area) < 1e-9) {
            return;
        }
        int minX = Math.max(0, (int) Math.floor(Math.min(a[0], Math.min(b[0], c[0]))));
        int maxX = Math.min(w - 1, (int) Math.ceil(Math.max(a[0], Math.max(b[0], c[0]))));
        int minY = Math.max(0, (int) Math.floor(Math.min(a[1], Math.min(b[1], c[1]))));
        int maxY = Math.min(h - 1, (int) Math.ceil(Math.max(a[1], Math.max(b[1], c[1]))));
        boolean write = layer == Layer.SOLID || layer == Layer.BRIGHT;
        float alpha0 = (argb >>> 24) / 255f;
        float r0 = (argb >> 16 & 255) / 255f;
        float g0 = (argb >> 8 & 255) / 255f;
        float b0 = (argb & 255) / 255f;
        int tw = TW[tex];
        int th = TH[tex];
        int[] t = TEX[tex];
        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                double px = x + .5;
                double py = y + .5;
                double wa = ((b[0] - px) * (c[1] - py) - (b[1] - py) * (c[0] - px)) / area;
                double wb = ((c[0] - px) * (a[1] - py) - (c[1] - py) * (a[0] - px)) / area;
                double wc = 1 - wa - wb;
                if (wa < 0 || wb < 0 || wc < 0) {
                    continue;
                }
                double iz = a[2] * wa + b[2] * wb + c[2] * wc;
                float z = (float) (1 / iz);
                int at = y * w + x;
                if (z >= depth[at]) {
                    continue;
                }
                float tr = 1;
                float tg = 1;
                float tb = 1;
                float ta = 1;
                if (tex != 0) {
                    double tu = (a[3] * wa + b[3] * wb + c[3] * wc) * z * tw - .5;
                    double tv = (a[4] * wa + b[4] * wb + c[4] * wc) * z * th - .5;
                    int iu = (int) Math.floor(tu);
                    int iv = (int) Math.floor(tv);
                    float fu = (float) (tu - iu);
                    float fv = (float) (tv - iv);
                    tr = tg = tb = ta = 0;
                    for (int k = 0; k < 4; k++) {
                        int cx = Math.clamp(iu + (k & 1), 0, tw - 1);
                        int cy = Math.clamp(iv + (k >> 1), 0, th - 1);
                        float weight = ((k & 1) == 0 ? 1 - fu : fu) * ((k >> 1) == 0 ? 1 - fv : fv);
                        int color = t[cy * tw + cx];
                        ta += (color >>> 24) * weight / 255;
                        tr += (color >> 16 & 255) * weight / 255;
                        tg += (color >> 8 & 255) * weight / 255;
                        tb += (color & 255) * weight / 255;
                    }
                }
                float alpha = ta * alpha0;
                if (alpha < .004f) {
                    continue;
                }
                float cr = tr * r0;
                float cg = tg * g0;
                float cb = tb * b0;
                if (z > fogNear) {
                    float part = (float) Math.min(1, (z - fogNear) / (fogFar - fogNear));
                    cr += (fog[0] - cr) * part;
                    cg += (fog[1] - cg) * part;
                    cb += (fog[2] - cb) * part;
                }
                rgb[at * 3] += (cr - rgb[at * 3]) * alpha;
                rgb[at * 3 + 1] += (cg - rgb[at * 3 + 1]) * alpha;
                rgb[at * 3 + 2] += (cb - rgb[at * 3 + 2]) * alpha;
                if (write) {
                    depth[at] = z;
                }
            }
        }
    }

    BufferedImage image(double white, double black, double bars) {
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        int bar = (int) (h * bars);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int color = 0;
                for (int k = 0; k < 3; k++) {
                    double value = rgb[(y * w + x) * 3 + k];
                    value += (1 - value) * white;
                    value *= 1 - black;
                    if (y < bar || y >= h - bar) {
                        value = 0;
                    }
                    color = color << 8 | (int) (Math.clamp(value, 0, 1) * 255);
                }
                image.setRGB(x, y, color);
            }
        }
        return image;
    }
}
