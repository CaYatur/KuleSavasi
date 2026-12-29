package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.core.gun.Attachment.Optic;
import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.core.gun.GunState;
import com.cayadev.kulesavasi.core.gun.ReloadTimeline;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Bir karede silahın, hareketli parçaların ve iki elin yeri. Oyuna bağlı değildir: aynı girdi hep aynı pozu verir,
 * bu yüzden pozlar oyunu açmadan çizilip bakılabilir.
 */
final class GunPose {
    /** Bir model biriminin blok karşılığı. */
    static final float UNIT = 0.027F;

    /** Animasyon motorunun her karede doldurduğu girdiler. */
    static final class View {
        Gun gun;
        GunState state;
        /** Nişana geçiş, yumuşatılmış 0..1. */
        float ads;
        float sprint;
        /** Silahı çekme: 1 aşağıda, 0 elde. */
        float draw;
        /** İnceleme ilerlemesi 0..1, yoksa 0. */
        float inspect;
        float kickBack, kickUp, kickPitch, kickYaw, kickRoll;
        float swayX, swayY, bobX, bobY, bobRoll, land, breathX, breathY;
        /** Kendi kendine çalışan sürgünün geri konumu 0..1. */
        float action;
        /** Pompa veya sürgü kolu hareketi 0..1, yoksa -1. */
        float cycle = -1;
        /** Doldurma ilerlemesi 0..1, yoksa -1. */
        float reload = -1;
        boolean tactical;
        /** Pompalıda sıradaki fişeğin ilerlemesi 0..1. */
        float shell;
        /** Pompalıda doldurma pozuna giriş 0..1. */
        float shellHold;
        /** Doldurmanın gerçek süresi, saniye; darbelerin hızını ayarlar. */
        float reloadSeconds = 2;
        float trigger;
        boolean empty;
        int rounds;
        float flash;
        float flashSpin;
        boolean leftHanded;
    }

    Mat gun = Mat.ID;
    final Map<String, Mat> moved = new HashMap<>();
    final Set<String> hidden = new HashSet<>();
    Mat right = Mat.ID;
    Mat left = Mat.ID;
    Hands.Shape rightShape = Hands.Shape.GRIP;
    Hands.Shape leftShape = Hands.Shape.CUP;
    /** Dirsekler, göz uzayında (blok). */
    float[] rightElbow;
    float[] leftElbow;
    /** Namlu ucu, silah biriminde. */
    float[] muzzle;
    float opticY;
    float opticZ;

    private final View v;
    private final GunModels.Model model;
    private final Gun g;

    // Doldurmanın silahı oynatması
    private float rx, ry, rz, rPitch, rYaw, rRoll;

    private GunPose(View view) {
        this.v = view;
        this.g = view.gun;
        this.model = GunModels.of(view.gun);
    }

    static GunPose of(View view) {
        GunPose pose = new GunPose(view);
        pose.build();
        return pose;
    }

    static float ease(float t) {
        float c = Math.clamp(t, 0F, 1F);
        return c * c * (3 - 2 * c);
    }

    /** t'nin [from, to] aralığındaki yumuşak ilerlemesi. */
    static float ramp(float t, float from, float to) {
        return to <= from ? (t >= to ? 1 : 0) : ease((t - from) / (to - from));
    }

    private static float mix(float a, float b, float t) {
        return a + (b - a) * t;
    }

    /** Anahtar kareler: {zaman, x, y, z, dönüşX, dönüşY, dönüşZ}. Aralar yumuşak geçer. */
    private static Mat track(float t, float[]... keys) {
        float[] a = keys[0];
        float[] b = keys[0];
        for (float[] key : keys) {
            b = key;
            if (key[0] >= t) {
                break;
            }
            a = key;
        }
        float k = b[0] <= a[0] ? 1 : ease((t - a[0]) / (b[0] - a[0]));
        return Mat.ID.move(mix(a[1], b[1], k), mix(a[2], b[2], k), mix(a[3], b[3], k))
                .rotY(mix(a[5], b[5], k)).rotX(mix(a[4], b[4], k)).rotZ(mix(a[6], b[6], k));
    }

    private static float[] key(double t, double x, double y, double z, double rx, double ry, double rz) {
        return new float[] {(float) t, (float) x, (float) y, (float) z, (float) rx, (float) ry, (float) rz};
    }

    /** Bir olayın ardından sönen darbe, 1'den 0'a. */
    private float thud(double at) {
        float seconds = (v.reload - (float) at) * v.reloadSeconds;
        return seconds < 0 ? 0 : (float) (Math.exp(-seconds * 13) * Math.cos(seconds * 24));
    }

    private void build() {
        float[] rhand = model.anchor("rhand");
        float[] lhand = model.anchor("lhand");
        muzzle = model.anchor("muzzle").clone();
        boolean pistol = g.sidearm();

        right = Mat.ID.move(rhand[0], rhand[1] + .1, rhand[2] + .15).rotX(pistol ? 8 : 12);
        if (pistol) {
            left = Mat.ID.move(rhand[0], rhand[1] - .15, rhand[2] + .15).rotX(8);
            leftShape = Hands.Shape.WRAP;
        } else if (g == Gun.RPG7 || g == Gun.VECTOR) {
            left = Mat.ID.move(lhand[0], lhand[1] + .1, lhand[2] + .15).rotX(6);
            leftShape = Hands.Shape.WRAP;
        } else {
            left = support(lhand);
        }

        boolean ironSight = v.state.optic() == Optic.IRON;
        if (!ironSight) {
            hidden.add("iron");
            if (g != Gun.RPG7) {
                hidden.add("iron2");
            }
        }
        if (v.trigger > 0) {
            moved.put("trigger", Mat.ID.rotXAt(-16 * v.trigger, -1.4, -.4));
        }

        float slide = v.action;
        if (v.empty && !g.isBoltAction() && !g.isPumpAction() && g != Gun.AK47 && g != Gun.M249) {
            slide = 1;
        }
        if (v.reload >= 0) {
            slide = reload(lhand, slide);
        } else if (g.shellByShell() && v.shellHold > 0) {
            shells(lhand);
        }
        if (g.isLauncher() && v.rounds <= 0 && v.reload < 0) {
            hidden.add("rocket");
        }
        slidePart(slide);
        if (v.cycle >= 0) {
            cycle(lhand, rhand, v.cycle);
        }
        place();
    }

    private Mat support(float[] at) {
        return Mat.ID.move(at[0], at[1] + .05, at[2]).rotZ(6);
    }

    private void slidePart(float back) {
        if (back <= 0) {
            return;
        }
        switch (g) {
            case PISTOL -> {
                Mat m = Mat.ID.move(0, 0, 1.9 * back);
                moved.put("slide", m);
                moved.put("iron2", m);
            }
            case DEAGLE -> {
                Mat m = Mat.ID.move(0, 0, 2.3 * back);
                moved.put("slide", m);
                moved.put("hammer", Mat.ID.rotXAt(-18 * back, 0, 3.0));
            }
            case M249 -> moved.put("bolt", Mat.ID.move(0, 0, 2.6 * back));
            case SNIPER, SHOTGUN, RPG7 -> {
            }
            default -> moved.put("bolt", Mat.ID.move(0, 0, 2.5 * back));
        }
    }

    // --- Pompa ve sürgü kolu

    private void cycle(float[] lhand, float[] rhand, float t) {
        if (g.isPumpAction()) {
            float back = 3.6F * (ramp(t, .22F, .45F) - ramp(t, .52F, .78F));
            moved.put("pump", Mat.ID.move(0, 0, back));
            moved.put("bolt", Mat.ID.move(0, 0, back * .55));
            left = support(new float[] {lhand[0], lhand[1], lhand[2] + back});
            float lift = ramp(t, .1F, .4F) - ramp(t, .6F, .95F);
            rPitch += 5 * lift;
            rRoll -= 6 * lift;
            rz += .012F * (ramp(t, .22F, .45F) - ramp(t, .52F, .78F));
        } else if (g.isBoltAction()) {
            float turn = 62 * (ramp(t, .20F, .32F) - ramp(t, .70F, .82F));
            float back = 3.8F * (ramp(t, .32F, .48F) - ramp(t, .52F, .70F));
            float[] knob = model.anchor("charge");
            Mat bolt = Mat.ID.move(0, 0, back).rotZAt(turn, 0, .4);
            moved.put("bolt", bolt);
            // Sağ el kabzadan kolun topuzuna gider, sürgüyle birlikte oynar, geri döner.
            float reach = ramp(t, .02F, .20F) - ramp(t, .84F, 1F);
            float[] at = bolt.point(knob[0] + .2, knob[1] + .1, knob[2] + .2);
            right = Mat.ID.move(mix(rhand[0], at[0], reach), mix(rhand[1] + .1F, at[1], reach), mix(rhand[2] + .15F, at[2], reach))
                    .rotX(mix(12, 4, reach)).rotZ(-50 * reach + turn * .4 * reach);
            if (reach > .35F) {
                rightShape = Hands.Shape.PINCH;
            }
            float lift = ramp(t, .05F, .3F) - ramp(t, .75F, 1F);
            rPitch += 4 * lift;
            rRoll += 9 * lift;
            ry -= .006F * lift;
            rz += .010F * (ramp(t, .32F, .48F) - ramp(t, .52F, .70F)) - .035F * lift;
        }
    }

    // --- Doldurma

    private float reload(float[] lhand, float slide) {
        ReloadTimeline line = ReloadTimeline.of(g, v.tactical);
        return switch (g) {
            case RPG7 -> rocket(line, lhand);
            case M249 -> belt(line, lhand);
            default -> magazine(line, lhand, slide);
        };
    }

    private float magazine(ReloadTimeline line, float[] lhand, float slide) {
        float t = v.reload;
        float out = (float) line.out();
        float in = (float) line.in();
        float last = line.chambers() ? (float) line.chamber() : in;
        float hold = ramp(t, 0, out * .7F) - ramp(t, mix(last, 1, .15F), 1);
        boolean pistol = g.sidearm();
        float[] grab = model.anchor("mag");
        float chamber = line.chambers() ? ramp(t, in + .02F, mix(in, last, .45F)) - ramp(t, last + .01F, mix(last, 1, .6F)) : 0;
        boolean rightHandle = g == Gun.AK47 || g == Gun.MK14;

        // Silah yukarı kalkar, şarjör yuvası oyuncuya döner; kurma anında sürgü tarafı görünür.
        float magRoll = pistol ? -24 : g == Gun.VECTOR ? -30 : -27;
        float boltRoll = rightHandle ? 20 : g == Gun.SNIPER ? 12 : pistol ? -10 : -14;
        rRoll += hold * mix(magRoll, boltRoll, chamber);
        rPitch += hold * (pistol ? 20 : 16) - chamber * 6;
        rYaw += hold * (pistol ? 14 : 10);
        rx += hold * (pistol ? -.045F + .07F * chamber : -.035F);
        ry += hold * (pistol ? .095F - .03F * chamber : .048F);
        rz += hold * (pistol ? -.06F - .05F * chamber : -.02F);

        // Şarjör
        float drop = pistol ? 13 : 12;
        float rock = g == Gun.AK47 || g == Gun.MK14 ? 22 : 0;
        float mid = (out + in) / 2;
        Mat mag = track(t,
                key(out - .02, 0, 0, 0, 0, 0, 0),
                key(out + .03, 0, rock > 0 ? -.5 : -1.6, rock > 0 ? -.4 : .2, rock, 0, 0),
                key(mid - .03, -5, -drop - 4, 5, rock + 10, 0, -14),
                key(mid + .03, -5.5, -drop - 4, 5, rock + 6, 0, -10),
                key(in - .09, -.3, -3.6, rock > 0 ? -.8 : .5, rock, 0, -2),
                key(in - .03, 0, -1.1, rock > 0 ? -.3 : .1, rock * .5, 0, 0),
                key(in, 0, 0, 0, 0, 0, 0));
        if (rock > 0) {
            float topY = model.top("mag");
            Mat turn = Mat.ID.move(0, topY, -5.4);
            mag = turn.mul(mag).mul(Mat.ID.move(0, -topY, 5.4));
        }
        moved.put("mag", mag);
        moved.put("magtop", mag);
        if (!v.tactical && t < mid) {
            hidden.add("magtop");
        }

        // Sol el: kundak -> şarjör -> yeni şarjör -> (kurma kolu) -> kundak
        Mat rest = left;
        Mat onMag = Mat.ID.move(grab[0], grab[1] - .9, grab[2] + (pistol ? .3 : 0)).rotX(pistol ? 8 : 0);
        float toMag = ramp(t, 0, out * .8F);
        boolean carrying = t >= out * .55F && t < in + .015F;
        if (carrying) {
            leftShape = Hands.Shape.CUP;
            left = blend(rest, mag.mul(onMag), ramp(t, 0, out * .85F));
        } else if (t < out) {
            left = blend(rest, onMag, toMag);
        } else if (!line.chambers()) {
            float back = ramp(t, in + .02F, mix(in, 1, .75F));
            left = blend(onMag, rest, back);
            if (back < .5F) {
                leftShape = Hands.Shape.CUP;
            }
        } else {
            // Kurma: şarjörden kola, çek, bırak, kundağa dön
            float reach = ramp(t, in + .02F, mix(in, last, .5F));
            float pull = ramp(t, mix(in, last, .55F), last - .015F) - ramp(t, last, last + .025F);
            float leave = ramp(t, last + .03F, mix(last, 1, .85F));
            Mat handle = handle(pull);
            left = leave > 0 ? blend(handle, rest, leave) : blend(onMag, handle, reach);
            if (reach > .4F && leave < .5F) {
                leftShape = Hands.Shape.PINCH;
            } else if (reach <= .4F) {
                leftShape = Hands.Shape.CUP;
            }
            boolean locked = pistol || g == Gun.RIFLE || g == Gun.MP5 || g == Gun.VECTOR || g == Gun.MK14;
            slide = t < last && locked ? 1 : 0;
            if (pistol) {
                slide = t < last ? 1 + .12F * pull : Math.max(0, 1 - (t - last) / .02F);
            } else if (g == Gun.AK47) {
                slide = pull * 1.15F;
            } else if (g == Gun.MK14) {
                slide = t < last ? 1 + .1F * pull : 0;
            } else if (g == Gun.MP5 || g == Gun.VECTOR) {
                moved.put("charge", Mat.ID.move(0, 0, 2.2 * pull));
            } else if (g == Gun.SNIPER) {
                boltByHand(pull);
            }
        }
        float hit = .012F * (thud(in) + (line.chambers() ? .7F * thud(last) : 0) + .5F * thud(out));
        ry += hit;
        rPitch += hit * 170;
        return slide;
    }

    /** Boş dürbünlünün sürgüsünü sol el değil sağ el çeker. */
    private void boltByHand(float pull) {
        float[] knob = model.anchor("charge");
        float turn = 62 * Math.min(1, pull * 3);
        Mat bolt = Mat.ID.move(0, 0, 4.4 * Math.max(0, pull - .25) / .75).rotZAt(turn, 0, .4);
        moved.put("bolt", bolt);
        if (pull > .02F) {
            float[] at = bolt.point(knob[0] + .2, knob[1] + .1, knob[2] + .2);
            right = Mat.ID.move(at[0], at[1], at[2]).rotX(4).rotZ(-50 + turn * .4);
            rightShape = Hands.Shape.PINCH;
        }
    }

    /** Sol elin kurma kolundaki yeri. */
    private Mat handle(float pull) {
        float[] at = model.anchor("charge");
        return switch (g) {
            case PISTOL, DEAGLE -> Mat.ID.move(-.35, at[1] + .55, at[2] - 1.5 + 1.2 * pull).rotY(-72).rotX(-14).rotZ(84);
            // M4 kurma kolu yerine gövdenin solundaki sürgü mandalına vurur
            case RIFLE -> Mat.ID.move(-2.5 + 1.0 * pull, -.6, -1.4).rotY(-62).rotZ(10);
            // Gövdenin altından geçip sağdaki kolu çeker
            case AK47, MK14 -> Mat.ID.move(at[0] + .3, at[1] - .7, at[2] + .3 + 2.5 * pull).rotZ(-16).rotX(74);
            case MP5, VECTOR -> Mat.ID.move(at[0] - .5, at[1] + .3, at[2] + .3 + 2.2 * pull).rotY(24).rotZ(20);
            default -> left;
        };
    }

    private float belt(ReloadTimeline line, float[] lhand) {
        float t = v.reload;
        float out = (float) line.out();
        float in = (float) line.in();
        float last = (float) line.chamber();
        float hold = ramp(t, 0, .10F) - ramp(t, .94F, 1);
        rRoll += hold * -16;
        rPitch += hold * 12;
        rYaw += hold * 8;
        rx -= hold * .045F;
        ry += hold * .035F;

        float open = ramp(t, .10F, .18F) - ramp(t, .76F, .82F);
        moved.put("cover", Mat.ID.rotXAt(60 * open, 1.1, 3.1));
        float mid = (out + in) / 2;
        Mat box = track(t,
                key(out - .02, 0, 0, 0, 0, 0, 0),
                key(out + .03, -1.4, -1.6, 0, 0, 0, -8),
                key(mid - .02, -8, -17, 4, 8, 0, -20),
                key(mid + .02, -8, -17, 4, 8, 0, -20),
                key(in - .04, -1.2, -2.2, 0, 0, 0, -6),
                key(in, 0, 0, 0, 0, 0, 0));
        moved.put("mag", box);
        moved.put("belt", box);
        float lay = ramp(t, in + .02F, .70F);
        if (t >= out && t < in + .03F) {
            hidden.add("belt");
        } else if (t >= in + .03F && t < .70F) {
            moved.put("belt", Mat.ID.move(-1.6 * (1 - lay), -.9 * (1 - lay), 0).rotZAt(24 * (1 - lay), -1.5, 0));
        }
        float[] grab = model.anchor("mag");
        Mat rest = left;
        Mat lid = Mat.ID.rotXAt(60 * open, 1.1, 3.1).mul(Mat.ID.move(-1.0, 2.0, -5.8).rotX(-60));
        Mat onBox = Mat.ID.move(grab[0] - .4, grab[1] - 1.8, grab[2]);
        Mat onBelt = Mat.ID.move(-2.2, .9, -4.6).rotX(-40).rotZ(-20);
        float pull = ramp(t, .84F, last - .01F) - ramp(t, last, last + .02F);
        float[] knob = model.anchor("charge");
        Mat handle = Mat.ID.move(knob[0] + .3, knob[1] - .7, knob[2] + 2.6 * pull).rotZ(-16).rotX(74);
        if (t < .19F) {
            left = blend(rest, lid, ramp(t, 0, .10F));
            leftShape = t < .06F ? Hands.Shape.CUP : Hands.Shape.PINCH;
        } else if (t < in + .02F) {
            left = blend(lid, box.mul(onBox), ramp(t, .19F, out - .03F));
            leftShape = t < (.19F + out) / 2 ? Hands.Shape.PINCH : Hands.Shape.CUP;
        } else if (t < .74F) {
            left = blend(onBox, onBelt, ramp(t, in + .02F, .63F));
            leftShape = Hands.Shape.PINCH;
        } else if (t < .83F) {
            left = blend(onBelt, lid, ramp(t, .71F, .76F));
            leftShape = Hands.Shape.PINCH;
        } else if (t < last + .03F) {
            left = blend(lid, handle, ramp(t, .82F, .855F));
            leftShape = Hands.Shape.PINCH;
            rRoll += 24 * ramp(t, .82F, .85F);
        } else {
            left = blend(handle, rest, ramp(t, last + .03F, .99F));
            rRoll += 24 * (1 - ramp(t, last + .03F, .97F)) * hold;
        }
        float hit = .012F * (thud(in) + .8F * thud(last) + .9F * thud(.81));
        ry += hit;
        rPitch += hit * 150;
        return pull;
    }

    private float rocket(ReloadTimeline line, float[] lhand) {
        float t = v.reload;
        float in = (float) line.in();
        float hold = ramp(t, 0, .16F) - ramp(t, .86F, 1);
        // Namlu öne ve sola iner, roket önden itilir.
        rx -= hold * .07F;
        ry -= hold * .005F;
        rz -= hold * .10F;
        rYaw += hold * 34;
        rPitch += hold * 10;
        rRoll -= hold * 10;
        Mat rocket = track(t,
                key(.18, -9, -13, -8, 30, -18, 0),
                key(.44, -1.5, -2.6, -9.5, 6, -5, 0),
                key(.54, 0, 0, -7.5, 0, 0, 0),
                key(in - .02, 0, 0, -.5, 0, 0, 0),
                key(in, 0, 0, 0, 0, 0, 35));
        if (t < .16F) {
            hidden.add("rocket");
        } else {
            moved.put("rocket", Mat.ID.move(0, .6, 0).mul(rocket).mul(Mat.ID.move(0, -.6, 0)));
        }
        Mat rest = left;
        Mat onRocket = Mat.ID.move(0, -.1, -12.4);
        Mat held = rocket.mul(onRocket);
        if (t < in + .03F) {
            left = blend(rest, held, ramp(t, 0, .20F));
            leftShape = t < .10F ? Hands.Shape.WRAP : Hands.Shape.CUP;
        } else {
            left = blend(onRocket, rest, ramp(t, in + .03F, .95F));
            leftShape = t < mix(in, 1, .5F) ? Hands.Shape.CUP : Hands.Shape.WRAP;
        }
        float hit = .014F * thud(in);
        rz += hit;
        rPitch += hit * 100;
        return 0;
    }

    /** Pompalı: silah yan yatar, sol el fişekleri tek tek alttan iter. */
    private void shells(float[] lhand) {
        float hold = v.shellHold;
        rRoll += hold * -34;
        rPitch += hold * 14;
        rYaw += hold * 12;
        rx -= hold * .04F;
        ry += hold * .055F;
        float t = v.shell;
        float[] gate = model.anchor("mag");
        Mat shell = track(t,
                key(0, -5.5, -11, 4, 30, 0, -10),
                key(.10, -5.5, -11, 4, 30, 0, -10),
                key(.52, gate[0], gate[1] - .7, gate[2] + 1.6, 14, 0, 0),
                key(.66, gate[0], gate[1] + .3, gate[2] + .2, 8, 0, 0),
                key(.80, gate[0], gate[1] + .9, gate[2] - 2.2, 0, 0, 0),
                key(1, gate[0], gate[1] + .9, gate[2] - 2.2, 0, 0, 0));
        moved.put("shell", shell);
        if (t < .06F || t > .80F) {
            hidden.add("shell");
        }
        moved.put("shellgate", Mat.ID.rotXAt(26 * (ramp(t, .54F, .62F) - ramp(t, .80F, .90F)), -1.6, -1.0));
        Mat push = shell.mul(Mat.ID.move(0, -.5, 1.6).rotX(12));
        Mat away = Mat.ID.move(-5.5, -11.5, 5.6).rotX(30);
        Mat hand = t < .80F ? push : blend(push, away, ramp(t, .82F, 1));
        left = blend(support(lhand), hand, hold);
        leftShape = hold > .5F ? Hands.Shape.PINCH : Hands.Shape.CUP;
        float bump = .006F * (ramp(t, .62F, .76F) - ramp(t, .78F, .95F));
        ry += bump * hold;
        rPitch += bump * 240 * hold;
    }

    /** İki yerleşim arasında yumuşak geçiş: konum doğrusal, eksenler karışıp yeniden dikleşir. */
    static Mat blend(Mat from, Mat to, float t) {
        if (t <= 0) {
            return from;
        }
        if (t >= 1) {
            return to;
        }
        float[] up = {mix(from.b, to.b, t), mix(from.e, to.e, t), mix(from.h, to.h, t)};
        float[] back = {mix(from.c, to.c, t), mix(from.f, to.f, t), mix(from.i, to.i, t)};
        float n = (float) Math.sqrt(back[0] * back[0] + back[1] * back[1] + back[2] * back[2]);
        if (n < .05F) {
            return t < .5F ? from : to;
        }
        for (int i = 0; i < 3; i++) {
            back[i] /= n;
        }
        float dot = up[0] * back[0] + up[1] * back[1] + up[2] * back[2];
        for (int i = 0; i < 3; i++) {
            up[i] -= back[i] * dot;
        }
        float m = (float) Math.sqrt(up[0] * up[0] + up[1] * up[1] + up[2] * up[2]);
        if (m < .05F) {
            return t < .5F ? from : to;
        }
        for (int i = 0; i < 3; i++) {
            up[i] /= m;
        }
        float[] right = {up[1] * back[2] - up[2] * back[1], up[2] * back[0] - up[0] * back[2], up[0] * back[1] - up[1] * back[0]};
        return Mat.axes(right, up, back, new float[] {mix(from.x, to.x, t), mix(from.y, to.y, t), mix(from.z, to.z, t)});
    }

    // --- Silahın gözdeki yeri

    /** Nişan çizgisinin silah birimindeki yeri: {y, z, göze uzaklık}. */
    private float[] sight() {
        Optic optic = v.state.optic();
        float[] rail = model.anchor("optic");
        return switch (optic) {
            case IRON -> new float[] {model.anchor("iron")[1], model.anchor("iron")[2], g.sidearm() ? .34F : g == Gun.RPG7 ? .30F : g == Gun.AK47 ? .28F : .19F};
            case RED_DOT -> new float[] {rail[1] + 1.45F, rail[2], g.sidearm() ? .34F : .20F};
            case HOLO -> new float[] {rail[1] + 1.6F, rail[2], g.sidearm() ? .34F : .20F};
            case ACOG_2X -> new float[] {rail[1] + 1.55F, rail[2] + 1.9F, g.sidearm() ? .32F : .13F};
            case SCOPE_4X, SCOPE_8X -> new float[] {rail[1] + 1.75F, rail[2] + 3.6F, g.sidearm() ? .30F : .14F};
        };
    }

    private void place() {
        float[] sight = sight();
        opticY = sight[0];
        opticZ = sight[1];
        float[] hip = model.anchor("hip");
        float ads = v.ads;
        float free = 1 - ads;
        float x = mix(hip[0] * UNIT + (g.sidearm() ? 0 : .012F), 0, ads);
        float y = mix(hip[1] * UNIT + (g.sidearm() ? .018F : .004F), -sight[0] * UNIT, ads);
        float z = mix(hip[2] * UNIT - (g.sidearm() ? .02F : g == Gun.RPG7 ? .16F : .12F), -sight[2] - sight[1] * UNIT, ads);
        // Kalçadan nişana geçerken hafif yay çizer
        float arc = 4 * ads * free;
        y -= .012F * arc;
        float loose = 1 - ads * .88F;
        float yawIn = 3.5F * free;

        x += (v.breathX + v.bobX + v.swayX) * loose + rx;
        y += (v.breathY + v.bobY + v.swayY - v.land) * loose + ry + v.kickUp;
        z += rz + v.kickBack;
        float yaw = yawIn + rYaw + v.kickYaw + v.swayX * 60 * loose;
        float pitch = rPitch + v.kickPitch - v.swayY * 55 * loose - v.land * 60 * loose;
        float roll = rRoll + v.kickRoll - v.swayX * 90 * loose + v.bobRoll * loose + 7 * arc * -1;

        // Koşu: tabanca yukarı bakar, uzun silah göğüste yana yatar
        float run = v.sprint * free;
        if (g.sidearm()) {
            x -= .02F * run;
            y -= .02F * run;
            pitch += 38 * run;
            roll += 8 * run;
        } else {
            x -= .035F * run;
            y -= .035F * run;
            z += .05F * run;
            yaw += 38 * run;
            pitch -= 14 * run;
            roll += 12 * run;
        }

        // İnceleme: önce sol yüz, sonra sağ yüz
        if (v.inspect > 0) {
            float hold = ramp(v.inspect, 0, .15F) - ramp(v.inspect, .87F, 1);
            float turn = ramp(v.inspect, .42F, .58F);
            x -= .05F * hold;
            y += .05F * hold;
            z -= .06F * hold;
            yaw += hold * mix(42, -48, turn);
            roll += hold * mix(-16, 24, turn);
            pitch += hold * mix(10, 6, turn);
        }

        float down = ease(v.draw);
        y -= .22F * down;
        pitch -= 42 * down;
        roll += 14 * down;

        Mat m = Mat.ID;
        if (v.leftHanded) {
            m = m.scale(-1, 1, 1);
        }
        // Dönüş kabzanın çevresinde
        m = m.move(x, y, z).move(0, -.05, .03).rotY(yaw).rotX(pitch).rotZ(roll).move(0, .05, -.03);
        gun = m.scale(UNIT, UNIT, UNIT);
        rightElbow = new float[] {mix(.30F, .25F, ads), mix(-.46F, -.40F, ads), mix(.02F, .06F, ads)};
        leftElbow = new float[] {mix(g.sidearm() ? -.20F : -.14F, -.26F, ads), mix(-.50F, -.42F, ads), mix(-.12F, -.04F, ads)};
        if (v.reload >= 0 || v.shellHold > 0) {
            // Doldururken dirsek dışarı ve aşağı açılır, kol silahın önünü kapatmaz
            float t = v.reload >= 0 ? ramp(v.reload, 0, .12F) - ramp(v.reload, .9F, 1) : v.shellHold;
            leftElbow = new float[] {mix(leftElbow[0], -.26F, t), mix(leftElbow[1], -.54F, t), mix(leftElbow[2], -.26F, t)};
        }
    }
}
