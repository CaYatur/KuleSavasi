package com.cayadev.kulesavasi.client.show;

import com.cayadev.kulesavasi.KuleSavasi;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;

/** Sahnelerin yüzeylerini oyunun çizim sırasına verir. */
final class ShowRenderer implements Painter {
    private static final Identifier PLAIN = KuleSavasi.id("textures/gosteri/duz.png");
    private static final Identifier SMOKE = KuleSavasi.id("textures/gosteri/duman.png");
    static final Identifier LIGHTS = KuleSavasi.id("textures/gosteri/isik.png");
    /** Dört köşenin yeri, iki doku köşesi. */
    private static final int STRIDE = 16;

    /** Bir katmanın bir karedeki yüzeyleri. Çizim kare içinde sonraya kaldığından üç kare dönüşümlü kullanılır. */
    private static final class Batch {
        float[] data = new float[STRIDE * 512];
        int[] colors = new int[512];
        int count;

        int grow() {
            if (count == colors.length) {
                data = Arrays.copyOf(data, data.length * 2);
                colors = Arrays.copyOf(colors, colors.length * 2);
            }
            return count++;
        }
    }

    private final Batch[][] frames = new Batch[3][4];
    private int turn;
    private double ox;
    private double oy;
    private double oz;

    ShowRenderer() {
        for (Batch[] frame : frames) {
            for (int i = 0; i < frame.length; i++) {
                frame[i] = new Batch();
            }
        }
    }

    /** @param center gösterinin ortası */
    void begin(Vec3 center, Vec3 camera) {
        turn = (turn + 1) % frames.length;
        for (Batch batch : frames[turn]) {
            batch.count = 0;
        }
        ox = center.x - camera.x;
        oy = center.y - camera.y;
        oz = center.z - camera.z;
    }

    /** Bu karedeki yüzey sayısı. */
    int quads() {
        int sum = 0;
        for (Batch batch : frames[turn]) {
            sum += batch.count;
        }
        return sum;
    }

    @Override
    public void quad(Layer layer, double x0, double y0, double z0, double x1, double y1, double z1, double x2, double y2, double z2,
                     double x3, double y3, double z3, float u0, float v0, float u1, float v1, int argb) {
        Batch batch = frames[turn][switch (layer) {
            case SOLID, BRIGHT -> 0;
            case SIGN -> 1;
            case PUFF -> 2;
            case GLOW -> 3;
        }];
        int index = batch.grow();
        int at = index * STRIDE;
        float[] d = batch.data;
        d[at] = (float) (x0 + ox);
        d[at + 1] = (float) (y0 + oy);
        d[at + 2] = (float) (z0 + oz);
        d[at + 3] = (float) (x1 + ox);
        d[at + 4] = (float) (y1 + oy);
        d[at + 5] = (float) (z1 + oz);
        d[at + 6] = (float) (x2 + ox);
        d[at + 7] = (float) (y2 + oy);
        d[at + 8] = (float) (z2 + oz);
        d[at + 9] = (float) (x3 + ox);
        d[at + 10] = (float) (y3 + oy);
        d[at + 11] = (float) (z3 + oz);
        d[at + 12] = u0;
        d[at + 13] = v0;
        d[at + 14] = u1;
        d[at + 15] = v1;
        batch.colors[index] = argb;
    }

    void submit(PoseStack pose, SubmitNodeCollector collector) {
        Batch[] frame = frames[turn];
        draw(pose, collector, 0, frame[0], RenderTypes.entityCutout(PLAIN));
        draw(pose, collector, 1, frame[1], RenderTypes.entityTranslucent(LIGHTS));
        // Duman ve ışık, derinliğe yazmayan ve ince saydamlığı kesmeyen ışın türüyle çizilir.
        draw(pose, collector, 2, frame[2], RenderTypes.beaconBeam(SMOKE, true));
        draw(pose, collector, 3, frame[3], RenderTypes.beaconBeam(LIGHTS, true));
    }

    private static void draw(PoseStack pose, SubmitNodeCollector collector, int order, Batch batch, RenderType type) {
        if (batch.count == 0) {
            return;
        }
        int count = batch.count;
        collector.order(order).submitCustomGeometry(pose, type, (p, vc) -> {
            float[] d = batch.data;
            for (int i = 0; i < count; i++) {
                int at = i * STRIDE;
                int color = batch.colors[i];
                if (away(d, at)) {
                    vertex(vc, p, d, at, 3, d[at + 12], d[at + 13], color);
                    vertex(vc, p, d, at, 2, d[at + 14], d[at + 13], color);
                    vertex(vc, p, d, at, 1, d[at + 14], d[at + 15], color);
                    vertex(vc, p, d, at, 0, d[at + 12], d[at + 15], color);
                } else {
                    vertex(vc, p, d, at, 0, d[at + 12], d[at + 15], color);
                    vertex(vc, p, d, at, 1, d[at + 14], d[at + 15], color);
                    vertex(vc, p, d, at, 2, d[at + 14], d[at + 13], color);
                    vertex(vc, p, d, at, 3, d[at + 12], d[at + 13], color);
                }
            }
        });
    }

    /** Arkası göze dönük yüzey; bazı türler arka yüzü çizmediğinden ters dolaşılır. */
    private static boolean away(float[] d, int at) {
        float ax = d[at + 3] - d[at];
        float ay = d[at + 4] - d[at + 1];
        float az = d[at + 5] - d[at + 2];
        float bx = d[at + 9] - d[at];
        float by = d[at + 10] - d[at + 1];
        float bz = d[at + 11] - d[at + 2];
        float nx = ay * bz - az * by;
        float ny = az * bx - ax * bz;
        float nz = ax * by - ay * bx;
        return nx * d[at] + ny * d[at + 1] + nz * d[at + 2] > 0;
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose p, float[] d, int at, int corner, float u, float v, int color) {
        int k = at + corner * 3;
        vc.addVertex(p, d[k], d[k + 1], d[k + 2]).setColor(color >> 16 & 255, color >> 8 & 255, color & 255, color >>> 24).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(p, 0, 1, 0);
    }
}
