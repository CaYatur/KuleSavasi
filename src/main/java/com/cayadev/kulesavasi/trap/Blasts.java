package com.cayadev.kulesavasi.trap;

import com.cayadev.kulesavasi.core.Blast;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.TeamState;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.game.ModAttachments;
import com.cayadev.kulesavasi.game.Origin;
import com.cayadev.kulesavasi.rules.Context;
import com.cayadev.kulesavasi.rules.WorldGuard;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jspecify.annotations.Nullable;

/** Yeni patlayıcıların ateşlenmesi ve etkisi. Yanarken hepsi oyunun TNT'sidir, yalnız sonu farklıdır. */
public final class Blasts {
    /** Bir tick'te patlayan TNT sayısı; fazlası bir sonraki tick'e kalır, sunucu takılmaz. */
    private static final int PER_TICK = 24;
    private static int tick = -1;
    private static int exploded;

    /** Büyük TNT: yalnız toprak, doğal taş ve zayıf bloklar. */
    private static final ExplosionDamageCalculator WEAK_ONLY = new ExplosionDamageCalculator() {
        @Override
        public boolean shouldBlockExplode(Explosion explosion, BlockGetter level, BlockPos pos, BlockState state, float power) {
            return weak(state) && super.shouldBlockExplode(explosion, level, pos, state, power);
        }
    };

    private Blasts() {
    }

    static boolean weak(BlockState state) {
        return state.getBlock().getExplosionResistance() <= 3.5F || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.DIRT) || state.is(BlockTags.SAND);
    }

    /**
     * Patlayıcıyı yakar.
     *
     * @param origin sahibi biliniyorsa; yoksa ateşleyenden veya bulunduğu alandan bulunur
     * @return takımın hakkı kalmadıysa veya tür kapalıysa false, blok yerinde kalır
     */
    static boolean prime(ServerLevel level, BlockPos pos, Block block, @Nullable Entity igniter, int fuse, @Nullable Origin origin) {
        if (block instanceof BlastBlock blast && !allowed(level, pos, blast.kind(), igniter, origin)) {
            return false;
        }
        PrimedTnt tnt = new PrimedTnt(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, igniter instanceof LivingEntity living ? living : null);
        tnt.setFuse(fuse);
        if (block instanceof BlastBlock blast) {
            tnt.setBlockState(block.defaultBlockState());
            tnt.setData(ModAttachments.BLAST, blast.kind());
        }
        if (origin != null) {
            tnt.setData(ModAttachments.ORIGIN, origin);
        }
        level.addFreshEntity(tnt);
        level.playSound(null, pos, SoundEvents.TNT_PRIMED, SoundSource.BLOCKS, 1, 1);
        return true;
    }

    /** Toptan atılan mermiye türünü verir. */
    public static void dress(PrimedTnt tnt, BlastBlock blast) {
        tnt.setBlockState(blast.defaultBlockState());
        tnt.setData(ModAttachments.BLAST, blast.kind());
    }

    private static boolean allowed(ServerLevel level, BlockPos pos, Blast kind, @Nullable Entity igniter, @Nullable Origin origin) {
        GameService game = GameService.get();
        Match match = game == null || !WorldGuard.isArena(level) ? null : game.match();
        if (match == null || match.phase() != Phase.BATTLE) {
            return true;
        }
        TeamColor team = igniter instanceof ServerPlayer player ? WorldGuard.actorOf(player).team() : origin != null ? origin.teamOrNull() : null;
        if (team == null) {
            team = Context.current().team() != null ? Context.current().team() : WorldGuard.zoneAt(level, pos).owner();
        }
        TeamState state = team == null ? null : match.team(team);
        if (kind == Blast.BREACH && !match.rules().breacher || state != null && !state.useBlast(kind, match.rules())) {
            if (igniter instanceof ServerPlayer player) {
                player.sendOverlayMessage(Component.translatable("kulesavasi.blast.none", Component.translatable("block.kulesavasi." + kind.key() + "_tnt")).withStyle(ChatFormatting.RED));
            }
            return false;
        }
        return true;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onTick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof PrimedTnt tnt) || !(tnt.level() instanceof ServerLevel level) || tnt.getFuse() > 1 || event.isCanceled()
                || !WorldGuard.isArena(level)) {
            return;
        }
        int now = level.getServer().getTickCount();
        if (now != tick) {
            tick = now;
            exploded = 0;
        }
        if (++exploded > PER_TICK) {
            tnt.setFuse(2);
            return;
        }
        if (!tnt.hasData(ModAttachments.BLAST)) {
            return;
        }
        event.setCanceled(true);
        Blast kind = tnt.getData(ModAttachments.BLAST);
        Origin origin = tnt.hasData(ModAttachments.ORIGIN) ? tnt.getData(ModAttachments.ORIGIN) : Origin.NONE;
        tnt.discard();
        Context.push(com.cayadev.kulesavasi.core.Actor.explosion(origin.teamOrNull()));
        try {
            explode(level, tnt, tnt.position().add(0, 0.5, 0), kind);
        } finally {
            Context.pop();
        }
    }

    private static void explode(ServerLevel level, PrimedTnt tnt, Vec3 at, Blast kind) {
        GameService game = GameService.get();
        switch (kind) {
            case BIG -> level.explode(tnt, null, WEAK_ONLY, at.x, at.y, at.z, 6, false, Level.ExplosionInteraction.TNT);
            case PUSH -> {
                level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 1, 0, 0, 0, 0);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 3, 1.4F);
                for (LivingEntity one : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(7))) {
                    Vec3 away = one.position().add(0, 0.9, 0).subtract(at);
                    double distance = away.length();
                    if (distance < 7 && free(one)) {
                        one.setDeltaMovement(one.getDeltaMovement().add(away.normalize().scale(2.2 * (1 - distance / 7))).add(0, 0.35, 0));
                        one.syncVelocity = true;
                    }
                }
            }
            case SMOKE -> cloud(game, level, at);
            case FIRE -> fire(game, level, tnt, at);
            case BREACH -> breach(level, at);
        }
    }

    /** Yerdeki ve esir oyuncu savrulmaz. */
    private static boolean free(LivingEntity one) {
        return !(one instanceof ServerPlayer player) || !player.isSpectator() && com.cayadev.kulesavasi.rules.Hands.tied(player).allowed();
    }

    private static void cloud(GameService game, ServerLevel level, Vec3 at) {
        level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 2, 0.7F);
        game.traps().effects().run(400, age -> {
            if (age % 4 == 0) {
                level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y + 0.5, at.z, 14, 1.6, 0.9, 1.6, 0.003);
                level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.5, at.z, 20, 1.5, 0.9, 1.5, 0);
            }
            for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, new AABB(at, at).inflate(3))) {
                if (!player.isSpectator()) {
                    player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 25, 0, true, false, false));
                }
            }
            return true;
        });
    }

    private static void fire(GameService game, ServerLevel level, PrimedTnt tnt, Vec3 at) {
        level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 2, 0.8F);
        game.traps().effects().run(200, age -> {
            if (age % 3 == 0) {
                level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 16, 0.8, 0.2, 0.8, 0.01);
            }
            if (age % 10 == 0) {
                for (LivingEntity one : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(1.7, 1.2, 1.7))) {
                    one.igniteForSeconds(2);
                    // Sahibi yanan TNT'nin kendisidir; ölüm doğru takıma yazılır.
                    one.hurtServer(level, level.damageSources().explosion(tnt, tnt.getOwner()), 1);
                }
            }
            return true;
        });
    }

    /** En yakın komşu sağlam blok; duvarlar ve taban kuralla korunur. */
    private static void breach(ServerLevel level, Vec3 at) {
        BlockPos pos = BlockPos.containing(at);
        for (Direction side : List.of(Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.UP)) {
            BlockPos next = pos.relative(side);
            BlockState state = level.getBlockState(next);
            if (!state.isAir() && state.getFluidState().isEmpty() && !state.is(Blocks.BEDROCK)) {
                level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 3, 0.3, 0.3, 0.3, 0);
                level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 2, 1.6F);
                level.destroyBlock(next, false);
                return;
            }
        }
    }

}
