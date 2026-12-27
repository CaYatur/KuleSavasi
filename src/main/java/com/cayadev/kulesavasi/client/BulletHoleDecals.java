package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.net.CombatEventPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.joml.Matrix4f;

/**
 * v0.9.1 3B mermi izi çıkartmaları: merminin çarptığı katı yüzeyde yanık mermi deliği.
 * En çok 160 iz (halka tampon), ~25 saniyede yavaşça solar; arkadaki blok kırılırsa, dünya değişince
 * veya bağlantı kopunca silinir. NeoForge 26.3 SubmitCustomGeometryEvent ile çizilir (Iris uyumlu).
 */
public final class BulletHoleDecals {
    private static final Identifier TEX = KuleSavasi.id("textures/particle/bullet_hole.png");
    private static final int MAX = 160;
    private static final int LIFE = 500;
    private static final int FADE = 140;
    private static final float OFFSET = 0.004F;

    private static final class Decal {
        final Vec3 pos;
        final Direction face;
        final BlockPos block;
        final float size;
        final float roll;
        final boolean shotgun;
        int age;

        Decal(Vec3 pos, Direction face, BlockPos block, float size, float roll, boolean shotgun) {
            this.pos = pos;
            this.face = face;
            this.block = block;
            this.size = size;
            this.roll = roll;
            this.shotgun = shotgun;
        }
    }

    private static final Deque<Decal> DECALS = new ArrayDeque<>();
    private static ClientLevel lastLevel;

    private BulletHoleDecals() {
    }

    public static void add(CombatEventPayload p) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        int ord = Math.clamp(p.intA(), 0, Direction.values().length - 1);
        Direction face = Direction.values()[ord];
        boolean shotgun = p.intB() != 0;
        float size = shotgun ? 0.055F + level.getRandom().nextFloat() * 0.02F : 0.075F + level.getRandom().nextFloat() * 0.02F;
        float roll = level.getRandom().nextFloat() * (float) Math.PI * 2F;
        Vec3 pos = new Vec3(p.floatA(), p.floatB(), p.floatC()).add(face.getStepX() * OFFSET, face.getStepY() * OFFSET, face.getStepZ() * OFFSET);
        BlockPos block = new BlockPos(p.intC(), (int) Math.floor(p.floatD()), (int) Math.floor(p.floatE()));
        DECALS.addLast(new Decal(pos, face, block, size, roll, shotgun));
        while (DECALS.size() > MAX) {
            DECALS.removeFirst();
        }
    }

    public static void clear() {
        DECALS.clear();
        lastLevel = null;
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != lastLevel) {
            DECALS.clear();
            lastLevel = level;
        }
        if (level == null) {
            return;
        }
        Iterator<Decal> it = DECALS.iterator();
        int i = 0;
        while (it.hasNext()) {
            Decal d = it.next();
            d.age++;
            if (d.age >= LIFE) {
                it.remove();
                continue;
            }
            // Blok kontrolünü yayarak yap (her tick yalnız bir dilim)
            if ((d.age + i) % 10 == 0 && level.isLoaded(d.block) && level.getBlockState(d.block).isAir()) {
                it.remove();
            }
            i++;
        }
    }

    @SubscribeEvent
    public static void onSubmit(SubmitCustomGeometryEvent event) {
        if (DECALS.isEmpty()) {
            return;
        }
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack pose = event.getPoseStack();
        SubmitNodeCollector collector = event.getSubmitNodeCollector();
        for (Decal d : DECALS) {
            float alpha = d.age <= LIFE - FADE ? 1F : Math.max(0F, (LIFE - d.age) / (float) FADE);
            if (alpha <= 0.01F) {
                continue;
            }
            int a = (int) (alpha * (d.shotgun ? 215 : 240));
            int tint = d.shotgun ? 215 : 255;
            pose.pushPose();
            pose.translate(d.pos.x - cam.x, d.pos.y - cam.y, d.pos.z - cam.z);
            orient(pose, d.face);
            pose.mulPose(new Matrix4f().rotate(com.mojang.math.Axis.ZP.rotation(d.roll)));
            float s = d.size;
            int light = LightCoordsUtil.FULL_BRIGHT;
            collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(TEX), (p, vc) -> {
                Matrix4f m = p.pose();
                vertex(p, m, vc, -s, -s, 0F, 1F, tint, a, light);
                vertex(p, m, vc, -s, s, 0F, 0F, tint, a, light);
                vertex(p, m, vc, s, s, 1F, 0F, tint, a, light);
                vertex(p, m, vc, s, -s, 1F, 1F, tint, a, light);
            });
            pose.popPose();
        }
    }

    private static void vertex(PoseStack.Pose p, Matrix4f m, VertexConsumer vc, float x, float y, float u, float v, int tint, int a, int light) {
        vc.addVertex(m, x, y, 0F).setColor(tint, tint, tint, a).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0F, 0F, 1F);
    }

    /** Yerel +Z eksenini yüzey normaline çevirir. */
    private static void orient(PoseStack pose, Direction face) {
        switch (face) {
            case SOUTH -> {
            }
            case NORTH -> pose.mulPose(new Matrix4f().rotate(com.mojang.math.Axis.YP.rotationDegrees(180F)));
            case EAST -> pose.mulPose(new Matrix4f().rotate(com.mojang.math.Axis.YP.rotationDegrees(90F)));
            case WEST -> pose.mulPose(new Matrix4f().rotate(com.mojang.math.Axis.YP.rotationDegrees(-90F)));
            case UP -> pose.mulPose(new Matrix4f().rotate(com.mojang.math.Axis.XP.rotationDegrees(-90F)));
            case DOWN -> pose.mulPose(new Matrix4f().rotate(com.mojang.math.Axis.XP.rotationDegrees(90F)));
        }
    }
}
