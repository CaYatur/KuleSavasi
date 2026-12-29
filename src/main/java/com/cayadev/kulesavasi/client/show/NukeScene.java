package com.cayadev.kulesavasi.client.show;

import com.cayadev.kulesavasi.client.show.Painter.Layer;
import java.util.Arrays;

/**
 * Bomba sahnesi. Her şey yalnız zamana bağlı hesaplanır; sonradan gelen de aynı anı görür ve hiçbir şey dünyada durmaz.
 *
 * <pre>
 * 0    - 0.22  yerden göğe bakış, sirenler, uzakta düşen bomba
 * 0.22 - 0.36  bombanın yanı başından aşağı bakış
 * 0.36 - 0.48  uzaktan son metreler
 * 0.48 - 0.80  patlama, şok dalgası, mantar bulutu
 * 0.80 - 1     yıkıntının içinden buluta bakış, külle kararma
 * </pre>
 */
public final class NukeScene {
    static final double SKY = .22;
    static final double RIDE = .36;
    public static final double BOOM = .48;
    static final double LOW = .80;
    private static final double START_HEIGHT = 172;
    /** Yapıların ve dış duvarın çıkabildiği yükseklik. */
    private static final double TOP = 65;

    /** Kameranın durabileceği boş yer sorusu. */
    public interface Space {
        boolean free(double x, double y, double z);
    }

    private final double seconds;
    private final double reach;
    private final double far;
    private final double near;
    private double corner;
    private final boolean alongX;
    private final int seed;
    private final double detail;
    private double lowY = 6;
    private double endY = 9;
    private double endX;
    private double endZ;

    // Dumanlar uzaktan yakına çizilir; diziler her karede yeniden kullanılır.
    private static final int MOST = 1400;
    private final double[] puffs = new double[MOST * 7];
    private final int[] colors = new int[MOST];
    private final int[] cells = new int[MOST];
    private final long[] order = new long[MOST];
    private int count;
    private Shot eye;
    private double[] front;

    /**
     * @param halfX  arenanın ortadan kenara x uzaklığı
     * @param sight  oyuncunun görebildiği uzaklık, blok
     * @param detail duman sıklığı, 0.35 ile 1 arası
     */
    public NukeScene(double seconds, double halfX, double halfZ, double sight, int seed, double detail) {
        this.seconds = seconds;
        this.alongX = halfX >= halfZ;
        this.reach = Math.min(halfX, halfZ);
        double wide = Math.min(Math.sqrt(halfX * halfX + halfZ * halfZ) * .92, 104);
        this.far = Math.clamp(wide + 42, 76, Math.max(84, sight * .85));
        this.near = Math.min(wide, far);
        this.corner = Math.atan2(halfZ, halfX) - .05;
        this.seed = seed;
        this.detail = Math.clamp(detail, .3, 1);
        this.endX = alongX ? 0 : reach * .82;
        this.endZ = alongX ? reach * .82 : 0;
    }

    /** Alçak kameraları blokların içinden çıkarır. */
    public void settle(Space space) {
        lowY = clear(space, lowX(0), 6, lowZ(0));
        endY = clear(space, endX, 9, endZ);
        // Bombanın düştüğü yeri en iyi gören köşe seçilir.
        double first = corner;
        int best = -1;
        for (double turn : new double[] {first, Math.PI - first, Math.PI + first, -first}) {
            int seen = 0;
            for (int aim = 0; aim < 5; aim++) {
                seen += sees(space, Math.cos(turn) * near, TOP + 12, Math.sin(turn) * near, 6 + aim * 9) ? 1 : 0;
            }
            if (seen > best) {
                best = seen;
                corner = turn;
            }
        }
    }

    private static boolean sees(Space space, double x, double y, double z, double aim) {
        for (int i = 2; i < 96; i++) {
            double part = i / 100.0;
            if (!space.free(x * (1 - part), Shot.mix(y, aim, part), z * (1 - part))) {
                return false;
            }
        }
        return true;
    }

    private static double clear(Space space, double x, double from, double z) {
        for (double y = from; y < 90; y++) {
            boolean free = true;
            for (int i = 0; i < 27 && free; i++) {
                free = space.free(x + (i % 3 - 1) * 1.6, y + i / 3 % 3 - 1, z + (i / 9 - 1) * 1.6);
            }
            if (free) {
                return y;
            }
        }
        return 90;
    }

    public double boomAt() {
        return seconds * BOOM;
    }

    /** Patlamadan beri geçen süre; önce eksi. */
    public double after(double time) {
        return time - boomAt();
    }

    /** Şok dalgasının yarıçapı. */
    public static double wave(double after) {
        return after <= 0 ? 0 : 12 + 62 * Math.pow(after, .86);
    }

    double bombHeight(double time) {
        double part = Math.clamp(time / boomAt(), 0, 1);
        return START_HEIGHT * (1 - part) + 7 * part;
    }

    // --- Kamera

    private double lowX(double time) {
        return alongX ? 2 : -reach * .8 + time * .7;
    }

    private double lowZ(double time) {
        return alongX ? -reach * .8 + time * .7 : 2;
    }

    public Shot camera(double time) {
        double part = time / seconds;
        double height = bombHeight(time);
        Shot shot;
        if (part < SKY) {
            double tilt = Shot.smooth(.02, SKY * .8, part);
            Shot ground = Shot.look(lowX(time), lowY, lowZ(time), 0, 12, 0, 74);
            Shot sky = Shot.look(lowX(time), lowY, lowZ(time), 0, height, 0, 58);
            shot = Shot.between(ground, sky, tilt);
            shot = shot.shaken(Math.sin(time * 1.7) * .3, Math.sin(time * 2.3) * .25, 0);
        } else if (part < RIDE) {
            double ride = (part - SKY) / (RIDE - SKY);
            double turn = .35 + ride * 1.05;
            double away = 24 - ride * 3;
            shot = Shot.look(Math.cos(turn) * away, height + 15 - ride * 3, Math.sin(turn) * away, 0, height - 3.5, 0, 70);
            shot = shot.shaken(Math.sin(time * 31) * .2, Math.sin(time * 27) * .2, Math.sin(time * 2) * 2.5);
        } else if (part < LOW) {
            // Yapıların üstünde, arenanın köşesinde durur; duvarlar yıkılınca geri çekilir.
            double after = after(time);
            double pull = Shot.smooth(.9, seconds * (LOW - BOOM), after);
            double turn = corner + (part - RIDE) * .6;
            double back = Math.min(far, near + Math.max(0, far - near) * pull);
            double x = Math.cos(turn) * back;
            double z = Math.sin(turn) * back;
            double follow = after < 0 ? Shot.mix(height * .5, 16, Shot.smooth(RIDE, BOOM, part)) : 16 + 30 * Shot.smooth(.2, 4.5, after);
            shot = Shot.look(x, TOP + 12 - 15 * pull, z, 0, follow, 0, after < 0 ? 74 : 74 + 4 * pull);
            double shake = shake(after, Math.sqrt(x * x + z * z));
            shot = shot.shaken(Math.sin(time * 41) * shake, Math.sin(time * 47 + 1) * shake, Math.sin(time * 37 + 2) * shake * .8);
        } else {
            double end = (part - LOW) / (1 - LOW);
            shot = Shot.look(endX + end * 3, endY + end * 2.5, endZ, 0, 44 + end * 14, 0, 86 - end * 4);
            double shake = .22 * (1 - end * .6);
            shot = shot.shaken(Math.sin(time * 23) * shake, Math.sin(time * 29 + 1) * shake, Math.sin(time * 1.3) * .8);
        }
        return shot;
    }

    /** Patlamada kısa, dalga kameraya varınca güçlü sarsıntı. */
    private static double shake(double after, double away) {
        if (after < 0) {
            return 0;
        }
        double arrive = Math.pow(Math.max(0, away - 12) / 62, 1 / .86);
        double hit = after - arrive;
        return .5 * Math.exp(-after * 1.5) + (hit > 0 ? 1.9 * Math.exp(-hit * 1.35) : 0) + .12 * Math.exp(-after * .3);
    }

    // --- Ekran

    /** Beyaz patlama ışığı, 0 ile 1 arası. {@code soft} parlak ışığa duyarlı olanlar içindir. */
    public double flash(double time, boolean soft) {
        double after = after(time);
        double end = Shot.smooth(seconds - .55, seconds, time);
        if (after < 0) {
            return end;
        }
        // Tek bir ışık; yanıp sönme yoktur.
        double rise = Math.min(1, after / (soft ? .9 : .06));
        double light = soft ? .3 * rise * Math.exp(-Math.max(0, after - .9) * 1.3) : rise * Math.min(1, Math.exp(-(after - .22) * 2.1));
        return Math.max(light, end * (soft ? .8 : 1));
    }

    /** Göğün patlama rengine dönüşü: kırmızı, yeşil, mavi ve kapsama. */
    public double[] sky(double time) {
        double after = after(time);
        if (after < 0) {
            double dim = .5 * Shot.smooth(0, seconds * SKY, time);
            return new double[] {.42, .30, .30, dim};
        }
        double cool = Shot.smooth(.4, 5.5, after);
        return new double[] {Shot.mix(1, .40, cool), Shot.mix(.72, .27, cool), Shot.mix(.42, .20, cool), .5 + .42 * Math.min(1, after * 3)};
    }

    // --- Çizim

    public void draw(double time, Shot camera, Painter paint) {
        eye = camera;
        front = camera.forward();
        count = 0;
        double after = after(time);
        if (after < 0) {
            bomb(time, paint);
        } else {
            debris(after, paint);
            stem(after);
            cap(after);
            fireball(after);
            surge(after);
            rings(after, paint);
            if (time / seconds >= LOW - .05) {
                ash(time);
            }
        }
        flush(paint);
        if (after >= 0) {
            glow(after, paint);
        }
    }

    private void bomb(double time, Painter paint) {
        double height = bombHeight(time);
        double spin = time * .35;
        double sway = Math.sin(time * 1.1) * .05;
        Bomb.draw(paint, height, spin, sway);
        // Kuyruktan çıkan ince iz
        int trail = (int) (46 * detail);
        for (int i = 0; i < trail; i++) {
            double age = (i + time * 9 % 1) / 9;
            double y = height + 8 + age * 17.5;
            double wide = .8 + age * 1.3;
            puff(wave(i, 1) * age * 1.4, y, wave(i, 2) * age * 1.4, wide, wave(i, 3), shade(.86, .55 * Math.exp(-age * .5)), i);
        }
        // Yerden bakınca gövdenin parıltısı
        if (time / seconds < SKY) {
            double pulse = .5 + .5 * Math.sin(time * 6);
            spot(paint, 0, height - 7, 0, 7 + 2 * pulse, 0xFFB060, .35 + .25 * pulse);
        }
    }

    private double wave(int i, int kind) {
        return Noise.at(seed + kind, i, 7) * 2 - 1;
    }

    /** Bulutun tepesinin yüksekliği. */
    private static double rise(double after) {
        return 9 + 90 * (1 - Math.exp(-after / 3.1));
    }

    private static double spread(double after) {
        return 7 + 31 * (1 - Math.exp(-after / 2.7));
    }

    private static double thick(double after) {
        return 8 + 13 * (1 - Math.exp(-after / 3.2));
    }

    private void fireball(double after) {
        double life = 1 - Shot.smooth(1.5, 4.2, after);
        if (life <= 0) {
            return;
        }
        double radius = 27 * (1 - Math.exp(-after * 3.4)) * (1 - .35 * Shot.smooth(1, 4, after));
        double center = Shot.mix(6, rise(after) - 6, Shot.smooth(.5, 2.8, after));
        int many = (int) (190 * detail);
        for (int i = 0; i < many; i++) {
            double up = 1 - 2 * (i + .5) / many;
            double turn = i * 2.39996 + after * (.25 + .3 * wave(i, 11));
            double flat = Math.sqrt(1 - up * up);
            double r = radius * (.72 + .3 * Noise.at(seed, i, 12));
            double heat = 1.08 - after * .26 - .22 * Noise.at(seed, i, 13);
            burning(Math.cos(turn) * flat * r, center + up * r * .86, Math.sin(turn) * flat * r, radius * (.42 + .16 * Noise.at(seed, i, 14)),
                    wave(i, 15), heat, 1, .96 * life, i);
        }
    }

    private void cap(double after) {
        double born = Shot.smooth(.7, 2.2, after);
        if (born <= 0) {
            return;
        }
        double height = rise(after);
        double ring = spread(after);
        double tube = thick(after);
        int many = (int) (430 * detail);
        double roll = 1.5 * Math.pow(after, .72);
        double size = tube * .62 / Math.sqrt(Math.max(.55, detail));
        for (int i = 0; i < many; i++) {
            double turn = i * 2.39996 + .05 * after;
            // Halka içten yukarı, dıştan aşağı döner.
            double swirl = Noise.at(seed, i, 21) * Math.PI * 2 + roll;
            double r = tube * (.62 + .42 * Noise.at(seed, i, 22));
            double lump = 1 + .16 * Math.sin(turn * 5 + i % 7) + .1 * Math.sin(turn * 9);
            double out = ring + Math.cos(swirl) * r * -1 * lump;
            double y = height + Math.sin(swirl) * r * .84;
            boolean dome = i % 4 == 0;
            if (dome) {
                // Tepeyi dolduran kubbe
                double k = Math.sqrt(Noise.at(seed, i, 23));
                out = (ring + tube * .35) * k;
                y = height + tube * (.95 - .55 * k * k) + 2 * Math.sin(turn * 3 + after * .4);
            }
            double above = Math.clamp((y - height) / tube, -1, 1);
            double inner = Math.clamp(1 - out / (ring + tube), 0, 1);
            // İçi ve altı uzun süre kor kalır.
            double heat = 1 - after * .118 + inner * .4 - above * .3 - .15 * Noise.at(seed, i, 24);
            double lit = .60 + .30 * above + .1 * Noise.at(seed, i, 25);
            burning(Math.cos(turn) * out, y, Math.sin(turn) * out, size * (.8 + .5 * Noise.at(seed, i, 26)), wave(i, 27) + Math.sin(after * .3 + i) * .12,
                    heat, lit, .97 * born, i);
        }
    }

    private void stem(double after) {
        double born = Shot.smooth(.8, 2, after);
        if (born <= 0) {
            return;
        }
        double top = rise(after) - thick(after) * .3;
        int many = (int) (240 * detail);
        for (int i = 0; i < many; i++) {
            double part = (Noise.at(seed, i, 31) + after * .085) % 1;
            double y = part * top;
            double turn = i * 2.39996 + after * .55 + part * 3;
            double wide = 6.2 + 3.2 * Math.exp(-y / 7) * 2.4 + 5 * Math.pow(part, 5) + 1.2 * Math.sin(part * 14 - after * 2);
            double r = wide * (.45 + .6 * Noise.at(seed, i, 32));
            double heat = .86 - after * .085 - .34 * Noise.at(seed, i, 33) + .22 * part - .12 * (r / wide);
            double lit = .46 + .2 * Noise.at(seed, i, 34) + .12 * part;
            double ends = Shot.smooth(0, .05, part) * (1 - Shot.smooth(.94, 1, part));
            burning(Math.cos(turn) * r, y, Math.sin(turn) * r, 6.4 * (.8 + .5 * Noise.at(seed, i, 35)), wave(i, 36), heat, lit, .95 * born * ends, i);
        }
    }

    /** Yere yayılan toz duvarı. */
    private void surge(double after) {
        double front = wave(after);
        double most = reach * 2.3 + 34;
        double radius = front < most ? front : most + (front - most) * .12;
        double fade = (1 - .72 * Shot.smooth(3.4, 8.5, after)) * Math.min(1, after * 3);
        int many = (int) (330 * detail);
        for (int i = 0; i < many; i++) {
            double lag = Noise.at(seed, i, 41);
            boolean edge = i % 3 != 0;
            double r = edge ? radius * (1 - .17 * lag) : radius * (.25 + .6 * lag);
            double turn = i * 2.39996 + wave(i, 42) * .05;
            double tall = edge ? 7 + 5 * Math.min(1, after / 2) : 3.5;
            double y = tall * (.15 + .85 * Noise.at(seed, i, 43)) * (1 + .25 * Math.sin(turn * 11));
            double heat = edge ? .74 - after * .42 - .3 * lag : .62 - after * .16 - .3 * lag;
            double lit = .62 + .18 * Noise.at(seed, i, 44);
            burning(Math.cos(turn) * r, y, Math.sin(turn) * r, (edge ? 6.5 + radius * .05 : 7) * (.8 + .5 * Noise.at(seed, i, 45)), wave(i, 46),
                    heat, lit, (edge ? .86 : .62) * fade, i);
        }
    }

    /** Yıkıntıdan bakarken yakından geçen kül ve kıvılcım. */
    private void ash(double time) {
        int many = (int) (150 * detail);
        for (int i = 0; i < many; i++) {
            double box = 26;
            double x = eye.x() + ((Noise.at(seed, i, 51) * box + time * (1.2 + wave(i, 52))) % box + box) % box - box / 2;
            double y = eye.y() + 9 - (Noise.at(seed, i, 53) * 18 + time * (1.6 + Noise.at(seed, i, 54) * 1.6)) % 18;
            double z = eye.z() + ((Noise.at(seed, i, 55) * box + Math.sin(time + i)) % box + box) % box - box / 2;
            boolean spark = i % 4 == 0;
            puff(x, y, z, spark ? .07 : .075, time + i, spark ? 0xFFFFC060 : 0xC0A8A09C, spark ? 4 : 0);
        }
    }

    /** Patlamayla savrulan duvar parçaları. */
    private void debris(double after, Painter paint) {
        if (after > 6) {
            return;
        }
        int many = (int) (120 * Math.max(.5, detail));
        for (int i = 0; i < many; i++) {
            double born = .05 + .35 * Noise.at(seed, i, 61);
            double t = after - born;
            if (t <= 0) {
                continue;
            }
            double turn = Noise.at(seed, i, 62) * Math.PI * 2;
            double speed = 14 + 30 * Noise.at(seed, i, 63);
            double lift = 22 + 26 * Noise.at(seed, i, 64);
            double from = 6 + 16 * Noise.at(seed, i, 65);
            double y = 1 + lift * t - 9.5 * t * t;
            if (y < -1) {
                continue;
            }
            double r = from + speed * t * (1 - t * .05);
            double x = Math.cos(turn) * r;
            double z = Math.sin(turn) * r;
            double size = .5 + 1.15 * Noise.at(seed, i, 66);
            int rock = Noise.at(seed, i, 67) < .3 ? 0x6B3B24 : Noise.at(seed, i, 67) < .6 ? 0x4A4642 : 0x35302E;
            Boxes.turning(paint, x, y, z, size, t * (2 + 4 * Noise.at(seed, i, 68)), i, rock);
            for (int k = 1; k <= 3; k++) {
                double b = t - k * .09;
                if (b > 0 && i % 2 == 0) {
                    double br = from + speed * b * (1 - b * .05);
                    burning(Math.cos(turn) * br, 1 + lift * b - 9.5 * b * b, Math.sin(turn) * br, size * (1.1 + k * .35), i + k,
                            .7 - b * .5 - k * .1, .4, .55 - k * .12, i);
                }
            }
        }
    }

    /** Havada açılan yoğuşma halkaları ve yerdeki parlak dalga. */
    private void rings(double after, Painter paint) {
        double front = wave(after);
        double glow = 1 - Shot.smooth(.3, 2.2, after);
        if (glow > 0) {
            band(paint, front, .35, front + 2.5, 9 + front * .05, 0xFFE6B0, .55 * glow, Layer.GLOW);
        }
        for (int i = 0; i < 2; i++) {
            double t = after - .55 - i * .5;
            double life = Shot.smooth(0, .3, t) * (1 - Shot.smooth(1.4, 3.4, t));
            if (life > 0) {
                double r = 26 + 30 * Math.pow(t, .8);
                double y = (i == 0 ? .52 : .78) * rise(after) + 3;
                int many = (int) (84 * detail);
                for (int k = 0; k < many; k++) {
                    double turn = (k + .5 * i) * Math.PI * 2 / many;
                    puff(Math.cos(turn) * r, y + wave(k, 71 + i) * 2.2, Math.sin(turn) * r, 7.5 + r * .06, wave(k, 73), shade(.95, .15 * life), k);
                }
            }
        }
    }

    private void band(Painter paint, double r0, double y0, double r1, double y1, int rgb, double alpha, Layer layer) {
        int parts = 72;
        int color = (int) (255 * Math.clamp(alpha, 0, 1)) << 24 | rgb;
        for (int i = 0; i < parts; i++) {
            double a = i * Math.PI * 2 / parts;
            double b = (i + 1) * Math.PI * 2 / parts;
            paint.quad(layer, Math.cos(a) * r0, y0, Math.sin(a) * r0, Math.cos(b) * r0, y0, Math.sin(b) * r0,
                    Math.cos(b) * r1, y1, Math.sin(b) * r1, Math.cos(a) * r1, y1, Math.sin(a) * r1, Atlas.FADE[0], Atlas.FADE[1], Atlas.FADE[2], Atlas.FADE[3], color);
        }
    }

    private void glow(double after, Painter paint) {
        double hot = Math.exp(-after * .75);
        double y = Shot.mix(8, rise(after), Shot.smooth(.5, 2.8, after));
        spot(paint, 0, y, 0, 60 + 60 * Math.min(1, after * 2), 0xFFC878, .85 * hot);
        spot(paint, 0, y, 0, 26 + 20 * Math.min(1, after * 2), 0xFFF4D8, Math.min(1, 1.2 * Math.exp(-after * 1.3)));
        // Bulutun altında uzun süre kalan kor
        double ember = Shot.smooth(1.2, 3, after) * Math.exp(-after * .16);
        spot(paint, 0, rise(after) - thick(after) * .8, 0, 30, 0xFF7A28, .34 * ember);
        spot(paint, 0, 3, 0, 34, 0xFF6A20, .36 * ember);
    }

    private void spot(Painter paint, double x, double y, double z, double size, int rgb, double alpha) {
        if (alpha < .01) {
            return;
        }
        double[] r = eye.right();
        double[] u = eye.up();
        // Leke, bulutun önünde kalsın diye biraz göze çekilir.
        double dx = eye.x() - x;
        double dy = eye.y() - y;
        double dz = eye.z() - z;
        double away = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double pull = Math.min(away * .35, 42) / Math.max(1, away);
        x += dx * pull;
        y += dy * pull;
        z += dz * pull;
        size *= 1 - pull;
        billboard(paint, Layer.GLOW, x, y, z, r, u, size, 0, 1, 0, (int) (255 * Math.min(1, alpha)) << 24 | rgb, Atlas.GLOW);
    }

    private void puff(double x, double y, double z, double size, double turn, int argb, int variant) {
        if (count >= MOST || argb >>> 24 < 3) {
            return;
        }
        double depth = (x - eye.x()) * front[0] + (y - eye.y()) * front[1] + (z - eye.z()) * front[2];
        if (depth < -size) {
            return;
        }
        int at = count * 7;
        puffs[at] = x;
        puffs[at + 1] = y;
        puffs[at + 2] = z;
        puffs[at + 3] = size;
        puffs[at + 4] = turn;
        colors[count] = argb;
        cells[count] = variant;
        double dx = x - eye.x();
        double dy = y - eye.y();
        double dz = z - eye.z();
        long away = (long) ((dx * dx + dy * dy + dz * dz) * 256);
        order[count] = Long.MAX_VALUE - (away << 12) & ~4095L | count;
        count++;
    }

    private void flush(Painter paint) {
        Arrays.sort(order, 0, count);
        double[] r = eye.right();
        double[] u = eye.up();
        for (int i = 0; i < count; i++) {
            int k = (int) (order[i] & 4095);
            int at = k * 7;
            double turn = puffs[at + 4] * .55;
            double depth = (puffs[at] - eye.x()) * front[0] + (puffs[at + 1] - eye.y()) * front[1] + (puffs[at + 2] - eye.z()) * front[2];
            // Kameraya değen duman ekranı bir anda kapatmaz, saydamlaşır.
            double near = Math.clamp((depth + puffs[at + 3] * .2) / (puffs[at + 3] * 1.1 + .4), 0, 1);
            int alpha = (int) ((colors[k] >>> 24) * near);
            if (alpha > 2) {
                billboard(paint, Layer.PUFF, puffs[at], puffs[at + 1], puffs[at + 2], r, u, puffs[at + 3], turn, Math.cos(turn), Math.sin(turn),
                        alpha << 24 | colors[k] & 0xFFFFFF, cells[k]);
            }
        }
    }

    static void billboard(Painter paint, Layer layer, double x, double y, double z, double[] r, double[] u, double size, double turn, double c, double s,
                          int argb, int cell) {
        double ax = (r[0] * c + u[0] * s) * size;
        double ay = (r[1] * c + u[1] * s) * size;
        double az = (r[2] * c + u[2] * s) * size;
        double bx = (u[0] * c - r[0] * s) * size;
        double by = (u[1] * c - r[1] * s) * size;
        double bz = (u[2] * c - r[2] * s) * size;
        float[] uv = layer == Layer.PUFF ? Atlas.puff(cell) : Atlas.cell(cell);
        paint.quad(layer, x - ax - bx, y - ay - by, z - az - bz, x + ax - bx, y + ay - by, z + az - bz,
                x + ax + bx, y + ay + by, z + az + bz, x - ax + bx, y - ay + by, z - az + bz, uv[0], uv[1], uv[2], uv[3], argb);
    }

    private static int shade(double light, double alpha) {
        int l = (int) (255 * Math.clamp(light, 0, 1));
        return (int) (255 * Math.clamp(alpha, 0, 1)) << 24 | l << 16 | (int) (l * .985) << 8 | (int) (l * .96);
    }

    /** Dumanın üstüne, ısısı kadar ateş biner; soğudukça yalnız duman kalır. */
    private void burning(double x, double y, double z, double size, double turn, double heat, double light, double alpha, int variant) {
        heat = Math.clamp(heat, 0, 1.1);
        double flame = Shot.smooth(.12, .5, heat);
        if (flame < .97) {
            // Soğuyan duman koyu başlar, sonra göğün rengini alır.
            double l = light * (1 - .5 * flame);
            int smoke = 0xFF000000 | (int) (Math.clamp(l * .86, 0, 1) * 255) << 16 | (int) (Math.clamp(l * .77, 0, 1) * 255) << 8 | (int) (Math.clamp(l * .72, 0, 1) * 255);
            puff(x, y, z, size, turn, (int) (255 * Math.clamp(alpha, 0, 1)) << 24 | smoke & 0xFFFFFF, variant & 3);
        }
        if (flame > .02) {
            double white = Shot.smooth(.62, 1.05, heat);
            double strong = .55 + .45 * Shot.smooth(.15, .6, heat);
            int r = (int) (255 * strong);
            int g = (int) (Shot.mix(178, 250, white) * strong);
            int b = (int) (Shot.mix(74, 220, white) * strong);
            puff(x, y, z, size * 1.01, turn, (int) (255 * Math.clamp(alpha * flame, 0, 1)) << 24 | r << 16 | g << 8 | b, 4 + (variant & 3));
        }
    }
}
