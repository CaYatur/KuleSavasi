package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.gun.Attachment.Mag;
import com.cayadev.kulesavasi.core.gun.Attachment.Muzzle;
import com.cayadev.kulesavasi.core.gun.Attachment.Optic;
import com.cayadev.kulesavasi.core.gun.Attachment.Underbarrel;
import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.core.gun.GunState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

/**
 * Birinci şahıs silah çizicisi: tools/silah modelleri, takılı eklentiler, oyuncunun kendi kaplamasıyla iki el,
 * nişan noktası, lazer ve namlu alevi. Nerede duracaklarını {@link GunPose} söyler.
 */
public final class GunViewmodelRenderer {
    private static final Identifier ATTACHMENTS = KuleSavasi.id("textures/block/gun/eklenti.png");
    private static final Identifier DOT = KuleSavasi.id("textures/fx/reticle_dot.png");
    private static final Identifier RING = KuleSavasi.id("textures/fx/reticle_ring.png");
    private static final Identifier CHEVRON = KuleSavasi.id("textures/fx/reticle_chevron.png");
    private static final Identifier BEAM = KuleSavasi.id("textures/fx/beam.png");
    private static final Identifier GLOW = KuleSavasi.id("textures/fx/glow.png");
    private static final int FLASHES = 4;

    /** Kolların kaplaması. */
    record Skin(Identifier texture, boolean slim, boolean rightSleeve, boolean leftSleeve) {
    }

    /** Aynı dokudan tek seferde çizilen dörtgenler. */
    private static final class Batch {
        private record Item(float[] quads, Mat at, int light, int color) {
        }

        private final List<Item> items = new ArrayList<>();

        void add(float[] quads, Mat at, int light, int color) {
            items.add(new Item(quads, at, light, color));
        }

        void submit(PoseStack pose, SubmitNodeCollector collector, Identifier texture, boolean translucent) {
            if (items.isEmpty()) {
                return;
            }
            var type = translucent ? RenderTypes.entityTranslucent(texture) : RenderTypes.entityCutout(texture);
            collector.submitCustomGeometry(pose, type, (p, vc) -> {
                for (Item item : items) {
                    emit(p, vc, item);
                }
            });
        }

        private static void emit(PoseStack.Pose p, VertexConsumer vc, Item item) {
            Matrix4f view = p.pose();
            float[] q = item.quads;
            Mat m = item.at;
            boolean flip = m.mirrored();
            float unit = (float) Math.sqrt(m.a * m.a + m.d * m.d + m.g * m.g);
            int a = item.color >>> 24;
            int r = item.color >> 16 & 255;
            int g = item.color >> 8 & 255;
            int b = item.color & 255;
            for (int i = 0; i < q.length; i += GunModels.STRIDE) {
                float nx = m.nx(q[i + 12], q[i + 13], q[i + 14]) / unit;
                float ny = m.ny(q[i + 12], q[i + 13], q[i + 14]) / unit;
                float nz = m.nz(q[i + 12], q[i + 13], q[i + 14]) / unit;
                for (int k = 0; k < 4; k++) {
                    int c = flip ? 3 - k : k;
                    int at = i + c * 3;
                    float u = c < 2 ? q[i + 15] : q[i + 17];
                    float v = c == 0 || c == 3 ? q[i + 18] : q[i + 16];
                    vc.addVertex(view, m.px(q[at], q[at + 1], q[at + 2]), m.py(q[at], q[at + 1], q[at + 2]), m.pz(q[at], q[at + 1], q[at + 2]))
                            .setColor(r, g, b, a).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(item.light).setNormal(p, nx, ny, nz);
                }
            }
        }
    }

    private GunViewmodelRenderer() {
    }

    static void render(GunPose.View view, PoseStack pose, SubmitNodeCollector collector, int packedLight, @Nullable Skin skin) {
        Gun gun = view.gun;
        GunState state = view.state;
        GunPose at = GunPose.of(view);
        GunModels.Model model = GunModels.of(gun);
        GunModels.Model extra = GunModels.attachments();
        // Ateş ederken silahı ve elleri kendi alevi aydınlatır.
        int light = flashed(packedLight, state.hidesMuzzleFlash() ? view.flash * .25F : view.flash);

        // 1. Silah
        Batch body = new Batch();
        for (GunModels.Part part : model.parts) {
            if (at.hidden.contains(part.name()) || part.name().equals("shell") && !at.moved.containsKey("shell")
                    || part.name().equals("muzzle") && state.muzzle() != Muzzle.NONE && !gun.isLauncher()) {
                continue;
            }
            Mat move = at.moved.get(part.name());
            Mat m = move == null ? at.gun : at.gun.mul(move);
            if (part.name().equals("mag") && state.mag() == Mag.EXTENDED && !gun.isLauncher() && !gun.shellByShell()) {
                float top = model.top("mag");
                m = m.move(0, top, 0).scale(1, 1.28, 1).move(0, -top, 0);
            }
            body.add(part.quads(), m, part.glow() ? LightCoordsUtil.FULL_BRIGHT : light, 0xFFFFFFFF);
        }
        body.submit(pose, collector, KuleSavasi.id("textures/block/gun/" + gun.key() + ".png"), false);

        // 2. Eklentiler
        Batch fitted = new Batch();
        Optic optic = state.optic();
        if (optic != Optic.IRON) {
            float[] rail = model.anchor("optic");
            // Tabancada sürgünün, makinelide açılan kapağın üstündedir
            Mat base = at.moved.get(gun == Gun.PISTOL ? "slide" : gun == Gun.M249 ? "cover" : "");
            Mat carrier = base == null ? at.gun : at.gun.mul(base);
            attach(fitted, extra, optic.key(), carrier.move(rail[0], rail[1], rail[2]), light);
        }
        float[] muzzle = at.muzzle;
        float tip = muzzle[2];
        if (state.muzzle() == Muzzle.SUPPRESSOR && gun.supportsSuppressor()) {
            float size = gun.sidearm() ? .72F : 1F;
            attach(fitted, extra, "suppressor", at.gun.move(muzzle[0], muzzle[1], muzzle[2]).scale(size, size, size), light);
            tip -= 7.3F * size;
        } else if (state.muzzle() == Muzzle.COMPENSATOR && !gun.isLauncher()) {
            attach(fitted, extra, "compensator", at.gun.move(muzzle[0], muzzle[1], muzzle[2]), light);
            tip -= 2.5F;
        }
        boolean laser = false;
        if (gun.supportsUnderbarrel()) {
            if (state.underbarrel() == Underbarrel.VERTICAL_GRIP) {
                float[] under = model.anchor("under");
                attach(fitted, extra, "vertical_grip", at.gun.move(under[0], under[1], under[2]), light);
            } else if (state.underbarrel() == Underbarrel.LASER_SIGHT) {
                float[] side = model.anchor("laser");
                attach(fitted, extra, "laser_sight", at.gun.move(side[0], side[1], side[2]), light);
                laser = true;
            }
        }
        fitted.submit(pose, collector, ATTACHMENTS, false);

        // 3. Eller
        if (skin != null) {
            Batch arms = new Batch();
            Mat mirror = view.leftHanded ? Mat.ID.scale(-1, 1, 1) : Mat.ID;
            hand(arms, at.gun.mul(at.right), at.rightShape, mirror, at.rightElbow, view.leftHanded, skin, light);
            hand(arms, at.gun.mul(at.left), at.leftShape, mirror, at.leftElbow, !view.leftHanded, skin, light);
            arms.submit(pose, collector, skin.texture(), false);
        }

        // 4. Nişan noktası
        if (!optic.scopeOverlay() && optic != Optic.IRON) {
            Mat lid = gun == Gun.M249 ? at.moved.get("cover") : gun == Gun.PISTOL ? at.moved.get("slide") : null;
            Mat glass = (lid == null ? at.gun : at.gun.mul(lid)).move(0, at.opticY, model.anchor("optic")[2]);
            float half = optic == Optic.RED_DOT ? .17F : optic == Optic.HOLO ? .62F : .55F;
            Batch reticle = new Batch();
            reticle.add(facing(half), glass, LightCoordsUtil.FULL_BRIGHT, optic.reticleColor());
            reticle.submit(pose, collector, optic == Optic.RED_DOT ? DOT : optic == Optic.HOLO ? RING : CHEVRON, true);
        }

        // 5. Lazer
        if (laser) {
            float[] side = model.anchor("laser");
            Batch beam = new Batch();
            Hands.Quads line = new Hands.Quads();
            line.quad(Mat.ID, new float[] {-.05F, 0, -46, -.05F, 0, 0, .05F, 0, 0, .05F, 0, -46}, 0, 1, 0, 0, 0, 1, 1);
            line.quad(Mat.ID, new float[] {0, -.05F, -46, 0, -.05F, 0, 0, .05F, 0, 0, .05F, -46}, 1, 0, 0, 0, 0, 1, 1);
            beam.add(line.done(), at.gun.move(side[0] + .4, side[1], side[2] - 1.6), LightCoordsUtil.FULL_BRIGHT, 0xB0FF2020);
            beam.submit(pose, collector, BEAM, true);
        }

        // 6. Namlu alevi: önden yıldız, yandan dil, çevrede ışıma
        if (view.flash > .02F && !state.hidesMuzzleFlash()) {
            flash(view, at.gun.move(muzzle[0], muzzle[1], tip - .3F), pose, collector, gun);
        }
    }

    private static void flash(GunPose.View view, Mat muzzle, PoseStack pose, SubmitNodeCollector collector, Gun gun) {
        float power = switch (gun.weaponClass()) {
            case SHOTGUN, SNIPER -> 1.45F;
            case LAUNCHER -> 1.8F;
            case SMG -> .82F;
            case PISTOL -> gun == Gun.DEAGLE ? 1.2F : .78F;
            default -> 1F;
        };
        float fade = Math.min(1, view.flash * 1.2F);
        int alpha = (int) (fade * 255) << 24;
        float size = power * (3.1F + 1.6F * view.flash);
        int variant = Math.floorMod((int) (view.flashSpin * 7919), FLASHES);
        Batch front = new Batch();
        front.add(facing(size), muzzle.rotZ(view.flashSpin * 360), LightCoordsUtil.FULL_BRIGHT, alpha | 0xFFFFFF);
        front.submit(pose, collector, KuleSavasi.id("textures/fx/flash_front_" + variant + ".png"), true);
        float length = power * (7.5F + 5F * view.flash);
        float half = power * 1.7F;
        Hands.Quads tongue = new Hands.Quads();
        tongue.quad(Mat.ID, new float[] {-half, 0, 0, -half, 0, -length, half, 0, -length, half, 0, 0}, 0, 1, 0, 0, 0, 1, 1);
        tongue.quad(Mat.ID, new float[] {0, -half, 0, 0, -half, -length, 0, half, -length, 0, half, 0}, 1, 0, 0, 0, 0, 1, 1);
        Batch side = new Batch();
        side.add(tongue.done(), muzzle.rotZ(view.flashSpin * 360 + 20), LightCoordsUtil.FULL_BRIGHT, alpha | 0xFFFFFF);
        side.submit(pose, collector, KuleSavasi.id("textures/fx/flash_side_" + variant + ".png"), true);
        Batch halo = new Batch();
        halo.add(facing(size * 2.6F), muzzle.move(0, 0, -.6), LightCoordsUtil.FULL_BRIGHT, (int) (fade * 170) << 24 | 0xFFC070);
        halo.submit(pose, collector, GLOW, true);
    }

    private static void attach(Batch batch, GunModels.Model extra, String name, Mat at, int light) {
        for (GunModels.Part part : extra.parts) {
            if (part.name().equals(name)) {
                batch.add(part.quads(), at, part.glow() ? LightCoordsUtil.FULL_BRIGHT : light, 0xFFFFFFFF);
            }
        }
    }

    private static void hand(Batch batch, Mat hand, Hands.Shape shape, Mat mirror, float[] elbow, boolean leftArm, Skin skin, int light) {
        boolean sleeve = leftArm ? skin.leftSleeve() : skin.rightSleeve();
        fist(batch, Hands.hand(shape, leftArm, skin.slim(), false), hand, light);
        // Kol, aynalanmamış göz uzayında bilekten dirseğe kurulur.
        float[] wrist = hand.point(shape.wrist[0], shape.wrist[1], shape.wrist[2]);
        float[] start = mirror.point(wrist[0], wrist[1], wrist[2]);
        float half = 1.52F * GunPose.UNIT;
        batch.add(Hands.arm(start, elbow, half, leftArm, skin.slim(), false), mirror, light, 0xFFFFFFFF);
        if (sleeve) {
            fist(batch, Hands.hand(shape, leftArm, skin.slim(), true), hand, light);
            batch.add(Hands.arm(start, elbow, half, leftArm, skin.slim(), true), mirror, light, 0xFFFFFFFF);
        }
    }

    private static void fist(Batch batch, float[][] parts, Mat hand, int light) {
        batch.add(parts[0], hand, light, 0xFFFFFFFF);
        batch.add(parts[1], hand, light, 0xFFEBE4E2);
    }

    /** Oyuncuya dönük kare. */
    private static float[] facing(float half) {
        Hands.Quads quads = new Hands.Quads();
        quads.quad(Mat.ID, new float[] {-half, -half, 0, -half, half, 0, half, half, 0, half, -half, 0}, 0, 1, 0, 0, 0, 1, 1);
        quads.quad(Mat.ID, new float[] {half, -half, 0, half, half, 0, -half, half, 0, -half, -half, 0}, 0, 1, 0, 1, 0, 0, 1);
        return quads.done();
    }

    private static int flashed(int light, float flash) {
        int block = Math.max(light & 0xFFFF, (int) (Math.min(1, flash) * 200));
        return light & 0xFFFF0000 | block;
    }
}
