package com.cayadev.kulesavasi.gun;

import com.cayadev.kulesavasi.core.ActionType;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.gun.BallisticsMath;
import com.cayadev.kulesavasi.core.gun.BallisticsMath.HitZone;
import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.core.gun.GunState;
import com.cayadev.kulesavasi.rules.WorldGuard;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.StainedGlassBlock;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Adımlı Balistik Motoru:
 * - Gerçekçi yerçekimi düşüşü (gravity drop) ile kademeli mermi izi
 * - Cam bloklarını kırma (WorldGuard izinlerine saygılı)
 * - İnce/yumuşak blok delme (yaprak, yün, halı, ahşap kapak: %65 hasar)
 * - Hassas Kafa / Gövde / Uzuv isabet bölgesi sınıflandırması
 * - Gecikme telafili oyuncu kutusu + Hedef Kuklası + Klon hedef tespiti.
 */
public final class Ballistics {
    private static final int STEPS = 8;

    public record ShotHit(
            Vec3 endPos,
            double distance,
            double penetrationMult,
            UUID victimPlayer,
            TargetDummyEntity dummy,
            Guns.Target otherTarget,
            LivingEntity testEntity,
            HitZone zone,
            boolean hitSolidBlock,
            Direction face,
            BlockPos block
    ) {
        public ShotHit(Vec3 endPos, double distance, double penetrationMult, UUID victimPlayer, TargetDummyEntity dummy,
                       Guns.Target otherTarget, LivingEntity testEntity, HitZone zone, boolean hitSolidBlock) {
            this(endPos, distance, penetrationMult, victimPlayer, dummy, otherTarget, testEntity, zone, hitSolidBlock, null, null);
        }
    }

    private Ballistics() {
    }

    public static ShotHit traceShot(
            ServerLevel level,
            ServerPlayer shooter,
            Match match,
            PlayerState shooterState,
            Gun gun,
            GunState gunState,
            Vec3 eye,
            Vec3 baseDir,
            int rewindTicks,
            Map<UUID, List<AABB>> playerHistory,
            List<Guns.Target> extraTargets
    ) {
        double maxRange = gun.range();
        double stepLen = maxRange / STEPS;
        int penetratedSoft = 0;
        Vec3 cur = eye;
        double traveled = 0;

        for (int s = 1; s <= STEPS; s++) {
            double nextDist = s * stepLen;
            double drop = BallisticsMath.gravityDropAtDistance(gun, nextDist);
            Vec3 next = eye.add(baseDir.scale(nextDist)).add(0, -drop, 0);

            // 1. Blok çarpışması
            BlockHitResult wall = level.clip(new ClipContext(cur, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter));
            Vec3 segEnd = wall.getType() == HitResult.Type.MISS ? next : wall.getLocation();

            // 2. Bu segmentteki en yakın varlık isabeti
            ShotHit entityHit = checkEntities(level, shooter, match, shooterState, cur, segEnd, traveled, penetratedSoft, rewindTicks, playerHistory, extraTargets);
            if (entityHit != null) {
                return entityHit;
            }

            if (wall.getType() != HitResult.Type.MISS) {
                BlockPos hitPos = wall.getBlockPos();
                BlockState bState = level.getBlockState(hitPos);
                // Cam kırma (WorldGuard saygılı)
                if (isGlass(bState)) {
                    if (!WorldGuard.isArena(level) || WorldGuard.check(level, hitPos, WorldGuard.actorOf(shooter), ActionType.BREAK).allowed()) {
                        level.destroyBlock(hitPos, false, shooter);
                    } else {
                        level.playSound(null, hitPos, SoundEvents.GLASS_HIT, SoundSource.BLOCKS, 0.7F, 1.2F);
                    }
                    cur = wall.getLocation().add(baseDir.scale(0.18));
                    traveled = eye.distanceTo(cur);
                    continue;
                }
                // Yumuşak/ince blok delme (en fazla 1 blok)
                if (penetratedSoft < 1 && isSoftPenetrable(bState)) {
                    penetratedSoft++;
                    level.sendParticles(ParticleTypes.SMOKE, wall.getLocation().x, wall.getLocation().y, wall.getLocation().z, 2, 0.05, 0.05, 0.05, 0.02);
                    cur = wall.getLocation().add(baseDir.scale(0.45));
                    traveled = eye.distanceTo(cur);
                    continue;
                }
                // Katı duvara çarpma kıvılcımı
                spawnImpactSparks(level, wall.getLocation());
                return new ShotHit(wall.getLocation(), eye.distanceTo(wall.getLocation()),
                        BallisticsMath.penetrationMultiplier(penetratedSoft), null, null, null, null, HitZone.BODY, true,
                        wall.getDirection(), hitPos);
            }

            cur = next;
            traveled = nextDist;
        }

        return new ShotHit(cur, maxRange, BallisticsMath.penetrationMultiplier(penetratedSoft), null, null, null, null, HitZone.BODY, false);
    }

    private static ShotHit checkEntities(
            ServerLevel level,
            ServerPlayer shooter,
            Match match,
            PlayerState shooterState,
            Vec3 start,
            Vec3 end,
            double priorDist,
            int penetratedSoft,
            int rewindTicks,
            Map<UUID, List<AABB>> playerHistory,
            List<Guns.Target> extraTargets
    ) {
        double nearestSqr = start.distanceToSqr(end);
        UUID victimPlayer = null;
        TargetDummyEntity dummyHit = null;
        Guns.Target otherHit = null;
        LivingEntity testEntity = null;
        HitZone hitZone = HitZone.BODY;
        Vec3 bestPos = end;

        // Maç içindeki rakip oyuncular (gecikme telafili)
        if (match != null && shooterState != null) {
            for (PlayerState enemy : match.players()) {
                if (enemy.team() == shooterState.team() || !enemy.alive()) {
                    continue;
                }
                List<AABB> history = playerHistory.get(enemy.id());
                if (history == null || history.isEmpty()) {
                    continue;
                }
                AABB box = history.get(Math.min(rewindTicks, history.size() - 1)).inflate(0.10);
                Optional<Vec3> clip = box.contains(start) ? Optional.of(start) : box.clip(start, end);
                if (clip.isPresent()) {
                    double dSqr = start.distanceToSqr(clip.get());
                    if (dSqr < nearestSqr) {
                        nearestSqr = dSqr;
                        bestPos = clip.get();
                        victimPlayer = enemy.id();
                        dummyHit = null;
                        otherHit = null;
                        testEntity = null;
                        hitZone = BallisticsMath.classifyHitZone(box.minY, box.maxY, bestPos.y);
                    }
                }
            }
        }

        // Klonlar vb. ek hedefler
        for (Guns.Target target : extraTargets) {
            if (shooterState != null && target.team() == shooterState.team()) {
                continue;
            }
            AABB box = target.box();
            Optional<Vec3> clip = box.clip(start, end);
            if (clip.isPresent()) {
                double dSqr = start.distanceToSqr(clip.get());
                if (dSqr < nearestSqr) {
                    nearestSqr = dSqr;
                    bestPos = clip.get();
                    victimPlayer = null;
                    dummyHit = null;
                    otherHit = target;
                    testEntity = null;
                    hitZone = BallisticsMath.classifyHitZone(box.minY, box.maxY, bestPos.y);
                }
            }
        }

        // Hedef Kuklası ve Yaratıcı/serbest test canlıları
        AABB sweep = new AABB(start, end).inflate(0.5);
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, sweep)) {
            if (living == shooter || !living.isAlive()) {
                continue;
            }
            if (living instanceof ServerPlayer && match != null && shooterState != null) {
                continue; // Maç oyuncuları yukarıda gecikme telafisiyle işlendi
            }
            AABB box = living.getBoundingBox().inflate(0.10);
            Optional<Vec3> clip = box.contains(start) ? Optional.of(start) : box.clip(start, end);
            if (clip.isPresent()) {
                double dSqr = start.distanceToSqr(clip.get());
                if (dSqr < nearestSqr) {
                    nearestSqr = dSqr;
                    bestPos = clip.get();
                    victimPlayer = null;
                    otherHit = null;
                    hitZone = BallisticsMath.classifyHitZone(box.minY, box.maxY, bestPos.y);
                    if (living instanceof TargetDummyEntity dummy) {
                        dummyHit = dummy;
                        testEntity = null;
                    } else if (match == null || shooter.getAbilities().instabuild) {
                        dummyHit = null;
                        testEntity = living;
                    }
                }
            }
        }

        if (victimPlayer == null && dummyHit == null && otherHit == null && testEntity == null) {
            return null;
        }
        return new ShotHit(bestPos, priorDist + Math.sqrt(nearestSqr),
                BallisticsMath.penetrationMultiplier(penetratedSoft),
                victimPlayer, dummyHit, otherHit, testEntity, hitZone, false);
    }

    private static boolean isGlass(BlockState state) {
        return state.is(Blocks.GLASS)
                || state.is(Blocks.GLASS_PANE)
                || state.is(Blocks.TINTED_GLASS)
                || state.getBlock() instanceof StainedGlassBlock
                || state.getBlock() instanceof StainedGlassPaneBlock
                || (state.getBlock() instanceof TransparentBlock && state.getBlock().getExplosionResistance() <= 0.5F);
    }

    private static boolean isSoftPenetrable(BlockState state) {
        return state.is(BlockTags.LEAVES)
                || state.is(BlockTags.WOOL)
                || state.is(BlockTags.WOOL_CARPETS)
                || state.is(BlockTags.WOODEN_TRAPDOORS)
                || state.is(BlockTags.WOODEN_FENCES)
                || state.getBlock() instanceof IronBarsBlock;
    }

    private static void spawnImpactSparks(ServerLevel level, Vec3 stop) {
        level.sendParticles(ParticleTypes.CRIT, stop.x, stop.y, stop.z, 6, 0.08, 0.08, 0.08, 0.16);
        level.sendParticles(new DustParticleOptions(0xD8D4CC, 0.72F), stop.x, stop.y, stop.z, 4, 0.08, 0.08, 0.08, 0.04);
        level.sendParticles(ParticleTypes.SMOKE, stop.x, stop.y, stop.z, 2, 0.05, 0.05, 0.05, 0.02);
    }
}
