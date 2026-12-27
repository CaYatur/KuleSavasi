package com.cayadev.kulesavasi.trap;

import com.cayadev.kulesavasi.core.Blast;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.SmokeCloud;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.game.ModAttachments;
import com.cayadev.kulesavasi.game.Origin;
import com.cayadev.kulesavasi.item.ModParticles;
import com.cayadev.kulesavasi.net.SmokePayload;
import com.cayadev.kulesavasi.rules.Context;
import com.cayadev.kulesavasi.rules.WorldGuard;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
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
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * Özel patlayıcıların ateşlenmesi, TNT topu itkisi ve geliştirilmiş alan/görsel/ses etkileri.
 * Özel TNT patlatma sınırı yoktur: sahip olunan veya çalınan tüm özel TNT'ler patlatılabilir.
 */
public final class Blasts {
    private static final int PER_TICK = 48;
    private static int tick = -1;
    private static int exploded;
    private static final List<SmokeCloud> ACTIVE_SMOKES = new ArrayList<>();

    /** Büyük TNT: yalnız toprak, doğal taş ve zayıf bloklar. */
    private static final ExplosionDamageCalculator WEAK_ONLY = new ExplosionDamageCalculator() {
        @Override
        public boolean shouldBlockExplode(Explosion explosion, BlockGetter level, BlockPos pos, BlockState state, float power) {
            return weak(state) && super.shouldBlockExplode(explosion, level, pos, state, power);
        }
    };

    private Blasts() {
    }

    public static int activeSmokeCount() {
        return ACTIVE_SMOKES.size();
    }

    static boolean weak(BlockState state) {
        return state.getBlock().getExplosionResistance() <= 3.5F || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.DIRT) || state.is(BlockTags.SAND);
    }

    /** Patlayıcıyı yakar (normal TNT ile aynı fizik, dispenser/ateş/redstone/patlama destekli). */
    public static boolean prime(ServerLevel level, BlockPos pos, Block block, @Nullable Entity igniter, int fuse, @Nullable Origin origin) {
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
        // 0.8.1: Tüm özel TNT'lerde (Kule Delici dahil) kullanım/patlatma kotası tamamen kaldırıldı.
        return true;
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (ACTIVE_SMOKES.isEmpty()) {
            return;
        }
        List<SmokeCloud> next = new ArrayList<>(ACTIVE_SMOKES.size());
        for (SmokeCloud cloud : ACTIVE_SMOKES) {
            SmokeCloud ticked = cloud.ticked();
            if (!ticked.expired()) {
                next.add(ticked);
            }
        }
        ACTIVE_SMOKES.clear();
        ACTIVE_SMOKES.addAll(next);
        if (event.getServer().getTickCount() % 4 == 0 || ACTIVE_SMOKES.isEmpty()) {
            SmokePayload payload = ACTIVE_SMOKES.isEmpty() ? SmokePayload.EMPTY : new SmokePayload(List.copyOf(ACTIVE_SMOKES));
            for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
                if (player.connection.hasChannel(SmokePayload.TYPE)) {
                    PacketDistributor.sendToPlayer(player, payload);
                }
            }
        }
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
            case BIG -> {
                // Genişletilmiş 8.5 yarıçaplı ağır yıkım + şok dalgası halkası.
                level.explode(tnt, null, WEAK_ONLY, at.x, at.y, at.z, 8.5F, false, Level.ExplosionInteraction.TNT);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 4.5F, 0.65F);
                shockwaveRing(level, at, 7.0, 0xFF7B29, 36);
                level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y + 0.5, at.z, 3, 1.5, 1.0, 1.5, 0);
                level.sendParticles(ParticleTypes.FLAME, at.x, at.y + 0.6, at.z, 45, 2.5, 1.5, 2.5, 0.14);
                propelTnt(level, tnt, at, 11.0, 2.1);
            }
            case PUSH -> {
                // Genişletilmiş 11 blokluk rüzgâr şok dalgası + güçlü TNT topu itkisi.
                level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 2, 0.6, 0.6, 0.6, 0);
                level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 0.4, at.z, 48, 2.6, 0.8, 2.6, 0.25);
                shockwaveRing(level, at, 9.5, 0x7CE8FF, 44);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 3.8F, 1.35F);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.BLOCKS, 3.0F, 0.85F);
                for (LivingEntity one : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(11))) {
                    Vec3 away = one.position().add(0, 0.9, 0).subtract(at);
                    double distance = away.length();
                    if (distance < 11 && free(one)) {
                        double factor = 2.85 * (1 - distance / 11);
                        Vec3 dir = distance < 0.05 ? new Vec3(0, 1, 0) : away.normalize();
                        one.setDeltaMovement(one.getDeltaMovement().add(dir.scale(factor)).add(0, 0.45, 0));
                        one.syncVelocity = true;
                    }
                }
                propelTnt(level, tnt, at, 11.5, 2.8);
            }
            case SMOKE -> {
                propelTnt(level, tnt, at, 7.0, 1.0);
                cloud(game, level, at);
            }
            case FIRE -> {
                propelTnt(level, tnt, at, 7.5, 1.2);
                fire(game, level, tnt, at);
            }
            case BREACH -> {
                propelTnt(level, tnt, at, 7.0, 1.4);
                breach(level, at);
            }
        }
    }

    private static void shockwaveRing(ServerLevel level, Vec3 at, double radius, int rgb, int count) {
        DustParticleOptions dust = new DustParticleOptions(rgb, 1.8F);
        for (int i = 0; i < count; i++) {
            double ang = Math.PI * 2 * i / count;
            for (double r : new double[] {radius * 0.45, radius * 0.85}) {
                level.sendParticles(dust, at.x + Math.cos(ang) * r, at.y + 0.35, at.z + Math.sin(ang) * r, 1, 0.1, 0.1, 0.1, 0.02);
            }
        }
    }

    /** Yakındaki ateşlenmiş TNT'lere (normal ve özel) TNT topu itkisi uygular. */
    static void propelTnt(ServerLevel level, PrimedTnt source, Vec3 at, double radius, double power) {
        for (PrimedTnt other : level.getEntitiesOfClass(PrimedTnt.class, new AABB(at, at).inflate(radius))) {
            if (other == source || !other.isAlive()) {
                continue;
            }
            double[] impulse = Blast.knockback(other.getX() - at.x, other.getY() + 0.49 - at.y, other.getZ() - at.z, radius, power);
            if (impulse[0] != 0 || impulse[1] != 0 || impulse[2] != 0) {
                other.setDeltaMovement(other.getDeltaMovement().add(impulse[0], impulse[1], impulse[2]));
                other.syncVelocity = true;
            }
        }
    }

    /** Yerdeki ve esir oyuncu savrulmaz. */
    private static boolean free(LivingEntity one) {
        return !(one instanceof ServerPlayer player) || !player.isSpectator() && com.cayadev.kulesavasi.rules.Hands.tied(player).allowed();
    }

    /** CS2 tarzı hacimsel beyaz sis bulutu: körlük vermez, 10 blokluk yoğun beyaz kubbe + içeride beyaz sis! */
    /** Sis Bombası ve Sis TNT'si için CS2 hacimsel beyaz sis bulutu oluşturur. */
    public static void spawnSmokeCloud(ServerLevel level, Vec3 at) {
        GameService game = GameService.get();
        if (game != null) {
            cloud(game, level, at);
        }
    }

    private static void cloud(GameService game, ServerLevel level, Vec3 at) {
        level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 2.8F, 0.65F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.BLOCKS, 1.8F, 0.7F);
        SmokeCloud initial = new SmokeCloud(at.x, at.y, at.z, SmokeCloud.DEFAULT_RADIUS, 0, SmokeCloud.DEFAULT_DURATION);
        ACTIVE_SMOKES.add(initial);
        SmokePayload payload = new SmokePayload(List.copyOf(ACTIVE_SMOKES));
        for (ServerPlayer p : level.players()) {
            if (p.connection.hasChannel(SmokePayload.TYPE)) {
                PacketDistributor.sendToPlayer(p, payload);
            }
        }
        // İlk güçlü hacimsel şişme dalgası (14 blokluk geniş ve yoğun CS2 beyaz sis kubbesi).
        level.sendParticles(ModParticles.WHITE_SMOKE.get(), at.x, at.y + 1.4, at.z, 64, 3.6, 1.8, 3.6, 0.08);
        game.traps().effects().run(SmokeCloud.DEFAULT_DURATION, age -> {
            if (age % 2 == 0) {
                double expand = Math.min(1.0, (age + 5) / 24.0);
                double r = SmokeCloud.DEFAULT_RADIUS * 0.74 * expand;
                double h = SmokeCloud.DEFAULT_RADIUS * 0.46 * expand;
                int count = age < 390 ? 34 : 14;
                level.sendParticles(ModParticles.WHITE_SMOKE.get(), at.x, at.y + h * 0.52, at.z, count, r * 0.68, h * 0.46, r * 0.68, 0.02);
                if (age < 380 && age % 4 == 0) {
                    // Kubbenin dış çeperinde dolgun yumuşak bulut halkası.
                    double ang = age * 0.35;
                    double ringR = r * 0.62;
                    level.sendParticles(ModParticles.WHITE_SMOKE.get(),
                            at.x + Math.cos(ang) * ringR, at.y + 1.6, at.z + Math.sin(ang) * ringR,
                            8, 1.8, 1.2, 1.8, 0.015);
                }
            }
            return true;
        });
    }

    /** Özel modlu Alev TNT patlaması: genişleyen ateş şok dalgası, yükselen INFERNO_FLAME alev topları ve kor kıvılcımları. */
    private static void fire(GameService game, ServerLevel level, PrimedTnt tnt, Vec3 at) {
        level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 3.6F, 0.68F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 2.8F, 1.05F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.BLAZE_SHOOT, SoundSource.BLOCKS, 2.6F, 0.72F);
        shockwaveRing(level, at, 6.8, 0xFF5A14, 42);
        shockwaveRing(level, at, 3.8, 0xFFD038, 28);
        // İlk güçlü özel alev topu patlaması + yükselen korlar.
        level.sendParticles(ModParticles.INFERNO_FLAME.get(), at.x, at.y + 0.9, at.z, 48, 2.4, 1.1, 2.4, 0.09);
        level.sendParticles(ParticleTypes.LAVA, at.x, at.y + 0.6, at.z, 42, 3.0, 0.9, 3.0, 0.18);
        game.traps().effects().run(280, age -> {
            if (age % 3 == 0) {
                double r = Math.min(6.2, 2.2 + age * 0.18);
                int plumes = age < 220 ? 18 : 8;
                level.sendParticles(ModParticles.INFERNO_FLAME.get(), at.x, at.y + 0.55, at.z, plumes, r * 0.52, 0.55, r * 0.52, 0.03);
                level.sendParticles(ParticleTypes.FLAME, at.x, at.y + 0.3, at.z, 26, r * 0.55, 0.45, r * 0.55, 0.03);
                if (age % 6 == 0 && age < 240) {
                    double ang = age * 0.45;
                    level.sendParticles(ParticleTypes.LAVA, at.x + Math.cos(ang) * (r * 0.55), at.y + 0.4, at.z + Math.sin(ang) * (r * 0.55), 3, 0.4, 0.5, 0.4, 0.06);
                }
            }
            if (age % 10 == 0) {
                for (LivingEntity one : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(6.8, 2.8, 6.8))) {
                    if (one.position().distanceTo(at) <= 6.8) {
                        one.igniteForSeconds(4);
                        one.hurtServer(level, level.damageSources().explosion(tnt, tnt.getOwner()), 2.0F);
                    }
                }
            }
            return true;
        });
    }

    /** Sahte İkmal Sandığı: gerçek blok patlaması + etrafta gerçek alevler + özel INFERNO_FLAME alev/kor dalgası. */
    public static void infernoCrate(GameService game, ServerLevel level, BlockPos center, Vec3 at) {
        level.explode(null, level.damageSources().explosion(null, null), null, at.x, at.y, at.z, 3.6F, true, Level.ExplosionInteraction.TNT);
        Match match = game.match();
        if (match != null) {
            var rng = level.getRandom();
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    if (dx * dx + dz * dz > 18 || rng.nextFloat() > 0.55F) {
                        continue;
                    }
                    for (int dy = 2; dy >= -2; dy--) {
                        BlockPos p = center.offset(dx, dy, dz);
                        var zone = match.zoneAt(p.getX(), p.getY(), p.getZ()).type();
                        if ((zone == com.cayadev.kulesavasi.core.ZoneType.STRIP || zone == com.cayadev.kulesavasi.core.ZoneType.TEAM_AREA)
                                && level.getBlockState(p).isAir()
                                && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) {
                            Context.asSystem(() -> level.setBlockAndUpdate(p, Blocks.FIRE.defaultBlockState()));
                            break;
                        }
                    }
                }
            }
        }
        level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 3.6F, 0.68F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 2.8F, 1.0F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.BLAZE_SHOOT, SoundSource.BLOCKS, 2.6F, 0.72F);
        shockwaveRing(level, at, 6.8, 0xFF5A14, 42);
        shockwaveRing(level, at, 3.8, 0xFFD038, 28);
        level.sendParticles(ModParticles.INFERNO_FLAME.get(), at.x, at.y + 0.9, at.z, 48, 2.4, 1.1, 2.4, 0.09);
        level.sendParticles(ParticleTypes.LAVA, at.x, at.y + 0.6, at.z, 42, 3.0, 0.9, 3.0, 0.18);
        for (LivingEntity one : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(6.8, 3.0, 6.8))) {
            if (one.position().distanceTo(at) <= 6.8) {
                one.igniteForSeconds(5);
            }
        }
        game.traps().effects().run(200, age -> {
            if (age % 3 == 0) {
                double r = Math.min(6.0, 2.2 + age * 0.18);
                int plumes = age < 160 ? 18 : 8;
                level.sendParticles(ModParticles.INFERNO_FLAME.get(), at.x, at.y + 0.55, at.z, plumes, r * 0.52, 0.55, r * 0.52, 0.03);
                level.sendParticles(ParticleTypes.FLAME, at.x, at.y + 0.3, at.z, 26, r * 0.55, 0.45, r * 0.55, 0.03);
                if (age % 6 == 0 && age < 180) {
                    double ang = age * 0.45;
                    level.sendParticles(ParticleTypes.LAVA, at.x + Math.cos(ang) * (r * 0.55), at.y + 0.4, at.z + Math.sin(ang) * (r * 0.55), 3, 0.4, 0.5, 0.4, 0.06);
                }
            }
            if (age % 15 == 0) {
                for (LivingEntity one : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(6.2, 2.8, 6.2))) {
                    if (one.position().distanceTo(at) <= 6.2) {
                        one.igniteForSeconds(4);
                        one.hurtServer(level, level.damageSources().inFire(), 1.5F);
                    }
                }
            }
            return true;
        });
    }

    /** Kule Delici TNT: 3x3 güçlendirilmiş delme patlaması (duvar/taban kuralla korunur). */
    private static void breach(ServerLevel level, Vec3 at) {
        BlockPos center = BlockPos.containing(at);
        Direction best = Direction.DOWN;
        for (Direction side : List.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.DOWN, Direction.UP)) {
            BlockPos next = center.relative(side);
            BlockState state = level.getBlockState(next);
            if (!state.isAir() && state.getFluidState().isEmpty() && !state.is(Blocks.BEDROCK)) {
                best = side;
                break;
            }
        }
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 1, 0.3, 0.3, 0.3, 0);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 36, 1.2, 1.2, 1.2, 0.25);
        shockwaveRing(level, at, 4.5, 0xFFB830, 24);
        level.playSound(null, center, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 3.2F, 1.45F);
        level.playSound(null, center, SoundEvents.ANVIL_BREAK, SoundSource.BLOCKS, 2.0F, 0.7F);
        BlockPos faceCenter = center.relative(best);
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                for (int d = 0; d <= 1; d++) {
                    BlockPos target = switch (best.getAxis()) {
                        case X -> faceCenter.offset(best.getStepX() * d, a, b);
                        case Y -> faceCenter.offset(a, best.getStepY() * d, b);
                        case Z -> faceCenter.offset(a, b, best.getStepZ() * d);
                    };
                    BlockState state = level.getBlockState(target);
                    if (!state.isAir() && state.getFluidState().isEmpty() && !state.is(Blocks.BEDROCK)) {
                        level.destroyBlock(target, false);
                    }
                }
            }
        }
    }
}
