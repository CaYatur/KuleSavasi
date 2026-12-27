package com.cayadev.kulesavasi.client;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.block.ImageFrameBlock;
import com.cayadev.kulesavasi.block.ImageFrameBlockEntity;
import com.cayadev.kulesavasi.core.ImageFrameSpec;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

/** Tam renkli HD Resim Panosu çizicisi (1x1 .. 32x32 blok, duvara tam hizalı 3B panel, Iris uyumlu). */
public final class ImageFrameRenderer implements BlockEntityRenderer<ImageFrameBlockEntity, ImageFrameRenderer.State> {
    private static final Identifier FRAME_BG = KuleSavasi.id("textures/block/gun_dark.png");
    private static final Identifier PLACEHOLDER = KuleSavasi.id("textures/block/image_frame_empty.png");

    public static final class State extends BlockEntityRenderState {
        public Direction facing = Direction.NORTH;
        public String imageId = "";
        public int width = 2;
        public int height = 2;
        public ImageFrameSpec.FitMode fitMode = ImageFrameSpec.FitMode.FIT;
        public boolean border = true;
        public boolean glow = false;
    }

    public ImageFrameRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(ImageFrameBlockEntity be, State state, float partialTick, Vec3 cameraPos,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay crumbling) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumbling);
        state.facing = be.getBlockState().hasProperty(ImageFrameBlock.FACING) ? be.getBlockState().getValue(ImageFrameBlock.FACING) : Direction.NORTH;
        state.imageId = be.imageId();
        state.width = be.widthBlocks();
        state.height = be.heightBlocks();
        state.fitMode = be.fitMode();
        state.border = be.border();
        state.glow = be.glow();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0.5, 0.5, 0.5);
        float yRot = switch (state.facing) {
            case SOUTH -> 0F;
            case WEST -> -90F;
            case EAST -> 90F;
            default -> 180F;
        };
        poseStack.mulPose(new Matrix4f().rotate(Axis.YP.rotationDegrees(yRot)));
        // Duvar yüzeyine tam yaslı hizalama (local z = 0 tam duvar yüzeyi).
        poseStack.translate(-0.5, -0.5, -0.498);

        float w = state.width;
        float h = state.height;
        int light = state.glow ? LightCoordsUtil.FULL_BRIGHT : state.lightCoords;
        float depth = state.border ? 0.0625F : 0.008F;

        if (state.border) {
            collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(FRAME_BG), (pose, vc) -> {
                // Ön arka plan + 4 ince kenar şeridi (tam W x H boyutunda tek parça temiz çerçeve).
                frontQuad(pose, vc, 0F, 0F, w, h, depth, 0F, 0F, 1F, 1F, light);
                // Üst kenar
                boxQuad(pose, vc, 0F, h, depth, w, h, depth, w, h, 0F, 0F, h, 0F, 0, 1, 0, light);
                // Alt kenar
                boxQuad(pose, vc, 0F, 0F, 0F, w, 0F, 0F, w, 0F, depth, 0F, 0F, depth, 0, -1, 0, light);
                // Sağ kenar
                boxQuad(pose, vc, w, 0F, depth, w, 0F, 0F, w, h, 0F, w, h, depth, 1, 0, 0, light);
                // Sol kenar
                boxQuad(pose, vc, 0F, 0F, 0F, 0F, 0F, depth, 0F, h, depth, 0F, h, 0F, -1, 0, 0, light);
            });
        }

        float imgZ = depth + 0.003F;
        ClientImageCache.Entry entry = ClientImageCache.getOrRequest(state.imageId);
        if (entry != null) {
            float[] uv = ImageFrameSpec.layout(state.width, state.height, entry.width(), entry.height(), state.fitMode);
            float pad = state.border ? 0.04F : 0F;
            float innerW = Math.max(0.05F, w - pad * 2);
            float innerH = Math.max(0.05F, h - pad * 2);
            float x0 = pad + uv[0] * innerW;
            float y0 = pad + uv[1] * innerH;
            float x1 = pad + uv[2] * innerW;
            float y1 = pad + uv[3] * innerH;
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(entry.texture()), (pose, vc) -> {
                frontQuad(pose, vc, x0, y0, x1, y1, imgZ, uv[4], uv[5], uv[6], uv[7], light);
            });
        } else {
            float pad = state.border ? 0.04F : 0F;
            collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(PLACEHOLDER), (pose, vc) -> {
                frontQuad(pose, vc, pad, pad, w - pad, h - pad, imgZ, 0F, 0F, 1F, 1F, light);
            });
        }
        poseStack.popPose();
    }

    private static void frontQuad(PoseStack.Pose pose, VertexConsumer vc, float x0, float y0, float x1, float y1, float z,
                                  float u0, float v0, float u1, float v1, int light) {
        vc.addVertex(pose, x0, y0, z).setColor(255, 255, 255, 255).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 0, 1);
        vc.addVertex(pose, x1, y0, z).setColor(255, 255, 255, 255).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 0, 1);
        vc.addVertex(pose, x1, y1, z).setColor(255, 255, 255, 255).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 0, 1);
        vc.addVertex(pose, x0, y1, z).setColor(255, 255, 255, 255).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 0, 1);
    }

    private static void boxQuad(PoseStack.Pose pose, VertexConsumer vc,
                                float x0, float y0, float z0, float x1, float y1, float z1,
                                float x2, float y2, float z2, float x3, float y3, float z3,
                                float nx, float ny, float nz, int light) {
        vc.addVertex(pose, x0, y0, z0).setColor(255, 255, 255, 255).setUv(0F, 1F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x1, y1, z1).setColor(255, 255, 255, 255).setUv(1F, 1F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x2, y2, z2).setColor(255, 255, 255, 255).setUv(1F, 0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x3, y3, z3).setColor(255, 255, 255, 255).setUv(0F, 0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }

    @Override
    public AABB getRenderBoundingBox(ImageFrameBlockEntity be) {
        int span = Math.max(be.widthBlocks(), be.heightBlocks()) + 4;
        return new AABB(be.getBlockPos()).inflate(span);
    }

    @Override
    public int getViewDistance() {
        return 256;
    }
}
