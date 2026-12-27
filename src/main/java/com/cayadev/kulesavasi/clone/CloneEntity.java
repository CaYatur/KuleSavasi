package com.cayadev.kulesavasi.clone;

import com.cayadev.kulesavasi.core.TeamColor;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Oyuncunun sahte kopyası. Rakibin bilgisayarına gerçek bir oyuncu olarak gönderilir: tür, zırh, dış
 * görünüş aynıdır, yalnız oyuncu listesinde görünmez.
 */
public final class CloneEntity extends PathfinderMob {
    /** Kontrol eden oyuncunun son tuşları; otomatik kipteyken null. */
    Steer steer;
    UUID owner;
    TeamColor team;
    /** Çıkan oyuncunun geride kalan bedeni mi. */
    boolean body;

    record Steer(float forward, float strafe, boolean jump, boolean sneak, boolean sprint, float yaw, float pitch) {
    }

    /** Kontrol edilirken yol bulmanın yerine oyuncunun tuşlarını uygular. */
    private static final class Drive extends MoveControl<CloneEntity> {
        private final CloneEntity clone;

        Drive(CloneEntity clone) {
            super(clone);
            this.clone = clone;
        }

        @Override
        public void tick() {
            Steer steer = clone.steer;
            if (steer == null) {
                super.tick();
                return;
            }
            clone.setYRot(steer.yaw());
            clone.setYBodyRot(steer.yaw());
            clone.setYHeadRot(steer.yaw());
            clone.setXRot(steer.pitch());
            clone.setShiftKeyDown(steer.sneak());
            boolean sprinting = steer.sprint() && steer.forward() > 0.1F && !steer.sneak();
            clone.setSprinting(sprinting);
            // 1:1 oyuncu benzeri akıcı WASD hızı (#34, #35).
            double speed = sprinting ? 0.285 : steer.sneak() ? 0.095 : 0.215;
            double fwd = steer.forward();
            double str = steer.strafe();
            double len = Math.hypot(fwd, str);
            Vec3 cur = clone.getDeltaMovement();
            if (len > 1e-4) {
                fwd /= len;
                str /= len;
                double rad = Math.toRadians(steer.yaw());
                double sin = Math.sin(rad);
                double cos = Math.cos(rad);
                double vx = (-sin * fwd + cos * str) * speed;
                double vz = (cos * fwd + sin * str) * speed;
                double blend = clone.onGround() ? 0.65 : 0.25;
                clone.setDeltaMovement(cur.x + (vx - cur.x) * blend, cur.y, cur.z + (vz - cur.z) * blend);
            } else if (clone.onGround()) {
                clone.setDeltaMovement(cur.x * 0.45, cur.y, cur.z * 0.45);
            }
            clone.setZza(0);
            clone.setXxa(0);
            if (steer.jump() && clone.onGround()) {
                clone.jumpFromGround();
            }
            clone.needsSync = true;
        }
    }

    public CloneEntity(EntityType<? extends CloneEntity> type, Level level) {
        super(type, level);
        this.moveControl = new Drive(this);
        this.xpReward = 0;
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.32).add(Attributes.FOLLOW_RANGE, 32).add(Attributes.ATTACK_DAMAGE, 0);
    }

    public UUID owner() {
        return owner;
    }

    public TeamColor teamColor() {
        return team;
    }

    public boolean isBody() {
        return body;
    }

    // --- Rakibin gördüğü

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity tracker) {
        return new ClientboundAddEntityPacket(getId(), getUUID(), getX(), getY(), getZ(), getXRot(), getYRot(), EntityTypes.PLAYER, 0, getDeltaMovement(), getYHeadRot());
    }

    /** Dış görünüş katmanları sahibininkiyle aynı olsun. */
    @Override
    public void startSeenByPlayer(ServerPlayer viewer) {
        super.startSeenByPlayer(viewer);
        Clones.dress(this, viewer);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PLAYER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PLAYER_DEATH;
    }

    // --- Kurallar

    /** Zırhı yalnız görüntüdür. */
    @Override
    protected float getDamageAfterArmorAbsorb(DamageSource source, float damage) {
        return damage;
    }

    @Override
    protected float getDamageAfterMagicAbsorb(DamageSource source, float damage) {
        return damage;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (!Clones.mayHurt(this, source)) {
            return false;
        }
        return super.hurtServer(level, source, amount);
    }

    @Override
    public void die(DamageSource source) {
        // Yere düşmez, eşya bırakmaz: duman olur.
        Clones.died(this);
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, net.minecraft.world.entity.Entity target) {
        return false;
    }

    @Override
    public boolean canPickUpLoot() {
        return false;
    }

    @Override
    protected void doPush(net.minecraft.world.entity.Entity entity) {
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected boolean shouldDropLoot(ServerLevel level) {
        return false;
    }

    void copy(ServerPlayer player) {
        for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND)) {
            setItemSlot(slot, player.getItemBySlot(slot).copy());
        }
    }

    /** Kapı ve şalter kullanma yalnız kontrol edilirken. */
    BlockPos lookedAt(double range) {
        Vec3 eye = getEyePosition();
        var hit = level().clip(new net.minecraft.world.level.ClipContext(eye, eye.add(getLookAngle().scale(range)), net.minecraft.world.level.ClipContext.Block.OUTLINE,
                net.minecraft.world.level.ClipContext.Fluid.NONE, this));
        return hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK ? hit.getBlockPos() : null;
    }

    static boolean isPlayer(LivingEntity entity) {
        return entity instanceof Player || entity instanceof CloneEntity;
    }
}
