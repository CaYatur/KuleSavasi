package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.core.SmokeCloud;
import com.cayadev.kulesavasi.core.SmokePuffs;
import com.cayadev.kulesavasi.net.SmokePayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.feature.FeatureFrameContext;
import net.minecraft.client.renderer.feature.FeatureRendererType;
import net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer;
import net.minecraft.client.renderer.feature.submit.SubmitNode;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterFeatureRenderersEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.submit.RenderPhaseKeys;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

/**
 * Sis bombası ve Sis TNT'si bulutları.
 *
 * <p>Eskiden dışarıdan görünen sis sunucunun attığı parçacıktı, içeriden görünen ise ayrı bir ekran sisiydi; renkleri,
 * yoğunlukları ve sınırları tutmuyordu. Artık tek bir şey vardır: {@link SmokePuffs} yumakları. Kamera içeride de olsa
 * dışarıda da olsa aynı yumaklar aynı renkle çizilir, iki taraf birbirini eşit görür.
 */
public final class SmokeClouds {
    private static final class Live {
        final SmokeCloud cloud;
        double age;
        int light = 15 << 20;

        Live(SmokeCloud cloud) {
            this.cloud = cloud;
            this.age = cloud.ageTicks();
        }
    }

    /** Bir karenin köşeleri: x y z u v renk ışık. */
    private record Submit(PoseStack.Pose pose, RenderType type, float[] corners, int[] paint) implements SubmitNode {
        @Override
        public FeatureRendererType<Submit> featureType() {
            return TYPE;
        }
    }

    private static final FeatureRendererType<Submit> TYPE = FeatureRendererType.create("Kule Savasi Smoke");

    private static final class Drawer extends RenderTypeFeatureRenderer<Submit> {
        @Override
        protected void buildGroup(FeatureFrameContext context, List<Submit> submits) {
            for (Submit submit : submits) {
                write(submit.pose, getVertexBuilder(submit.type), submit.corners, submit.paint);
            }
        }
    }

    private static final List<Live> CLOUDS = new ArrayList<>();
    private static ClientLevel world;
    private static Boolean shaders;

    private SmokeClouds() {
    }

    @SubscribeEvent
    public static void onFeatureRenderers(RegisterFeatureRenderersEvent event) {
        event.register(TYPE, new Drawer());
    }

    static void update(SmokePayload payload) {
        List<Live> next = new ArrayList<>();
        for (SmokeCloud cloud : payload.clouds()) {
            Live live = null;
            for (Live old : CLOUDS) {
                if (Math.abs(old.cloud.x() - cloud.x()) + Math.abs(old.cloud.y() - cloud.y()) + Math.abs(old.cloud.z() - cloud.z()) < 0.01
                        && old.cloud.maxTicks() == cloud.maxTicks() && Math.abs(old.age - cloud.ageTicks()) < 40) {
                    live = old;
                    // Yaş yerelde akar; ağ dalgalanması bulutu titretmesin diye yalnız büyük fark düzeltilir.
                    if (Math.abs(old.age - cloud.ageTicks()) > 8) {
                        old.age = cloud.ageTicks();
                    }
                }
            }
            next.add(live == null ? new Live(cloud) : live);
        }
        CLOUDS.clear();
        CLOUDS.addAll(next);
    }

    static void clear() {
        CLOUDS.clear();
    }

    /** Şu an çizilen bulut sayısı. */
    public static int count() {
        return CLOUDS.size();
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != world) {
            world = mc.level;
            CLOUDS.clear();
        }
        if (mc.level == null || mc.isPaused()) {
            return;
        }
        CLOUDS.removeIf(live -> ++live.age >= live.cloud.maxTicks());
        for (Live live : CLOUDS) {
            if ((int) live.age % 10 == 0 || live.age < 3) {
                live.light = light(mc.level, live.cloud);
            }
        }
    }

    /** Bulutun tamamı tek ışık alır: duvarın içinde kalan yumak kararıp leke yapmaz. Gece de seçilsin diye biraz kendi ışığı vardır. */
    private static int light(ClientLevel level, SmokeCloud cloud) {
        int sky = 0;
        int block = 5;
        for (int i = 0; i < 9; i++) {
            double angle = i * Math.PI / 4;
            double out = i == 8 ? 0 : cloud.radius() * 0.5;
            BlockPos at = BlockPos.containing(cloud.x() + Math.cos(angle) * out, cloud.y() + 2.5, cloud.z() + Math.sin(angle) * out);
            sky = Math.max(sky, level.getBrightness(LightLayer.SKY, at));
            block = Math.max(block, level.getBrightness(LightLayer.BLOCK, at) - (i == 8 ? 0 : 3));
        }
        return sky << 20 | block << 4;
    }

    @SubscribeEvent
    public static void onSubmit(SubmitCustomGeometryEvent event) {
        if (CLOUDS.isEmpty()) {
            return;
        }
        Vec3 eye = event.getLevelRenderState().cameraRenderState.pos;
        double part = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        int stride = SmokePuffs.STRIDE;
        float[] puffs = new float[CLOUDS.size() * SmokePuffs.COUNT * stride];
        int[] lights = new int[CLOUDS.size() * SmokePuffs.COUNT];
        long[] order = new long[lights.length];
        int total = 0;
        int shown = 0;
        for (Live live : CLOUDS) {
            double age = live.age + part;
            int from = total;
            total += SmokePuffs.fill(live.cloud, age, puffs, total);
            for (int k = from; k < total; k++) {
                int i = k * stride;
                double dx = puffs[i] - eye.x;
                double dy = puffs[i + 1] - eye.y;
                double dz = puffs[i + 2] - eye.z;
                double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
                double inside = SmokePuffs.inside(live.cloud, age, eye.x, eye.y, eye.z, puffs[i], puffs[i + 1], puffs[i + 2]);
                puffs[i + 4] *= (float) SmokePuffs.near(distance);
                if (inside > SmokePuffs.DEPTH || puffs[i + 4] < 0.004F) {
                    continue;
                }
                lights[k] = live.light;
                // Uzaktakiler önce: tam sayı anahtar, alt 32 bit yumağın sırası.
                order[shown++] = (long) ((4096 - Math.min(4095, distance)) * 65536) << 32 | (inside > 2 ? 1L << 31 : 0) | k;
            }
        }
        if (shown == 0) {
            return;
        }
        Arrays.sort(order, 0, shown);

        Matrix4fc view = event.getLevelRenderState().cameraRenderState.viewRotationMatrix;
        float rx = view.m00();
        float ry = view.m10();
        float rz = view.m20();
        float ux = view.m01();
        float uy = view.m11();
        float uz = view.m21();
        float[] corners = new float[shown * 20];
        int[] paint = new int[shown * 2];
        float[] deep = new float[shown * 20];
        int[] deepPaint = new int[shown * 2];
        int deepCount = 0;
        for (int n = 0; n < shown; n++) {
            int k = (int) (order[n] & 0x7FFFFFFF);
            int i = k * stride;
            float x = (float) (puffs[i] - eye.x);
            float y = (float) (puffs[i + 1] - eye.y);
            float z = (float) (puffs[i + 2] - eye.z);
            float s = puffs[i + 3];
            int look = (int) puffs[i + 6];
            float u0 = (look & 3) * 0.25F;
            float u1 = u0 + 0.25F;
            if ((look & 4) != 0) {
                float swap = u0;
                u0 = u1;
                u1 = swap;
            }
            int c = n * 20;
            for (int v = 0; v < 4; v++) {
                float a = v < 2 ? -s : s;
                float b = v == 0 || v == 3 ? -s : s;
                corners[c++] = x + rx * a + ux * b;
                corners[c++] = y + ry * a + uy * b;
                corners[c++] = z + rz * a + uz * b;
                corners[c++] = v < 2 ? u0 : u1;
                corners[c++] = b < 0 ? 1 : 0;
            }
            float bright = 0.62F + 0.38F * puffs[i + 5];
            paint[n * 2] = Math.round(puffs[i + 4] * 255) << 24 | Math.round(bright * 247) << 16 | Math.round(bright * 251) << 8 | Math.min(255, Math.round(bright * 257));
            paint[n * 2 + 1] = lights[k];
            if ((order[n] & 1L << 31) != 0) {
                System.arraycopy(corners, n * 20, deep, deepCount * 20, 20);
                deepPaint[deepCount * 2] = paint[n * 2];
                deepPaint[deepCount * 2 + 1] = lights[k];
                deepCount++;
            }
        }
        if (shaders == null) {
            shaders = ModList.get().isLoaded("iris") || ModList.get().isLoaded("oculus");
        }
        if (shaders) {
            // Gölgelendirici paketleri yalnız oyunun kendi hatlarını tanır.
            event.getSubmitNodeCollector().submitCustomGeometry(event.getPoseStack(), RenderTypes.entityTranslucent(SmokePipelines.TEXTURE),
                    (pose, vc) -> write(pose, vc, corners, paint));
            return;
        }
        // Su ve camdan sonra çizilir; yoksa sisin ardındaki cam kule sisin üstünde görünürdü.
        PoseStack.Pose pose = event.getPoseStack().last().copy();
        event.getSubmitNodeCollector().submitSpecial(RenderPhaseKeys.AFTER_TERRAIN, new Submit(pose, SmokePipelines.CLOUD_TYPE, corners, paint));
        if (deepCount > 0) {
            event.getSubmitNodeCollector().submitSpecial(RenderPhaseKeys.AFTER_TERRAIN,
                    new Submit(pose, SmokePipelines.DEPTH_TYPE, Arrays.copyOf(deep, deepCount * 20), Arrays.copyOf(deepPaint, deepCount * 2)));
        }
    }

    private static void write(PoseStack.Pose pose, VertexConsumer vc, float[] corners, int[] paint) {
        Matrix4f m = pose.pose();
        for (int q = 0; q < paint.length / 2; q++) {
            int color = paint[q * 2];
            for (int v = 0; v < 4; v++) {
                int c = q * 20 + v * 5;
                vc.addVertex(m, corners[c], corners[c + 1], corners[c + 2]).setColor(color >> 16 & 255, color >> 8 & 255, color & 255, color >>> 24)
                        .setUv(corners[c + 3], corners[c + 4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(paint[q * 2 + 1]).setNormal(pose, 0F, 1F, 0F);
            }
        }
    }
}
