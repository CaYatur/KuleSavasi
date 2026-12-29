import com.cayadev.kulesavasi.client.show.DancePose;
import com.cayadev.kulesavasi.client.show.NukeScene;
import com.cayadev.kulesavasi.client.show.Painter;
import com.cayadev.kulesavasi.client.show.RuinShape;
import com.cayadev.kulesavasi.client.show.Shot;
import com.cayadev.kulesavasi.client.show.ShowHud;
import com.cayadev.kulesavasi.client.show.StageScene;
import com.cayadev.kulesavasi.core.show.Dance;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;
import javax.imageio.ImageIO;

/**
 * Gösteri sahnelerini oyunu açmadan resme döker.
 *
 * <pre>
 * bomba  çıktı genişlik saniye... | bomba-film çıktı genişlik kare/sn
 * </pre>
 */
public final class Onizleme {
    static final int HX = 82;
    static final int HZ = 41;
    static final int X = 2 * HX + 120;
    static final int Z = 2 * HZ + 160;
    static final int LOW = 16;
    static final int Y = LOW + 70;
    static final int[] COLORS = {0, 0x5F9A3E, 0x79583B, 0x7D7D7D, 0x3C3C3E, 0xD8322B, 0x2F5BD8, 0xB08A5A, 0xD9D5CC, 0x9C5A44, 0x2A2726, 0xE06A1C, 0x4A3527, 0xF2A030, 0x6F7378,
            0xBFE0EA};
    final byte[] blocks = new byte[X * Y * Z];

    int at(int x, int y, int z) {
        return x < 0 || y < 0 || z < 0 || x >= X || y >= Y || z >= Z ? (y < LOW ? 3 : 0) : blocks[(y * Z + z) * X + x];
    }

    void put(int x, int y, int z, int id) {
        x += X / 2;
        y += LOW;
        z += Z / 2;
        if (x >= 0 && y >= 0 && z >= 0 && x < X && y < Y && z < Z) {
            blocks[(y * Z + z) * X + x] = (byte) id;
        }
    }

    Onizleme() {
        for (int x = -X / 2; x < X / 2; x++) {
            for (int z = -Z / 2; z < Z / 2; z++) {
                for (int y = -LOW; y < 0; y++) {
                    put(x, y, z, y == -1 ? 1 : y > -4 ? 2 : 3);
                }
                if ((Math.abs(x) == HX && Math.abs(z) <= HZ) || (Math.abs(z) == HZ && Math.abs(x) <= HX)) {
                    for (int y = 0; y < 64; y++) {
                        put(x, y, z, 4);
                    }
                }
            }
        }
        Random random = new Random(4);
        for (int side = -1; side <= 1; side += 2) {
            int team = side < 0 ? 5 : 6;
            tower(side * 56, 0, 13, 46, team, 14);
            tower(side * 44, -22, 6, 30, team, 8);
            tower(side * 44, 22, 6, 34, team, 8);
            tower(side * 70, -24, 7, 24, team, 9);
            tower(side * 70, 24, 7, 27, team, 7);
            for (int z = -22; z <= 22; z++) {
                for (int y = 0; y < 13; y++) {
                    put(side * 44, y, z, y > 10 && z % 2 == 0 ? 0 : 14);
                    put(side * 43, y, z, y > 10 && z % 2 == 0 ? 0 : 14);
                }
            }
            for (int i = 0; i < 26; i++) {
                int x = side * (34 + random.nextInt(44));
                int z = random.nextInt(70) - 35;
                for (int y = 0; y < 1 + random.nextInt(3); y++) {
                    put(x, y, z, 7);
                }
            }
        }
        // Savaşta kurulmuş köprü
        for (int x = -34; x <= 34; x++) {
            for (int z = -1; z <= 1; z++) {
                put(x, 17, z, 7);
            }
            put(x, 18, -2, x % 3 == 0 ? 7 : 0);
            put(x, 18, 2, x % 3 == 0 ? 7 : 0);
        }
    }

    private void tower(int cx, int cz, int half, int height, int team, int wall) {
        for (int x = -half; x <= half; x++) {
            for (int z = -half; z <= half; z++) {
                boolean shell = Math.abs(x) == half || Math.abs(z) == half;
                boolean corner = Math.abs(x) >= half - 1 && Math.abs(z) >= half - 1;
                for (int y = 0; y < height; y++) {
                    int id = shell ? corner ? 8 : y % 12 == 11 ? team : wall : y % 6 == 0 ? 7 : 0;
                    if (shell && !corner && y % 6 == 3 && (x + z & 3) == 0) {
                        id = 15;
                    }
                    put(cx + x, y, cz + z, id);
                }
                if (shell && (x + z & 1) == 0) {
                    put(cx + x, height, cz + z, team);
                }
            }
        }
    }

    /** Dalganın geçtiği yerleri yıkar. */
    byte[] ruined(RuinShape shape, double wave) {
        byte[] now = blocks.clone();
        for (int x = 0; x < X; x++) {
            for (int z = 0; z < Z; z++) {
                int dx = x - X / 2;
                int dz = z - Z / 2;
                if (dx * dx + dz * dz > wave * wave) {
                    continue;
                }
                int top = shape.top(dx, dz);
                for (int y = 0; y < Y; y++) {
                    int i = (y * Z + z) * X + x;
                    int what = shape.of(dx, y - LOW, dz, top, now[i] != 0);
                    if (what != RuinShape.KEEP) {
                        now[i] = (byte) (what == RuinShape.CLEAR ? 0 : what == RuinShape.CHAR ? 10 : what == RuinShape.EMBER ? 11 : what == RuinShape.SOIL ? 12 : 13);
                    }
                }
            }
        }
        return now;
    }

    static double[] mix(double[] a, double r, double g, double b, double part) {
        return new double[] {a[0] + (r - a[0]) * part, a[1] + (g - a[1]) * part, a[2] + (b - a[2]) * part};
    }

    void world(Cizici c, byte[] now, double[] tint) {
        for (int y = 0; y < Y; y++) {
            for (int z = 0; z < Z; z++) {
                for (int x = 0; x < X; x++) {
                    int id = now[(y * Z + z) * X + x];
                    if (id == 0) {
                        continue;
                    }
                    double wx = x - X / 2;
                    double wy = y - LOW;
                    double wz = z - Z / 2;
                    int hash = (x * 73428767 ^ y * 912931 ^ z * 42317861) >>> 8 & 15;
                    double grain = .9 + hash / 100.0;
                    boolean hot = id == 11 || id == 13;
                    for (int side = 0; side < 6; side++) {
                        int nx = side == 0 ? 1 : side == 1 ? -1 : 0;
                        int ny = side == 2 ? 1 : side == 3 ? -1 : 0;
                        int nz = side == 4 ? 1 : side == 5 ? -1 : 0;
                        int ox = x + nx;
                        int oy = y + ny;
                        int oz = z + nz;
                        boolean inside = ox >= 0 && oy >= 0 && oz >= 0 && ox < X && oy < Y && oz < Z;
                        if (inside ? now[(oy * Z + oz) * X + ox] != 0 : y < LOW && ny == 0) {
                            continue;
                        }
                        double light = hot ? 1.15 : (side < 2 ? .62 : side == 2 ? 1 : side == 3 ? .5 : .8) * grain;
                        int rgb = COLORS[id];
                        int r = (int) Math.min(255, (rgb >> 16 & 255) * light * (hot ? 1 : tint[0]));
                        int g = (int) Math.min(255, (rgb >> 8 & 255) * light * (hot ? 1 : tint[1]));
                        int b = (int) Math.min(255, (rgb & 255) * light * (hot ? 1 : tint[2]));
                        face(c, side, wx, wy, wz, 0xFF000000 | r << 16 | g << 8 | b);
                    }
                }
            }
        }
        // Çevredeki sonsuz çimen
        int far = 700;
        int grass = 0xFF000000 | (int) (0x5F * tint[0] * .95) << 16 | (int) (0x9A * tint[1] * .95) << 8 | (int) (0x3E * tint[2] * .95);
        double ex = X / 2.0;
        double ez = Z / 2.0;
        double[][] parts = {{-far, -far, far, -ez}, {-far, ez, far, far}, {-far, -ez, -ex, ez}, {ex, -ez, far, ez}};
        for (double[] p : parts) {
            c.quad(Painter.Layer.SOLID, p[0], 0, p[3], p[2], 0, p[3], p[2], 0, p[1], p[0], 0, p[1], 0, 0, 1, 1, grass);
        }
    }

    static void face(Cizici c, int side, double x, double y, double z, int color) {
        double a = x + 1;
        double b = y + 1;
        double d = z + 1;
        Painter.Layer s = Painter.Layer.SOLID;
        switch (side) {
            case 0 -> c.quad(s, a, y, d, a, y, z, a, b, z, a, b, d, 0, 0, 1, 1, color);
            case 1 -> c.quad(s, x, y, z, x, y, d, x, b, d, x, b, z, 0, 0, 1, 1, color);
            case 2 -> c.quad(s, x, b, d, a, b, d, a, b, z, x, b, z, 0, 0, 1, 1, color);
            case 3 -> c.quad(s, x, y, z, a, y, z, a, y, d, x, y, d, 0, 0, 1, 1, color);
            case 4 -> c.quad(s, x, y, d, a, y, d, a, b, d, x, b, d, 0, 0, 1, 1, color);
            default -> c.quad(s, a, y, z, x, y, z, x, b, z, a, b, z, 0, 0, 1, 1, color);
        }
    }

    java.awt.image.BufferedImage nuke(double time, double total, int width, double sight) {
        NukeScene scene = new NukeScene(total, HX, HZ, sight, 77, 1);
        scene.settle((x, y, z) -> at((int) Math.floor(x) + X / 2, (int) Math.floor(y) + LOW, (int) Math.floor(z) + Z / 2) == 0);
        RuinShape shape = new RuinShape(77, HZ);
        Shot shot = scene.camera(time);
        Cizici c = new Cizici(width, width * 9 / 16, shot);
        double[] sky = scene.sky(time);
        double[] low = mix(new double[] {.75, .85, 1}, sky[0], sky[1], sky[2], sky[3]);
        double[] top = mix(new double[] {.47, .65, 1}, sky[0] * .7, sky[1] * .7, sky[2] * .7, sky[3]);
        c.sky(top, low);
        c.fog = low;
        c.fogNear = sight * .8;
        c.fogFar = sight * 2.2;
        double after = scene.after(time);
        double dark = after < 0 ? 1 - .3 * sky[3] * 2 : .72;
        world(c, after > 0 ? ruined(shape, NukeScene.wave(after)) : blocks, new double[] {dark, dark, dark});
        scene.draw(time, shot, c);
        java.awt.image.BufferedImage image = c.image(0, 0, 0);
        hud(1).bomb(new Tahta(image, width / 480.0), scene, time, total, false);
        return image;
    }

    /** Basit bir oyuncu: ten, saç, takım renginde gömlek, koyu pantolon ve demir göğüslük. */
    static void puppet(Cizici c, StageScene.Place at, DancePose pose, int shirt, int who, boolean armour) {
        int[] skins = {0xE0B08A, 0xC98F66, 0x8D5B3C, 0xF0C8A4, 0xA9734C};
        int[] hairs = {0x3A2A1E, 0x1E1A18, 0x7A4A22, 0xC79A4A, 0x5A3020};
        int skin = skins[who % 5];
        int hair = hairs[who % 5];
        double[][][] boxes = {
                {{-4, -8, -4, 4, 0, 4, 0, skin}, {-4.3, -8.3, -4.3, 4.3, -5, 4.3, 0, hair}, {-4.2, -8.2, 0, 4.2, -1.5, 4.25, 0, hair}, {-2.6, -4.2, -4.1, -1.2, -3.2, -4, 0, 0x2A3A6A},
                        {1.2, -4.2, -4.1, 2.6, -3.2, -4, 0, 0x2A3A6A}},
                {{-4, 0, -2, 4, 12, 2, 0, shirt}, {-4.7, -.4, -2.7, 4.7, 10, 2.7, 1, 0xC8CCD2}},
                {{-3, -2, -2, 1, 10, 2, 0, skin}, {-3.1, -2.1, -2.1, 1.1, 3, 2.1, 0, shirt}, {-3.7, -2.7, -2.7, 1.7, 3.6, 2.7, 1, 0xB4B9C0}},
                {{-1, -2, -2, 3, 10, 2, 0, skin}, {-1.1, -2.1, -2.1, 3.1, 3, 2.1, 0, shirt}, {-1.7, -2.7, -2.7, 3.7, 3.6, 2.7, 1, 0xB4B9C0}},
                {{-2, 0, -2, 2, 12, 2, 0, 0x2E3350}, {-2.2, 9, -2.2, 2.2, 12.1, 2.2, 0, 0x3B2C22}},
                {{-2, 0, -2, 2, 12, 2, 0, 0x2E3350}, {-2.2, 9, -2.2, 2.2, 12.1, 2.2, 0, 0x3B2C22}}};
        double[][] joints = {{0, 0, 0}, {0, 0, 0}, {-5, 2, 0}, {5, 2, 0}, {-1.9, 12, 0}, {1.9, 12, 0}};
        double yaw = Math.toRadians(at.yaw() + pose.yaw);
        double scale = .9375 / 16;
        for (int part = 0; part < 6; part++) {
            for (double[] b : boxes[part]) {
                if (b[6] == 1 && !armour) {
                    continue;
                }
                double[][] v = new double[8][];
                for (int i = 0; i < 8; i++) {
                    double[] q = turn(new double[] {b[(i & 1) == 0 ? 0 : 3], b[(i & 2) == 0 ? 1 : 4], b[(i & 4) == 0 ? 2 : 5]}, pose.turn[part]);
                    double x = q[0] + joints[part][0] + pose.shift[part][0];
                    double y = q[1] + joints[part][1] + pose.shift[part][1];
                    double z = q[2] + joints[part][2] + pose.shift[part][2];
                    double lx = x * scale + pose.x;
                    double ly = (24 - y) * scale + pose.y;
                    double lz = -z * scale + pose.z;
                    v[i] = new double[] {at.x() + lx * Math.cos(yaw) - lz * Math.sin(yaw), StageScene.FLOOR + at.y() + ly, at.z() + lx * Math.sin(yaw) + lz * Math.cos(yaw)};
                }
                int[][] faces = {{0, 1, 3, 2}, {5, 4, 6, 7}, {4, 0, 2, 6}, {1, 5, 7, 3}, {4, 5, 1, 0}, {2, 3, 7, 6}};
                double[] mid = new double[3];
                for (double[] q : v) {
                    for (int k = 0; k < 3; k++) {
                        mid[k] += q[k] / 8;
                    }
                }
                for (int[] f : faces) {
                    double[] n = new double[3];
                    for (int k = 0; k < 3; k++) {
                        n[k] = (v[f[0]][k] + v[f[1]][k] + v[f[2]][k] + v[f[3]][k]) / 4 - mid[k];
                    }
                    double len = Math.sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2]);
                    double light = .62 + .3 * Math.max(0, n[1] / len) + .22 * Math.max(0, n[2] / len) + .06 * n[0] / len;
                    int rgb = (int) b[7];
                    int color = 0xFF000000 | (int) Math.min(255, (rgb >> 16 & 255) * light) << 16 | (int) Math.min(255, (rgb >> 8 & 255) * light) << 8
                            | (int) Math.min(255, (rgb & 255) * light);
                    double[] p0 = v[f[0]];
                    double[] p1 = v[f[1]];
                    double[] p2 = v[f[2]];
                    double[] p3 = v[f[3]];
                    c.quad(Painter.Layer.SOLID, p0[0], p0[1], p0[2], p1[0], p1[1], p1[2], p2[0], p2[1], p2[2], p3[0], p3[1], p3[2], 0, 0, 1, 1, color);
                }
            }
        }
    }

    static double[] turn(double[] v, double[] by) {
        double y1 = v[1] * Math.cos(by[0]) - v[2] * Math.sin(by[0]);
        double z1 = v[1] * Math.sin(by[0]) + v[2] * Math.cos(by[0]);
        double x2 = v[0] * Math.cos(by[1]) + z1 * Math.sin(by[1]);
        double z2 = z1 * Math.cos(by[1]) - v[0] * Math.sin(by[1]);
        return new double[] {x2 * Math.cos(by[2]) - y1 * Math.sin(by[2]), x2 * Math.sin(by[2]) + y1 * Math.cos(by[2]), z2};
    }

    java.awt.image.BufferedImage stage(double time, double total, int width, int team, int stars, double bpm, Dance only) {
        StageScene scene = new StageScene(total, team, stars, true, true, 1);
        Shot shot = scene.camera(time);
        Cizici c = new Cizici(width, width * 9 / 16, shot);
        double[] sky = scene.sky();
        c.sky(new double[] {sky[0] * .5, sky[1] * .5, sky[2] * .6}, new double[] {sky[0] * 1.5, sky[1] * 1.4, sky[2] * 1.5});
        c.fog = new double[] {sky[0] * 1.2, sky[1] * 1.2, sky[2] * 1.2};
        c.fogNear = 60;
        c.fogFar = 260;
        double beat = time * bpm / 60;
        Cizici[] wrapped = {c};
        List<Object[]> later = new ArrayList<>();
        // Önce dolu yüzeyler, sonra saydamlar
        scene.draw(time, beat, shot, (layer, x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, u0, v0, u1, v1, argb) -> {
            if (layer == Painter.Layer.SOLID || layer == Painter.Layer.BRIGHT) {
                wrapped[0].quad(layer, x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, u0, v0, u1, v1, argb);
            } else {
                later.add(new Object[] {layer, new double[] {x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3}, new float[] {u0, v0, u1, v1}, argb});
            }
        });
        for (int i = 0; i < scene.places().size(); i++) {
            Dance dance = only != null ? only : Dance.values()[1 + i % 6];
            puppet(c, scene.places().get(i), DancePose.of(dance, beat, i), team, i, i % 3 != 1);
        }
        for (Object[] q : later) {
            double[] v = (double[]) q[1];
            float[] t = (float[]) q[2];
            c.quad((Painter.Layer) q[0], v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8], v[9], v[10], v[11], t[0], t[1], t[2], t[3], (int) q[3]);
        }
        java.awt.image.BufferedImage image = c.image(0, 0, 0);
        List<double[]> heads = new ArrayList<>();
        for (StageScene.Place place : scene.places()) {
            heads.add(new double[] {place.x(), StageScene.FLOOR + place.y() + 2.15, place.z()});
        }
        hud(stars).stage(new Tahta(image, width / 480.0), scene, shot, time, beat, heads);
        return image;
    }

    private static final String[] NAMES = {"Kovaru", "Tizemi", "YildizAvcisi", "Demir42", "gece_kusu", "Bozkir", "Pati", "MaviKaplan", "Lodos", "Orman_7", "Kuzey", "Safak"};

    static ShowHud hud(int stars) {
        int red = 0xD8322B;
        int blue = 0x2F5BD8;
        List<ShowHud.Star> all = new ArrayList<>();
        String[] stats = {"9 öldürme", "214 hasar", "4 kaldırma", "3 tuzak", "", "2 sancak"};
        for (int i = 0; i < stars; i++) {
            all.add(new ShowHud.Star(NAMES[i % 12], 0xFF7068, stats[i % 6]));
        }
        List<ShowHud.Prize> prizes = List.of(new ShowHud.Prize("En çok öldürme", "9", List.of(new ShowHud.Name("Kovaru", red))),
                new ShowHud.Prize("En çok hasar", "214", List.of(new ShowHud.Name("Tizemi", red))),
                new ShowHud.Prize("Hayat kurtaran", "5", List.of(new ShowHud.Name("Lodos", blue), new ShowHud.Name("YildizAvcisi", red))),
                new ShowHud.Prize("Tuzak ustası", "3", List.of(new ShowHud.Name("Demir42", red))),
                new ShowHud.Prize("Sancaktar", "2", List.of(new ShowHud.Name("MaviKaplan", blue))),
                new ShowHud.Prize("Kalkan kıran", "6", List.of(new ShowHud.Name("Bozkir", red))));
        return new ShowHud(new ShowHud.Texts("NÜKLEER BOMBA DÜŞÜYOR", "KIRMIZI TAKIM KAZANDI", 0xFF5A50, "En değerli oyuncu", List.of(new ShowHud.Name("Kovaru", 0xFF7068)),
                "1186 puan", List.of("9 öldürme", "176 hasar", "2 kaldırma"), "Kovaru seçti: Zafer Marşı", all, "RAUNDUN EN İYİLERİ", prizes,
                List.of("Halay", "Zeybek", "Horon", "Kule Dizme", "Zafer", "Poz"), "Dans etmek için 1-6 tuşlarına bas"));
    }

    public static void main(String[] args) throws Exception {
        Cizici.load("src/main/resources/assets/kulesavasi/textures/gosteri");
        Onizleme world = new Onizleme();
        File out = new File(args[1]);
        out.mkdirs();
        int width = Integer.parseInt(args[2]);
        double total = 18;
        switch (args[0]) {
            case "bomba" -> IntStream.range(3, args.length).parallel().forEach(i -> {
                double time = Double.parseDouble(args[i]);
                write(world.nuke(time, total, width, 176), new File(out, "bomba-" + args[i] + ".png"));
            });
            case "bomba-film" -> {
                int rate = Integer.parseInt(args[3]);
                IntStream.range(0, (int) (total * rate)).parallel()
                        .forEach(i -> write(world.nuke(i / (double) rate, total, width, 176), new File(out, String.format("k%04d.png", i))));
            }
            case "sahne-film" -> {
                int rate = Integer.parseInt(args[3]);
                IntStream.range(0, 30 * rate).parallel().forEach(i -> write(world.stage((i + .5) / rate, 30, width, 0xD8322B, 4, 116, null),
                        new File(out, String.format("s%04d.png", i))));
            }
            case "sahne" -> IntStream.range(5, args.length).parallel().forEach(i -> {
                double time = Double.parseDouble(args[i]);
                write(world.stage(time, 30, width, Integer.decode(args[3]), Integer.parseInt(args[4]), 116, null), new File(out, "sahne-" + args[i] + ".png"));
            });
            case "danslar" -> {
                // Her satır bir dans, her sütun yarım vuruş sonrası
                int cell = width / 16;
                java.awt.image.BufferedImage sheet = new java.awt.image.BufferedImage(cell * 16, cell * 9, java.awt.image.BufferedImage.TYPE_INT_RGB);
                double from = Double.parseDouble(args[3]);
                for (Dance dance : Dance.values()) {
                    for (int i = 0; i < 16; i++) {
                        Cizici c = new Cizici(cell, cell * 5 / 4, new Shot(-1.5, StageScene.FLOOR + 1.35, 3.4, 180 + 24, 7, 0, 46));
                        c.sky(new double[] {.8, .85, .9}, new double[] {.7, .75, .8});
                        c.quad(Painter.Layer.SOLID, -9, StageScene.FLOOR, 9, 9, StageScene.FLOOR, 9, 9, StageScene.FLOOR, -9, -9, StageScene.FLOOR, -9, 0, 0, 1, 1, 0xFF8A9080);
                        puppet(c, new StageScene.Place(0, 0, 0, 0), DancePose.of(dance, from + i * .5, 0), 0xD8322B, 0, false);
                        sheet.getGraphics().drawImage(c.image(0, 0, 0), i * cell, dance.ordinal() * cell * 5 / 4, null);
                    }
                }
                write(sheet, new File(out, "danslar.png"));
            }
            case "dans" -> IntStream.range(4, args.length).parallel().forEach(i -> {
                double beat = Double.parseDouble(args[i]);
                Dance dance = Dance.valueOf(args[3]);
                write(world.stage(16 + beat / 2, 30, width, 0xD8322B, 3, 120, dance), new File(out, "dans-" + args[3] + "-" + args[i] + ".png"));
            });
            default -> throw new IllegalArgumentException(args[0]);
        }
    }

    static void write(java.awt.image.BufferedImage image, File file) {
        try {
            ImageIO.write(image, "png", file);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
