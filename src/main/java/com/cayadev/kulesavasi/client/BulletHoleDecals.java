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
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.joml.Matrix4f;

/**
 * Merminin duvarda bıraktığı iz. Taşta kırık çukur, metalde parlak ezik, tahtada kıymık, toprakta delik, camda çatlak olur;
 * boyu silaha göre değişir. Yüzeyin kendi ışığını alır, kenardan boşluğa taşmaz, arkasındaki blok gidince silinir.
 */
public final class BulletHoleDecals {
    private static final Identifier TEX = KuleSavasi.id("textures/fx/mermi_izi.png");
    private static final Identifier GLOW = KuleSavasi.id("textures/fx/glow.png");
    private static final int MAX = 600;
    /** Bir dakikayı biraz geçer; siper savaşında duvar geçmişini gösterir. */
    private static final int LIFE = 1600;
    private static final int FADE = 160;
    /** Mermi değdikten sonra deliğin kor kaldığı süre. */
    private static final int HOT = 14;
    private static final int CHECK = 10;

    private static final class Decal {
        final Vec3 pos;
        final Direction face;
        final BlockPos block;
        final BlockState state;
        final GunFx.Surface surface;
        final float half;
        final int column;
        /** Çeyrek dönüş ve ayna: 0..7. */
        final int turn;
        final float lift;
        int age;
        int light;
        /** Yüzeyin iki ekseninde izin görünen payı, -1..1. */
        float u0;
        float u1;
        float v0;
        float v1;

        Decal(Vec3 pos, Direction face, BlockPos block, BlockState state, GunFx.Surface surface, float half, int column, int turn, float lift) {
            this.pos = pos;
            this.face = face;
            this.block = block;
            this.state = state;
            this.surface = surface;
            this.half = half;
            this.column = column;
            this.turn = turn;
            this.lift = lift;
        }
    }

    private static final Deque<Decal> DECALS = new ArrayDeque<>();
    private static ClientLevel lastLevel;
    private static int made;

    private BulletHoleDecals() {
    }

    public static void add(CombatEventPayload p) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        Direction face = Direction.values()[Math.clamp(p.intA(), 0, Direction.values().length - 1)];
        BlockPos block = new BlockPos(p.intC(), (int) Math.floor(p.floatD()), (int) Math.floor(p.floatE()));
        BlockState state = level.getBlockState(block);
        if (state.isAir()) {
            return;
        }
        GunFx.Surface surface = GunFx.surface(state);
        float half = switch (p.intB()) {
            case CombatEventPayload.MARK_PELLET -> 0.085F;
            case CombatEventPayload.MARK_RIFLE -> 0.14F;
            case CombatEventPayload.MARK_HEAVY -> 0.20F;
            default -> 0.115F;
        };
        half *= (0.9F + level.getRandom().nextFloat() * 0.2F) * (surface == GunFx.Surface.GLASS ? 1.5F : 1F);
        int turn = level.getRandom().nextInt(8);
        if (surface == GunFx.Surface.WOOD) {
            // Kıymık damar boyunca kalkar: kütükte dik, tahtada yatay.
            String name = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
            boolean upright = name.contains("log") || name.contains("stem") || name.contains("door") || name.endsWith("_wood") || name.contains("hyphae") || name.contains("fence");
            turn = turn & 6 | (upright ? 0 : 1);
        } else if (surface == GunFx.Surface.STONE || surface == GunFx.Surface.METAL) {
            // Çukurun gölgesi hep üstte kalsın.
            turn &= 4;
        }
        Decal decal = new Decal(new Vec3(p.floatA(), p.floatB(), p.floatC()), face, block, state, surface, half,
                level.getRandom().nextInt(4), turn, (made++ & 15) * 0.0002F);
        if (!fit(level, decal)) {
            return;
        }
        DECALS.addLast(decal);
        while (DECALS.size() > MAX) {
            DECALS.removeFirst();
        }
    }

    public static void clear() {
        DECALS.clear();
        lastLevel = null;
    }

    /** Duvarda duran iz sayısı. */
    public static int count() {
        return DECALS.size();
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level != lastLevel) {
            DECALS.clear();
            lastLevel = level;
        }
        if (level == null || mc.isPaused()) {
            return;
        }
        Iterator<Decal> it = DECALS.iterator();
        int i = 0;
        while (it.hasNext()) {
            Decal d = it.next();
            // Blok ve ışık her tick izlerin yalnız bir dilimi için yoklanır.
            if (++d.age >= LIFE || (d.age + i++) % CHECK == 0 && level.isLoaded(d.block) && !fit(level, d)) {
                it.remove();
            }
        }
    }

    /** Yüzey eksenleri: yan ve yukarı. */
    private static Vec3 side(Direction face) {
        return switch (face) {
            case NORTH -> new Vec3(-1, 0, 0);
            case EAST -> new Vec3(0, 0, -1);
            case WEST -> new Vec3(0, 0, 1);
            default -> new Vec3(1, 0, 0);
        };
    }

    private static Vec3 up(Direction face) {
        return switch (face) {
            case UP -> new Vec3(0, 0, -1);
            case DOWN -> new Vec3(0, 0, 1);
            default -> new Vec3(0, 1, 0);
        };
    }

    /** İzin duvarda kalan parçasını ve ışığını bulur. Altındaki yüzey artık yoksa false. */
    private static boolean fit(ClientLevel level, Decal d) {
        BlockState now = level.getBlockState(d.block);
        if (now != d.state && now.getBlock() != d.state.getBlock()) {
            return false;
        }
        Direction.Axis axis = d.face.getAxis();
        double plane = d.pos.get(axis) - d.block.get(axis);
        Vec3 local = d.pos.subtract(d.block.getX(), d.block.getY(), d.block.getZ());
        Vec3 side = side(d.face);
        Vec3 up = up(d.face);
        AABB under = null;
        for (AABB box : now.getCollisionShape(level, d.block).toAabbs()) {
            double at = d.face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? box.max(axis) : box.min(axis);
            if (Math.abs(at - plane) < 0.02 && box.inflate(0.02).contains(local)) {
                under = box;
                break;
            }
        }
        if (under == null) {
            return false;
        }
        float[] along = span(level, d, under, side, plane);
        float[] over = span(level, d, under, up, plane);
        d.u0 = along[0];
        d.u1 = along[1];
        d.v0 = over[0];
        d.v1 = over[1];
        BlockPos front = plane > 0.02 && plane < 0.98 ? d.block : d.block.relative(d.face);
        d.light = Math.max(level.getBrightness(LightLayer.SKY, front), level.getBrightness(LightLayer.SKY, d.block)) << 20
                | Math.max(level.getBrightness(LightLayer.BLOCK, front), level.getBrightness(LightLayer.BLOCK, d.block)) << 4;
        return true;
    }

    /** Bir eksende izin iki ucunun nereye kadar uzanabileceği. Yanda aynı hizada dolu bir blok varsa oraya taşabilir. */
    private static float[] span(ClientLevel level, Decal d, AABB box, Vec3 way, double plane) {
        Direction positive = Direction.getApproximateNearest(way.x, way.y, way.z);
        Direction.Axis axis = positive.getAxis();
        double sign = positive.getAxisDirection().getStep();
        double at = d.pos.get(axis) - d.block.get(axis);
        double high = (sign > 0 ? box.max(axis) - at : at - box.min(axis)) / d.half;
        double low = (sign > 0 ? box.min(axis) - at : at - box.max(axis)) / d.half;
        boolean edge = plane < 0.001 || plane > 0.999;
        if (high < 1 && edge && open(level, d, positive)) {
            high = 1;
        }
        if (low > -1 && edge && open(level, d, positive.getOpposite())) {
            low = -1;
        }
        return new float[] {(float) Math.clamp(low, -1, 0), (float) Math.clamp(high, 0, 1)};
    }

    private static boolean open(ClientLevel level, Decal d, Direction way) {
        BlockPos next = d.block.relative(way);
        BlockPos front = next.relative(d.face);
        return level.getBlockState(next).isFaceSturdy(level, next, d.face) && !level.getBlockState(front).isFaceSturdy(level, front, d.face.getOpposite());
    }

    @SubscribeEvent
    public static void onSubmit(SubmitCustomGeometryEvent event) {
        if (DECALS.isEmpty()) {
            return;
        }
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack pose = event.getPoseStack();
        Decal[] shown = DECALS.stream().filter(d -> d.pos.distanceToSqr(cam) < 128 * 128 && d.pos.subtract(cam).dot(normal(d.face)) < 0).toArray(Decal[]::new);
        if (shown.length == 0) {
            return;
        }
        event.getSubmitNodeCollector().submitCustomGeometry(pose, RenderTypes.entityTranslucent(TEX), (p, vc) -> {
            for (Decal d : shown) {
                float alpha = Math.min(1F, (LIFE - d.age) / (float) FADE);
                quad(p, vc, d, cam, 0, 1F, Math.round(alpha * 255) << 24 | 0xFFFFFF, d.light, true);
            }
        });
        Decal[] hot = java.util.Arrays.stream(shown).filter(d -> d.age < HOT && d.surface != GunFx.Surface.SOFT && d.surface != GunFx.Surface.GLASS).toArray(Decal[]::new);
        if (hot.length > 0) {
            event.getSubmitNodeCollector().submitCustomGeometry(pose, RenderTypes.entityTranslucent(GLOW), (p, vc) -> {
                for (Decal d : hot) {
                    float left = 1F - d.age / (float) HOT;
                    int color = Math.round(left * 235) << 24 | 0xFF << 16 | Math.round(70 + 130 * left) << 8 | Math.round(20 + 60 * left);
                    quad(p, vc, d, cam, 0.003F, 0.45F + 0.35F * left, color, LightCoordsUtil.FULL_BRIGHT, false);
                }
            });
        }
    }

    private static Vec3 normal(Direction face) {
        return new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
    }

    private static void quad(PoseStack.Pose p, VertexConsumer vc, Decal d, Vec3 cam, float extra, float scale, int color, int light, boolean atlas) {
        Vec3 side = side(d.face);
        Vec3 up = up(d.face);
        // Uzaklaştıkça yüzeyden biraz daha kalkar, titreşmez.
        double lift = 0.0025 + d.lift + extra + 0.00035 * d.pos.distanceTo(cam);
        double x = d.pos.x - cam.x + d.face.getStepX() * lift;
        double y = d.pos.y - cam.y + d.face.getStepY() * lift;
        double z = d.pos.z - cam.z + d.face.getStepZ() * lift;
        Matrix4f m = p.pose();
        for (int k = 0; k < 4; k++) {
            float a = k < 2 ? Math.max(d.u0, -scale) : Math.min(d.u1, scale);
            float b = k == 0 || k == 3 ? Math.max(d.v0, -scale) : Math.min(d.v1, scale);
            // Dokudaki yer: aynalama ve çeyrek dönüş.
            float s = (d.turn & 4) != 0 ? -a : a;
            float t = b;
            if ((d.turn & 1) != 0) {
                float swap = s;
                s = -t;
                t = swap;
            }
            if ((d.turn & 2) != 0) {
                s = -s;
                t = -t;
            }
            float u = 0.5F + 0.5F * s / scale;
            float v = 0.5F - 0.5F * t / scale;
            if (atlas) {
                u = (d.column + Math.clamp(u, 0.002F, 0.998F)) / 4F;
                v = (d.surface.ordinal() + Math.clamp(v, 0.002F, 0.998F)) / 5F;
            }
            vc.addVertex(m, (float) (x + (side.x * a + up.x * b) * d.half), (float) (y + (side.y * a + up.y * b) * d.half), (float) (z + (side.z * a + up.z * b) * d.half))
                    .setColor(color >> 16 & 255, color >> 8 & 255, color & 255, color >>> 24).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                    .setNormal(p, d.face.getStepX(), d.face.getStepY(), d.face.getStepZ());
        }
    }
}
