package com.cayadev.kulesavasi.client.show;

import com.cayadev.kulesavasi.core.show.Dance;

/**
 * Dansların duruşları. Hareketlerin hepsi bu oyun için yazıldı: halay, zeybek ve horon kendi adımlarından, ötekiler
 * bizden. Oyuncu modelinin dizi ve dirseği olmadığından ayaklar her karede yere oturtulur.
 */
public final class DancePose {
    public static final int HEAD = 0;
    public static final int BODY = 1;
    public static final int RIGHT_ARM = 2;
    public static final int LEFT_ARM = 3;
    public static final int RIGHT_LEG = 4;
    public static final int LEFT_LEG = 5;
    /** Eklemlerin modeldeki yeri; birim pikseldir ve y aşağı doğrudur. */
    private static final double[][] JOINTS = {{0, 0, 0}, {0, 0, 0}, {-5, 2, 0}, {5, 2, 0}, {-1.9, 12, 0}, {1.9, 12, 0}};
    private static final double PI = Math.PI;

    /** Her parça için x, y, z dönüşü, radyan. */
    public final double[][] turn = new double[6][3];
    /** Her parçanın modeldeki yerinden kayması, piksel. */
    public final double[][] shift = new double[6][3];
    /** Bütün gövdenin sahnedeki kayması, blok; y yukarıdır. */
    public double x;
    public double y;
    public double z;
    /** Bütün gövdenin dönüşü, derece. */
    public double yaw;
    /** Zıplama; ayaklar yere oturtulduktan sonra eklenir. */
    private double jump;

    private DancePose() {
    }

    private void set(int part, double rx, double ry, double rz) {
        turn[part][0] = rx;
        turn[part][1] = ry;
        turn[part][2] = rz;
    }

    private void arms(double rx, double rz) {
        set(RIGHT_ARM, rx, 0, rz);
        set(LEFT_ARM, rx, 0, -rz);
    }

    private static double wave(double beats) {
        return Math.sin(beats * 2 * PI);
    }

    /** Vuruşta çöküp kalkan yay, 0 ile 1 arası. */
    private static double bounce(double beat) {
        return .5 - .5 * Math.cos(beat * 2 * PI);
    }

    private static double hop(double part) {
        return part <= 0 || part >= 1 ? 0 : 4 * part * (1 - part);
    }

    /** Vuruş başında hızla yerine oturan geçiş. */
    private static double snap(double beat) {
        double part = beat - Math.floor(beat);
        return 1 - Math.pow(1 - Math.min(1, part * 1.6), 3);
    }

    /** @param beat müziğin başından beri geçen vuruş */
    public static DancePose of(Dance dance, double beat, int person) {
        DancePose p = new DancePose();
        switch (dance) {
            case ALKIS -> p.clap(beat, person);
            case HALAY -> p.halay(beat);
            case ZEYBEK -> p.zeybek(beat, person);
            case HORON -> p.horon(beat);
            case KULE_DIZ -> p.build(beat);
            case ZAFER -> p.victory(beat, person);
            case POZ -> p.pose(beat, person);
        }
        p.settle();
        return p;
    }

    /** Alkış ve yerinde sallanma: hiç tuşa basmayanın hâli. */
    private void clap(double beat, int person) {
        double b = beat + (person % 3) * .04;
        double close = Math.pow(.5 + .5 * Math.cos(b * 2 * PI), 2);
        double sway = wave(b / 2);
        set(HEAD, .05 + .08 * bounce(b), sway * .18, sway * .05);
        set(BODY, .04, sway * .1, sway * .05);
        set(RIGHT_ARM, -1.35 - .12 * close, -.12 - .42 * close, .1);
        set(LEFT_ARM, -1.35 - .12 * close, .12 + .42 * close, -.1);
        double step = Math.max(0, sway);
        double other = Math.max(0, -sway);
        set(RIGHT_LEG, -.12 * step, .06, .07 + .06 * step);
        set(LEFT_LEG, -.12 * other, -.06, -.07 - .06 * other);
        x = sway * .06;
        jump = .035 * bounce(b);
    }

    /** Halay: el ele, sağa üç adım, çök, tekme; sonra geri. Herkes aynı adımı atar. */
    private void halay(double beat) {
        double phrase = (beat % 8 + 8) % 8;
        int count = (int) phrase;
        double part = phrase - count;
        // Dört vuruşta sağa, dört vuruşta sola
        double[] path = {0, .3, .6, .75, .75, .5, .2, 0, 0};
        x = -Shot.mix(path[count], path[count + 1], Shot.smooth(0, .75, part)) + .37;
        double lift = Math.sin(part * PI);
        boolean right = count % 2 == 0;
        double step = count % 4 == 3 ? 0 : lift;
        double kick = count % 4 == 3 ? lift : 0;
        boolean first = count < 4;
        set(RIGHT_LEG, right ? -.55 * step : first ? 0 : -1.05 * kick, 0, .06 + (right ? .16 * step : 0));
        set(LEFT_LEG, right ? 0 : -.55 * step - (first ? 1.05 * kick : 0), 0, -.06 - (right ? 0 : .16 * step));
        // Eller yanda bağlı, vuruşta omuzla birlikte iner kalkar.
        double shoulder = .10 * Math.cos(part * 2 * PI);
        double raise = count % 4 == 3 ? .5 * lift : 0;
        set(RIGHT_ARM, -.35 - raise, 0, .72 + shoulder + raise * .3);
        set(LEFT_ARM, -.35 - raise, 0, -.72 - shoulder - raise * .3);
        set(BODY, .05 + .1 * kick, (first ? 1 : -1) * .14, 0);
        set(HEAD, -.05 + .1 * lift, (first ? .28 : -.28) * (1 - kick), 0);
        jump = .1 * lift * (kick > 0 ? .4 : 1);
    }

    /** Zeybek: kollar kanat gibi açık, ağır dönüş, diz vuruş. */
    private void zeybek(double beat, int person) {
        double phrase = (beat % 16 + 16) % 16;
        yaw = 24 * Math.sin(phrase / 16 * 2 * PI) + (phrase > 8 && phrase < 12 ? 360 * Shot.smooth(8, 12, phrase) : 0);
        double breath = Math.sin(beat / 2 * PI + person * .2);
        double down = Shot.smooth(12, 13, phrase) * (1 - Shot.smooth(14.6, 15.8, phrase));
        double lift = down > 0 ? 0 : Math.max(0, Math.sin(phrase / 4 * 2 * PI));
        double other = down > 0 ? 0 : Math.max(0, -Math.sin(phrase / 4 * 2 * PI));
        // Parmak şıklatır gibi bilekten kısa vuruş
        double flick = .1 * Math.pow(1 - snap(beat), 2);
        set(RIGHT_ARM, -.12 - .2 * breath, 0, 1.72 + .14 * breath + flick - .3 * down);
        set(LEFT_ARM, -.12 + .2 * breath, 0, -1.72 + .14 * breath - flick + .3 * down);
        set(RIGHT_LEG, -.75 * lift - 1.35 * down, 0, .1 + .12 * lift);
        set(LEFT_LEG, -.75 * other + .95 * down, 0, -.1 - .12 * other);
        set(BODY, .02 + .16 * down, 0, .07 * breath);
        set(HEAD, .1 * breath + .25 * down, .3 * Math.sin(phrase / 8 * 2 * PI) * (1 - down), 0);
        z = .1 * down;
    }

    /** Horon: kollar yukarıda, bütün gövde titrer; cümle sonunda öne kapanıp doğrulur. */
    private void horon(double beat) {
        double phrase = (beat % 8 + 8) % 8;
        double shake = wave(beat * 4);
        double bow = Shot.smooth(5, 5.5, phrase) * (1 - Shot.smooth(7.2, 7.9, phrase));
        double quick = wave(beat);
        set(BODY, .06 + .62 * bow, .08 * shake, .045 * shake);
        double up = 2.75 - 2.1 * bow;
        set(RIGHT_ARM, -.18 - .5 * bow + .1 * shake, 0, up + .06 * shake);
        set(LEFT_ARM, -.18 - .5 * bow - .1 * shake, 0, -up + .06 * shake);
        double right = Math.max(0, quick);
        double left = Math.max(0, -quick);
        double kick = phrase >= 3 && phrase < 5 ? 1 : .45;
        set(RIGHT_LEG, -.95 * right * kick, 0, .05);
        set(LEFT_LEG, -.95 * left * kick, 0, -.05);
        set(HEAD, -.08 + .35 * bow, .1 * shake, 0);
        jump = .07 * Math.abs(quick) * (1 - bow);
        z = -.12 * bow;
    }

    /** Kule dizme: yerden blok alır, her vuruşta bir kat yukarı koyar, sonunda tepeye çıkıp sevinir. */
    private void build(double beat) {
        double phrase = (beat % 8 + 8) % 8;
        int level = (int) phrase;
        double part = phrase - level;
        if (level < 6) {
            boolean take = level % 2 == 0;
            double now = snap(part);
            double high = .55 + level / 2 * .75;
            double low = .35;
            double reach = take ? Shot.mix(level == 0 ? 2.6 : high - .75, low, now) : Shot.mix(low, high, now);
            double bend = take ? now : 1 - now;
            double side = level / 2 % 2 == 0 ? 1 : -1;
            set(BODY, .75 * bend, side * .32 * (1 - bend), 0);
            set(RIGHT_ARM, -reach, -.16, .02);
            set(LEFT_ARM, -reach, .16, -.02);
            set(RIGHT_LEG, -.62 * bend, 0, .12 * bend + .05);
            set(LEFT_LEG, .52 * bend, 0, -.12 * bend - .05);
            set(HEAD, .45 * bend - .22 * (reach - .5) * (1 - bend), side * .25 * (1 - bend), 0);
            z = -.18 * bend;
            return;
        }
        double t = phrase - 6;
        double open = Shot.smooth(0, .35, t) * (1 - Shot.smooth(1.7, 2, t));
        double wave = wave(t * 1.5);
        arms(-.3, .12 + (2.35 + .3 * wave) * open);
        double air = hop(t % 1);
        set(RIGHT_LEG, -.2 * air, 0, .3 * air + .04);
        set(LEFT_LEG, .2 * air, 0, -.3 * air - .04);
        set(HEAD, -.35 * open, 0, 0);
        jump = .42 * air;
    }

    /** Zafer: yumruk havada zıplar, sekiz vuruşta bir döner. */
    private void victory(double beat, int person) {
        double phrase = (beat % 8 + 8) % 8;
        double part = beat - Math.floor(beat);
        double air = hop(Shot.smooth(.05, .95, part));
        boolean right = (int) phrase % 2 == 0;
        double pump = 2.35 + .5 * air;
        set(RIGHT_ARM, right ? -.25 : -.5 - .3 * air, 0, right ? pump : .55);
        set(LEFT_ARM, right ? -.5 - .3 * air : -.25, 0, right ? -.55 : -pump);
        set(BODY, .04 - .08 * air, right ? .22 : -.22, 0);
        set(RIGHT_LEG, (right ? .7 : -.55) * air, 0, .06);
        set(LEFT_LEG, (right ? -.55 : .7) * air, 0, -.06);
        set(HEAD, -.2 * air, right ? -.15 : .15, 0);
        yaw = phrase >= 6 ? 360 * Shot.smooth(6, 7.6, phrase) : 0;
        jump = (.34 + .05 * (person % 3)) * air;
    }

    /** Poz: dört vuruşta bir yeni duruş. */
    private void pose(double beat, int person) {
        double at = beat / 4 + person;
        int now = Math.floorMod((int) Math.floor(at), 4);
        double part = Shot.smooth(0, .14, at - Math.floor(at));
        double breath = .03 * wave(beat / 4);
        double[][] a = still(Math.floorMod(now - 1, 4), breath);
        double[][] b = still(now, breath);
        for (int i = 0; i < 6; i++) {
            for (int k = 0; k < 3; k++) {
                turn[i][k] = Shot.mix(a[i][k], b[i][k], part);
            }
        }
        yaw = Shot.mix(a[6][0], b[6][0], part);
        jump = .16 * hop(part);
    }

    private static double[][] still(int kind, double breath) {
        return switch (kind) {
            // Bir yumruk gökte
            case 0 -> new double[][] {{-.3, -.25, 0}, {-.06, .2, .04}, {-.2, 0, 2.85 + breath}, {.25, 0, -.62}, {-.25, 0, .16}, {.22, 0, -.16}, {-14}};
            // Kollar iki yanda güç gösterisi
            case 1 -> new double[][] {{0, .4, 0}, {.02, 0, 0}, {-.3, 0, 2.35 + breath}, {-.3, 0, -2.35 - breath}, {0, .1, .2}, {0, -.1, -.2}, {0}};
            // Yan durup kameraya işaret
            case 2 -> new double[][] {{.02, -.5, 0}, {.04, -.35, 0}, {-1.5 + breath, .35, 0}, {.35, 0, -.35}, {-.35, 0, .1}, {.3, 0, -.1}, {28}};
            // Selam: bir kol göğüste, hafif öne eğik
            default -> new double[][] {{.35, 0, 0}, {.32, 0, 0}, {-.95, -.75, 0}, {.1, 0, -.9 - breath}, {-.12, 0, .06}, {.28, 0, -.06}, {-8}};
        };
    }

    /** Kolları ve bacakları dönen gövdeye bağlar, en alçak ayağı yere oturtur. */
    private void settle() {
        double low = 0;
        for (int i = RIGHT_ARM; i <= LEFT_LEG; i++) {
            double[] at = rotate(JOINTS[i], turn[BODY]);
            for (int k = 0; k < 3; k++) {
                shift[i][k] = at[k] - JOINTS[i][k];
            }
            if (i >= RIGHT_LEG) {
                double c = Math.cos(turn[i][0]) * Math.cos(turn[i][2]);
                double foot = at[1] + 12 * c + 2 * Math.abs(Math.sin(turn[i][0])) + 2 * Math.abs(Math.sin(turn[i][2]));
                low = Math.max(low, foot);
            }
        }
        // Gövde öne eğilince ağırlık ayakların üstünde kalsın
        double hips = (shift[RIGHT_LEG][2] + shift[LEFT_LEG][2]) / 2;
        y = (low - 24) / 16 + jump;
        z += hips / 16 * .6;
    }

    /** Model parçaları önce x, sonra y, sonra z çevresinde döner. */
    static double[] rotate(double[] v, double[] by) {
        double cx = Math.cos(by[0]);
        double sx = Math.sin(by[0]);
        double cy = Math.cos(by[1]);
        double sy = Math.sin(by[1]);
        double cz = Math.cos(by[2]);
        double sz = Math.sin(by[2]);
        double y1 = v[1] * cx - v[2] * sx;
        double z1 = v[1] * sx + v[2] * cx;
        double x2 = v[0] * cy + z1 * sy;
        double z2 = z1 * cy - v[0] * sy;
        return new double[] {x2 * cz - y1 * sz, x2 * sz + y1 * cz, z2};
    }

    /** Dans değişince iki duruş arasında yumuşak geçiş. */
    public static DancePose blend(DancePose a, DancePose b, double part) {
        if (part >= 1) {
            return b;
        }
        DancePose p = new DancePose();
        double s = Shot.smooth(0, 1, part);
        for (int i = 0; i < 6; i++) {
            for (int k = 0; k < 3; k++) {
                p.turn[i][k] = Shot.mix(a.turn[i][k], b.turn[i][k], s);
                p.shift[i][k] = Shot.mix(a.shift[i][k], b.shift[i][k], s);
            }
        }
        p.x = Shot.mix(a.x, b.x, s);
        p.y = Shot.mix(a.y, b.y, s);
        p.z = Shot.mix(a.z, b.z, s);
        p.yaw = a.yaw + (((b.yaw - a.yaw) % 360 + 540) % 360 - 180) * s;
        return p;
    }
}
