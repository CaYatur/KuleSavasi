package com.cayadev.kulesavasi.client.show;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.show.Dance;
import com.cayadev.kulesavasi.show.ShowPayloads;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Kazananların sahnedeki görüntüleri: kendi görünümleri ve zırhlarıyla. Dünyaya eklenmezler, yalnız çizilirler. */
public final class Puppets {
    /** Çizilen modele dansın duruşunu taşır. */
    public static final ContextKey<DancePose> POSE = new ContextKey<>(KuleSavasi.id("dance_pose"));
    private static final double CHANGE_SECONDS = .28;
    private static final List<EquipmentSlot> SLOTS = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);

    /** Oyuncunun görüntüsü. Gerçek oyuncu o sırada izleyici kipindedir, görüntüsü ise ayakta durur. */
    private static final class Actor extends RemotePlayer {
        private static int next;
        private final ClientLevel level;

        Actor(ClientLevel level, UUID id, String name) {
            super(level, new GameProfile(id, name));
            this.level = level;
            // Dünyaya eklenmediği için sırası yoktur; gerçek varlıklarla karışmayan bir numara alır.
            setId(-7_300_000 - next++ % 1000);
        }

        @Override
        public boolean isSpectator() {
            return false;
        }

        @Override
        public GameType gameMode() {
            return GameType.ADVENTURE;
        }

        @Override
        public boolean isModelPartShown(PlayerModelPart part) {
            Player real = level.getPlayerByUUID(getUUID());
            return real == null || real.isModelPartShown(part);
        }
    }

    private static final class One {
        final Actor actor;
        Dance dance;
        Dance before = Dance.ALKIS;
        double changed = -10;
        boolean broken;

        One(Actor actor, Dance dance) {
            this.actor = actor;
            this.dance = dance;
        }
    }

    private final List<One> all = new ArrayList<>();
    private int drawn;

    Puppets(ClientLevel level, List<ShowPayloads.Star> stars) {
        for (ShowPayloads.Star star : stars) {
            Actor actor = new Actor(level, star.id(), star.name());
            for (int i = 0; i < SLOTS.size(); i++) {
                actor.setItemSlot(SLOTS.get(i), star.armor().get(i).copy());
            }
            all.add(new One(actor, Dance.of(star.dance())));
        }
    }

    void dance(UUID id, Dance dance, double time) {
        for (One one : all) {
            if (one.actor.getUUID().equals(id) && one.dance != dance) {
                one.before = one.dance;
                one.dance = dance;
                one.changed = time;
            }
        }
    }

    /** Son karede çizilenler. */
    int drawn() {
        return drawn;
    }

    int size() {
        return all.size();
    }

    /** Oyuncunun o andaki duruşu. */
    DancePose pose(int index, double time, double beat) {
        One one = all.get(index);
        DancePose now = DancePose.of(one.dance, beat, index);
        double part = (time - one.changed) / CHANGE_SECONDS;
        return part >= 1 ? now : DancePose.blend(DancePose.of(one.before, beat, index), now, part);
    }

    /** Sahnedekilerin başlarının üstü; adlar buraya yazılır. */
    List<double[]> heads(StageScene scene, double time, double beat) {
        List<double[]> heads = new ArrayList<>();
        for (int i = 0; i < Math.min(all.size(), scene.places().size()); i++) {
            StageScene.Place place = scene.places().get(i);
            DancePose pose = pose(i, time, beat);
            heads.add(new double[] {place.x() + pose.x, StageScene.FLOOR + place.y() + 2.12 + Math.max(-.4, pose.y), place.z() + pose.z});
        }
        return heads;
    }

    void submit(StageScene scene, double time, double beat, Vec3 center, CameraRenderState camera, PoseStack pose, SubmitNodeCollector collector) {
        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        drawn = 0;
        for (int i = 0; i < Math.min(all.size(), scene.places().size()); i++) {
            One one = all.get(i);
            StageScene.Place place = scene.places().get(i);
            DancePose dance = pose(i, time, beat);
            double turn = Math.toRadians(place.yaw() + dance.yaw);
            double x = center.x + place.x() + dance.x * Math.cos(turn) - dance.z * Math.sin(turn);
            double y = center.y + StageScene.FLOOR + place.y() + dance.y;
            double z = center.z + place.z() + dance.x * Math.sin(turn) + dance.z * Math.cos(turn);
            one.actor.setPos(x, y, z);
            one.actor.setOldPosAndRot();
            EntityRenderState state = one.broken ? null : read(dispatcher, one);
            if (!(state instanceof AvatarRenderState avatar)) {
                continue;
            }
            avatar.x = x;
            avatar.y = y;
            avatar.z = z;
            avatar.bodyRot = (float) (place.yaw() + dance.yaw);
            avatar.yRot = 0;
            avatar.xRot = 0;
            avatar.isSpectator = false;
            avatar.isInvisible = false;
            avatar.isInvisibleToPlayer = false;
            avatar.isCrouching = false;
            avatar.nameTag = null;
            avatar.scoreText = null;
            avatar.outlineColor = EntityRenderState.NO_OUTLINE;
            avatar.lightCoords = LightCoordsUtil.FULL_BRIGHT;
            avatar.shadowPieces.clear();
            avatar.setRenderData(POSE, dance);
            drawn++;
            dispatcher.submit(avatar, camera, x - camera.pos.x, y - camera.pos.y, z - camera.pos.z, pose, collector);
        }
    }

    /** Başka bir modun eklediği görünüm okunamazsa oyuncu çizilmez, oyun düşmez. */
    private static EntityRenderState read(EntityRenderDispatcher dispatcher, One one) {
        try {
            return dispatcher.extractEntity(one.actor, 1);
        } catch (RuntimeException e) {
            one.broken = true;
            Throwable cause = e.getCause() == null ? e : e.getCause();
            KuleSavasi.LOGGER.error("Sahnedeki oyuncu çizilemedi: {} {}", cause, List.of(cause.getStackTrace()).stream().limit(6).toList(), e);
            return null;
        }
    }

    /** Duruşu modelin parçalarına uygular; parçalar başlangıç yerlerinden kaydırılır. */
    public static void apply(DancePose pose, ModelPart... parts) {
        for (int i = 0; i < parts.length; i++) {
            ModelPart part = parts[i];
            PartPose start = part.getInitialPose();
            part.setPos(start.x() + (float) pose.shift[i][0], start.y() + (float) pose.shift[i][1], start.z() + (float) pose.shift[i][2]);
            part.setRotation((float) pose.turn[i][0], (float) pose.turn[i][1], (float) pose.turn[i][2]);
        }
    }
}
