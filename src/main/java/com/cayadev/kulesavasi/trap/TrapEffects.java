package com.cayadev.kulesavasi.trap;

import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.trap.HoldLimit;
import com.cayadev.kulesavasi.core.trap.Part;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.game.ModAttachments;
import com.cayadev.kulesavasi.game.Origin;
import com.cayadev.kulesavasi.item.ModItems;
import com.cayadev.kulesavasi.net.ScreenPayload;
import com.cayadev.kulesavasi.rules.WorldGuard;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Tuzak etkilerinin dünyadaki karşılığı ve süren alanlar (gaz, ateş, kaygan zemin). */
public final class TrapEffects {
    /** Süren iş: her tick çağrılır, yanlış dönünce biter. */
    private record Running(IntPredicate step, Runnable end, int[] age) {
    }

    /** Oyuncuyu yavaşlatan veya tutan etki. */
    private record Slow(double speed, boolean noJump, int until) {
    }

    /** Tek yönlü kapı. */
    private record OneWay(BlockPos door, Direction direction, int until) {
    }

    private final GameService game;
    private final Traps traps;
    private final TempBlocks temps;
    private final List<Running> running = new ArrayList<>();
    private final Map<UUID, Slow> slows = new HashMap<>();
    private final Map<UUID, HoldLimit> holds = new HashMap<>();
    private final Map<UUID, Integer> locked = new HashMap<>();
    private final Map<UUID, Integer> marked = new HashMap<>();
    private final List<OneWay> doors = new ArrayList<>();
    private final Set<Entity> spawned = Collections.newSetFromMap(new java.util.IdentityHashMap<>());

    TrapEffects(GameService game, Traps traps) {
        this.game = game;
        this.traps = traps;
        this.temps = new TempBlocks(game);
    }

    public TempBlocks temps() {
        return temps;
    }

    private ServerLevel level() {
        return game.arena();
    }

    private int now() {
        return game.server().getTickCount();
    }

    // --- Süren işler

    void tick(Match match) {
        if (match.paused()) {
            return;
        }
        temps.tick();
        for (Running one : List.copyOf(running)) {
            if (!one.step().test(one.age()[0]++)) {
                running.remove(one);
                one.end().run();
            }
        }
        doors.removeIf(door -> door.until() <= now());
        spawned.removeIf(Entity::isRemoved);
    }

    public void run(int ticks, IntPredicate step) {
        run(ticks, step, () -> {
        });
    }

    private void run(int ticks, IntPredicate step, Runnable end) {
        running.add(new Running(age -> age < ticks && step.test(age), end, new int[1]));
    }

    boolean busy() {
        return !running.isEmpty() || temps.any();
    }

    /** Bütün yarım etkiler biter, geçici bloklar yerine gelir. */
    void clear() {
        List<Running> ending = List.copyOf(running);
        running.clear();
        ending.forEach(one -> one.end().run());
        temps.restoreAll();
        slows.clear();
        holds.clear();
        locked.clear();
        marked.clear();
        doors.clear();
        spawned.forEach(Entity::discard);
        spawned.clear();
    }

    void free(UUID player) {
        slows.remove(player);
        holds.remove(player);
        locked.remove(player);
        marked.remove(player);
    }

    /** Oyuncunun hız çarpanı eksiği: 0 serbest, -1 hiç kımıldayamaz. */
    public double slow(UUID player) {
        Slow slow = slows.get(player);
        return slow == null || slow.until() <= now() ? 0 : slow.speed();
    }

    public boolean grounded(UUID player) {
        Slow slow = slows.get(player);
        return slow != null && slow.until() > now() && slow.noJump();
    }

    public boolean locked(UUID player) {
        return locked.getOrDefault(player, 0) > now();
    }

    /** Takımın gördüğü işaretli rakiplerin yeri. */
    public List<BlockPos> marks(Match match, TeamColor team) {
        List<BlockPos> result = new ArrayList<>();
        marked.forEach((id, until) -> {
            ServerPlayer player = game.server().getPlayerList().getPlayer(id);
            PlayerState state = match.player(id);
            if (until > now() && player != null && state != null && state.team() != team) {
                result.add(player.blockPosition());
            }
        });
        return result;
    }

    /** Oyuncuyu bir süre takımına gösterir; isim yazılmaz. */
    public void mark(UUID player, TeamColor viewer, int ticks) {
        marked.merge(player, now() + ticks, Math::max);
        run(ticks, age -> {
            ServerPlayer target = game.server().getPlayerList().getPlayer(player);
            if (target != null && age % 5 == 0) {
                DustParticleOptions dust = new DustParticleOptions(0xFF4040, 1.5F);
                for (PlayerState mate : game.match().members(viewer)) {
                    ServerPlayer eye = game.server().getPlayerList().getPlayer(mate.id());
                    if (eye != null && WorldGuard.isArena(eye.level())) {
                        for (int i = 0; i < 6; i++) {
                            level().sendParticles(eye, dust, true, true, target.getX(), target.getY() + 2.4 + i * 0.4, target.getZ(), 1, 0, 0, 0, 0);
                        }
                    }
                }
            }
            return target != null;
        });
    }

    /** Kapıyı ters yönden açmaya çalışan durdurulur. */
    public boolean blocksDoor(ServerPlayer player, BlockPos pos) {
        BlockState state = player.level().getBlockState(pos);
        for (OneWay door : doors) {
            if (Traps.same(player.level(), pos, state, door.door())) {
                Vec3 side = player.position().subtract(Vec3.atBottomCenterOf(door.door()));
                return side.dot(Vec3.atLowerCornerOf(door.direction().getUnitVec3i())) > 0;
            }
        }
        return false;
    }

    // --- Yardımcılar

    private Optional<TeamColor> owner(TrapCoreBlockEntity core) {
        BlockPos pos = core.getBlockPos();
        return Optional.ofNullable(game.match().zoneAt(pos.getX(), pos.getY(), pos.getZ()).owner());
    }

    /** Alan etkisinin dokunacağı canlılar: ayaktaki rakipler ve deneme kuklası. */
    private List<LivingEntity> prey(TrapCoreBlockEntity core, AABB space) {
        List<LivingEntity> found = new ArrayList<>();
        for (LivingEntity entity : level().getEntitiesOfClass(LivingEntity.class, space)) {
            if (entity == traps.trial().dummy()) {
                found.add(entity);
            } else if (entity instanceof com.cayadev.kulesavasi.clone.CloneEntity clone && game.match().phase() == Phase.BATTLE) {
                PlayerState state = game.match().player(clone.owner());
                if (state != null && traps.prey(core, clone, state)) {
                    found.add(entity);
                }
            } else if (entity instanceof ServerPlayer player && game.match().phase() == Phase.BATTLE) {
                PlayerState state = game.match().player(player.getUUID());
                if (state != null && traps.prey(core, player, state)) {
                    found.add(entity);
                }
            }
        }
        return found;
    }

    private static AABB around(Vec3 center, double radius) {
        return new AABB(center, center).inflate(radius, Math.min(radius, 3), radius);
    }

    private void hurt(LivingEntity victim, DamageSource source, double amount) {
        if (victim != null && victim.isAlive()) {
            // Arka arkaya gelen tuzak hasarı birbirini yutmasın.
            victim.setInvulnerableTime(0);
            victim.damageCooldownTime = 0;
            victim.hurtServer(level(), source, (float) amount);
        }
    }

    private static void push(LivingEntity victim, Vec3 velocity) {
        if (victim != null) {
            victim.setDeltaMovement(velocity);
            victim.syncVelocity = true;
        }
    }

    private static void effect(LivingEntity victim, Holder<MobEffect> effect, int ticks, int level) {
        if (victim != null) {
            victim.addEffect(new MobEffectInstance(effect, ticks, level, false, false, true));
        }
    }

    private void particles(ParticleOptions kind, Vec3 at, int count, double spread, double speed) {
        level().sendParticles(kind, at.x, at.y, at.z, count, spread, spread / 2, spread, speed);
    }

    private void sound(SoundEvent sound, Vec3 at, float volume, float pitch) {
        level().playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch);
    }

    /** Sesi yalnız kurban duyar. */
    private void whisper(LivingEntity victim, SoundEvent sound, Vec3 at, float volume, float pitch) {
        if (victim instanceof ServerPlayer player) {
            player.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), SoundSource.PLAYERS, at.x, at.y, at.z, volume, pitch,
                    level().getRandom().nextLong()));
        }
    }

    private static void screen(LivingEntity victim, ScreenPayload.Kind kind, int ticks) {
        if (victim instanceof ServerPlayer player) {
            ScreenPayload.send(player, kind, ticks);
        }
    }

    private void slow(LivingEntity victim, double speed, boolean noJump, int ticks) {
        if (victim instanceof ServerPlayer && ticks > 0) {
            Slow old = slows.get(victim.getUUID());
            boolean weaker = old != null && old.until() > now() && old.speed() < speed;
            if (!weaker) {
                slows.put(victim.getUUID(), new Slow(speed, noJump, now() + ticks));
            }
        }
    }

    /** Tutma süresini toplam sınıra göre kırpar. */
    private int hold(LivingEntity victim, int ticks) {
        return victim instanceof ServerPlayer ? holds.computeIfAbsent(victim.getUUID(), id -> new HoldLimit()).take(ticks, now()) : 0;
    }

    // --- Etkiler

    void apply(TrapCoreBlockEntity core, Part part, int value, LivingEntity victim, double strength) {
        BlockPos origin = core.getBlockPos();
        BlockPos spot = core.point == null ? origin.above() : core.point;
        Vec3 center = Vec3.atCenterOf(spot);
        Vec3 dir = Vec3.atLowerCornerOf(core.direction.getUnitVec3i());
        int full = part.ticks(value);
        int ticks = (int) (full * strength);
        Vec3 body = victim == null ? center : victim.position().add(0, 0.9, 0);
        switch (part) {
            // Hareket
            case SNARE -> {
                slow(victim, -1, true, hold(victim, ticks));
                sound(SoundEvents.IRON_TRAPDOOR_CLOSE, body, 1, 0.7F);
                particles(ParticleTypes.CRIT, body.add(0, -0.7, 0), 12, 0.4, 0.05);
            }
            case WEB -> {
                slow(victim, -0.85, true, hold(victim, ticks));
                particles(ParticleTypes.ITEM_COBWEB, body, 20, 0.5, 0.02);
            }
            case STICKY -> zone(core, center, 2.5, full, ParticleTypes.ITEM_SLIME, (one, age) -> slow(one, -0.55 * strength, true, 5));
            case ICE -> {
                for (BlockPos pos : TempBlocks.square(floor(spot), 2)) {
                    if (Traps.plain(level().getBlockState(pos))) {
                        temps.place(pos, Blocks.BLUE_ICE.defaultBlockState(), ticks);
                    }
                }
                sound(SoundEvents.GLASS_PLACE, center, 1, 0.8F);
            }
            case CONVEYOR -> zone(core, center, 3, full, ParticleTypes.CLOUD, (one, age) -> {
                Vec3 speed = one.getDeltaMovement();
                double along = speed.dot(dir);
                if (along < 0.35 * strength) {
                    push(one, speed.add(dir.scale(0.12 * strength)));
                }
            });
            case PITFALL -> {
                BlockPos floor = core.point == null ? origin : core.point.below();
                for (int depth = 0; depth < 3; depth++) {
                    for (BlockPos pos : TempBlocks.square(floor.below(depth), 1)) {
                        temps.place(pos, Blocks.AIR.defaultBlockState(), ticks);
                    }
                }
                sound(SoundEvents.GRAVEL_BREAK, center, 1, 0.6F);
            }
            case LAUNCH -> {
                // Yerçekimi 0,08 ve hava direnciyle istenen yüksekliğe çıkaran ilk hız.
                push(victim, new Vec3(0, Math.sqrt(0.18 * value * strength) + 0.12, 0));
                sound(SoundEvents.PISTON_EXTEND, center, 1, 1);
            }
            case SHOVE -> {
                push(victim, dir.scale(0.32 * value * strength).add(0, 0.25, 0));
                sound(SoundEvents.PISTON_EXTEND, center, 1, 0.8F);
            }
            case PULL -> {
                run(ticks, age -> {
                    for (LivingEntity one : prey(core, around(center, 6))) {
                        Vec3 to = center.subtract(one.position().add(0, 0.9, 0));
                        push(one, to.length() < 1 ? Vec3.ZERO : to.normalize().scale(0.35));
                    }
                    if (age % 5 == 0) {
                        particles(ParticleTypes.PORTAL, center, 20, 1.5, 0.5);
                    }
                    return true;
                });
            }
            case LEVITATE -> effect(victim, MobEffects.LEVITATION, ticks, 2);
            case WALL_CLOSE -> {
                BlockState wall = Traps.plain(core.look) ? core.look : Blocks.STONE_BRICKS.defaultBlockState();
                for (BlockPos pos : opening(spot)) {
                    temps.place(pos, wall, ticks);
                }
                sound(SoundEvents.PISTON_EXTEND, center, 1, 0.5F);
            }
            case WALL_PUSH -> wallPush(core, spot, value, dir);
            case CEILING -> ceiling(core, spot, value, strength);
            case ONE_WAY -> {
                BlockPos door = core.point != null && level().getBlockState(core.point).getBlock() instanceof DoorBlock ? core.point : core.target;
                if (door != null && level().getBlockState(door).getBlock() instanceof DoorBlock block) {
                    BlockState state = level().getBlockState(door);
                    com.cayadev.kulesavasi.rules.Context.asSystem(() -> block.setOpen(null, level(), state, door, false));
                    doors.add(new OneWay(door, core.direction, now() + ticks));
                }
            }
            case CAGE -> {
                BlockPos feet = victim == null ? spot : victim.blockPosition();
                for (int y = 0; y <= 2; y++) {
                    for (BlockPos pos : TempBlocks.square(feet.above(y), 1)) {
                        boolean inner = pos.getX() == feet.getX() && pos.getZ() == feet.getZ();
                        if ((!inner || y == 2) && level().getBlockState(pos).isAir()) {
                            temps.place(pos, y == 2 ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.IRON_BARS.defaultBlockState(), ticks);
                        }
                    }
                }
                sound(SoundEvents.IRON_DOOR_CLOSE, body, 1, 0.7F);
            }
            // Hasar
            case ARROWS -> arrows(core, center, body, Math.max(1, (int) Math.round(value * strength)));
            case SPIKES -> {
                hurt(victim, level().damageSources().cactus(), value * 2 * strength);
                particles(ParticleTypes.CRIT, body, 15, 0.4, 0.1);
            }
            case FIRE -> zone(core, center, 1.5, full, ParticleTypes.FLAME, (one, age) -> burn(one, age, strength));
            case FLAME -> {
                Vec3 end = center.add(dir.scale(5));
                run(ticks, age -> {
                    for (int i = 0; i < 10; i++) {
                        Vec3 at = center.lerp(end, i / 9.0);
                        particles(ParticleTypes.FLAME, at, 2, 0.15 + i * 0.03, 0.02);
                    }
                    for (LivingEntity one : prey(core, new AABB(center, end).inflate(0.8))) {
                        burn(one, age, strength);
                    }
                    return true;
                });
                sound(SoundEvents.FIRECHARGE_USE, center, 1, 0.8F);
            }
            case LAVA -> {
                if (level().getBlockState(spot).canBeReplaced()) {
                    temps.place(spot, Blocks.LAVA.defaultBlockState(), ticks);
                    level().scheduleTick(spot, net.minecraft.world.level.material.Fluids.LAVA, 5);
                }
            }
            case ANVIL -> anvil(victim, body, strength);
            case SHOCK -> {
                hurt(victim, level().damageSources().lightningBolt(), value * 2 * strength * (victim != null && victim.isInWater() ? 2 : 1));
                particles(ParticleTypes.ELECTRIC_SPARK, body, 30, 0.5, 0.2);
                sound(SoundEvents.TRIDENT_HIT, body, 1, 1.6F);
            }
            case GAS -> zone(core, center, 4, full, ParticleTypes.WITCH, (one, age) -> {
                if (age % 20 == 0) {
                    effect(one, MobEffects.POISON, 45, 0);
                }
            });
            case FREEZE -> run(ticks, age -> {
                if (victim == null || !victim.isAlive() || victim.isRemoved()) {
                    return false;
                }
                victim.setTicksFrozen(Math.max(victim.getTicksFrozen(), 100));
                slow(victim, -0.35, false, 5);
                if (age % 20 == 10) {
                    hurt(victim, level().damageSources().freeze(), 1);
                }
                return true;
            });
            case CHARGE -> {
                if (core.chargeCount > 0) {
                    core.chargeCount--;
                    core.setChanged();
                    Block block = BuiltInRegistries.BLOCK.getValue(Identifier.parse(core.charge));
                    Blasts.prime(level(), spot, block, null, 20, new Origin(owner(core), Optional.empty()));
                }
            }
            // Şaşırtma
            case FOG -> zone(core, center, 5, full, ParticleTypes.CAMPFIRE_COSY_SMOKE, (one, age) -> effect(one, MobEffects.BLINDNESS, 30, 0));
            case DARKNESS -> effect(victim, MobEffects.DARKNESS, ticks, 0);
            case FLASH -> {
                screen(victim, ScreenPayload.Kind.FLASH, ticks);
                particles(ParticleTypes.END_ROD, body, 15, 0.3, 0.1);
            }
            case SHAKE -> screen(victim, ScreenPayload.Kind.SHAKE, ticks);
            case REVERSE -> screen(victim, ScreenPayload.Kind.REVERSE, hold(victim, ticks));
            case ITEM_LOCK -> {
                int time = hold(victim, ticks);
                if (time > 0) {
                    locked.put(victim.getUUID(), now() + time);
                    victim.stopUsingItem();
                }
            }
            case SHUFFLE -> {
                if (victim instanceof ServerPlayer player) {
                    shuffle(player);
                }
            }
            case DEAFEN -> screen(victim, ScreenPayload.Kind.DEAFEN, ticks);
            case MARK -> {
                if (victim instanceof ServerPlayer && owner(core).isPresent()) {
                    mark(victim.getUUID(), owner(core).get(), ticks);
                }
            }
            case FAKE_STEPS -> run(40, age -> {
                if (age % 6 == 0) {
                    whisper(victim, SoundEvents.STONE_STEP, center.add(dir.scale(age / 12.0)), 1, 1);
                }
                return true;
            });
            case FAKE_SHOT -> run(18, age -> {
                if (age % 6 == 0) {
                    sound(ModItems.gunSound(), center, 2, 1);
                }
                return true;
            });
            case FAKE_BLAST -> {
                sound(SoundEvents.GENERIC_EXPLODE.value(), center, 4, 1);
                particles(ParticleTypes.EXPLOSION_EMITTER, center, 1, 0, 0);
                particles(ParticleTypes.LARGE_SMOKE, center, 40, 1.5, 0.05);
            }
            case GHOST -> ghost(core, spot, victim, ticks);
            case FAKE_EXIT -> {
                BlockState door = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, core.direction);
                if (level().getBlockState(spot).isAir() && level().getBlockState(spot.above()).isAir()) {
                    temps.place(spot, door, ticks);
                    temps.place(spot.above(), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), ticks);
                }
            }
            case WHISPER -> {
                List<SoundEvent> choices = List.of(SoundEvents.AMBIENT_CAVE.value(), SoundEvents.ENDERMAN_STARE, SoundEvents.WARDEN_NEARBY_CLOSE, SoundEvents.VEX_AMBIENT);
                Vec3 behind = victim == null ? center : victim.position().subtract(victim.getLookAngle().scale(2));
                whisper(victim, choices.get(level().getRandom().nextInt(choices.size())), behind, 1, 0.9F);
            }
            default -> {
            }
        }
    }

    private interface Touch {
        void on(LivingEntity one, int age);
    }

    private void zone(TrapCoreBlockEntity core, Vec3 center, double radius, int ticks, ParticleOptions look, Touch touch) {
        run(ticks, age -> {
            for (LivingEntity one : prey(core, around(center, radius))) {
                touch.on(one, age);
            }
            if (age % 5 == 0) {
                particles(look, center, (int) (radius * 5), radius / 2, 0.01);
            }
            return true;
        });
    }

    private void burn(LivingEntity one, int age, double strength) {
        one.igniteForSeconds(2);
        if (age % 10 == 0) {
            hurt(one, level().damageSources().inFire(), strength);
        }
    }

    /** İşaretli yerin altındaki ilk zemin. */
    private BlockPos floor(BlockPos spot) {
        BlockPos pos = spot;
        for (int i = 0; i < 4 && level().getBlockState(pos).getCollisionShape(level(), pos).isEmpty(); i++) {
            pos = pos.below();
        }
        return pos;
    }

    /** İşaretli noktadaki açıklık: üç düzlemden en küçük kapalı boşluğu veren. */
    private List<BlockPos> opening(BlockPos start) {
        List<BlockPos> best = List.of();
        for (Direction.Axis normal : Direction.Axis.values()) {
            List<BlockPos> found = new ArrayList<>();
            Set<BlockPos> seen = new HashSet<>();
            ArrayDeque<BlockPos> queue = new ArrayDeque<>(List.of(start));
            seen.add(start);
            while (!queue.isEmpty() && found.size() <= 40) {
                BlockPos pos = queue.poll();
                if (!level().getBlockState(pos).canBeReplaced()) {
                    continue;
                }
                found.add(pos);
                for (Direction side : Direction.values()) {
                    if (side.getAxis() != normal && seen.add(pos.relative(side))) {
                        queue.add(pos.relative(side));
                    }
                }
            }
            if (!found.isEmpty() && found.size() <= 40 && (best.isEmpty() || found.size() < best.size())) {
                best = found;
            }
        }
        return best;
    }

    /** 3 x 3 duvar, seçilen yöne adım adım ilerler ve önündekini iter. */
    private void wallPush(TrapCoreBlockEntity core, BlockPos spot, int length, Vec3 dir) {
        Direction side = core.direction.getClockWise();
        BlockState wall = Traps.plain(core.look) ? core.look : Blocks.STONE_BRICKS.defaultBlockState();
        run(length * 10 + 1, age -> {
            int step = age / 10;
            if (age % 10 == 0 && step < length) {
                BlockPos base = spot.relative(core.direction, step);
                AABB space = new AABB(base.relative(side, -1)).minmax(new AABB(base.relative(side, 1).above(2)));
                for (LivingEntity one : prey(core, space.inflate(0.3))) {
                    push(one, dir.scale(0.9).add(0, 0.2, 0));
                }
                run(4, wait -> true, () -> {
                    for (int i = -1; i <= 1; i++) {
                        for (int y = 0; y < 3; y++) {
                            BlockPos pos = base.relative(side, i).above(y);
                            if (level().getBlockState(pos).canBeReplaced()) {
                                temps.place(pos, wall, step == length - 1 ? 40 : 10);
                            }
                        }
                    }
                });
                sound(SoundEvents.PISTON_EXTEND, Vec3.atCenterOf(base), 1, 0.6F);
            }
            return true;
        });
    }

    /** 3 x 3 tavan bir blok bir blok iner; altındakine çarpınca hasar verip durur. */
    private void ceiling(TrapCoreBlockEntity core, BlockPos spot, int depth, double strength) {
        BlockState slab = Blocks.SMOOTH_STONE.defaultBlockState();
        int gap = Math.max(4, 80 / depth);
        run(depth * gap, age -> {
            if (age % gap != 0) {
                return true;
            }
            BlockPos layer = spot.below(age / gap);
            AABB space = new AABB(layer.offset(-1, 0, -1)).minmax(new AABB(layer.offset(1, 0, 1)));
            List<LivingEntity> under = prey(core, space);
            for (LivingEntity one : under) {
                hurt(one, level().damageSources().inWall(), 8 * strength);
            }
            if (!under.isEmpty() || !level().getBlockState(layer).canBeReplaced()) {
                return false;
            }
            for (BlockPos pos : TempBlocks.square(layer, 1)) {
                if (level().getBlockState(pos).canBeReplaced()) {
                    temps.place(pos, slab, gap + 2);
                }
            }
            sound(SoundEvents.PISTON_EXTEND, Vec3.atCenterOf(layer), 1, 0.5F);
            return true;
        });
    }

    private void arrows(TrapCoreBlockEntity core, Vec3 from, Vec3 to, int count) {
        run(count * 3, age -> {
            if (age % 3 == 0) {
                Vec3 aim = to.subtract(from);
                Arrow arrow = new Arrow(level(), from.x, from.y, from.z, new ItemStack(Items.ARROW), null);
                arrow.setData(ModAttachments.ORIGIN, new Origin(owner(core), Optional.empty()));
                arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
                arrow.setBaseDamage(1.2);
                arrow.shoot(aim.x, aim.y + aim.horizontalDistance() * 0.05, aim.z, 1.8F, 4);
                level().addFreshEntity(arrow);
                spawned.add(arrow);
            }
            return true;
        });
        sound(SoundEvents.DISPENSER_LAUNCH, from, 1, 1);
    }

    private void anvil(LivingEntity victim, Vec3 body, double strength) {
        BlockPos above = BlockPos.containing(body).above(4);
        net.minecraft.world.entity.Display.BlockDisplay shown = EntityTypes.BLOCK_DISPLAY.create(level(), EntitySpawnReason.TRIGGERED);
        if (shown != null) {
            net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
            tag.put("block_state", BlockState.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, Blocks.ANVIL.defaultBlockState()).getOrThrow());
            tag.putInt("teleport_duration", 1);
            shown.load(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, level().registryAccess(), tag));
            shown.setPos(above.getX(), above.getY(), above.getZ());
            level().addFreshEntity(shown);
            spawned.add(shown);
        }
        run(14, age -> {
            if (shown != null) {
                shown.setPos(shown.getX(), above.getY() - 0.03 * age * age, shown.getZ());
            }
            return true;
        }, () -> {
            if (shown != null) {
                shown.discard();
            }
            sound(SoundEvents.ANVIL_LAND, body, 1, 1);
            if (victim != null && Math.abs(victim.getX() - above.getX() - 0.5) < 1.1 && Math.abs(victim.getZ() - above.getZ() - 0.5) < 1.1) {
                hurt(victim, level().damageSources().cactus(), 8 * strength);
            }
        });
    }

    private void shuffle(ServerPlayer player) {
        List<ItemStack> bar = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            bar.add(player.getInventory().getItem(i));
        }
        Collections.shuffle(bar, new java.util.Random(level().getRandom().nextLong()));
        for (int i = 0; i < 9; i++) {
            player.getInventory().setItem(i, bar.get(i));
        }
        player.containerMenu.broadcastChanges();
    }

    /** Oyuncuya benzeyen, dokunulmayan siluet. */
    private void ghost(TrapCoreBlockEntity core, BlockPos spot, LivingEntity victim, int ticks) {
        LivingEntity body = EntityTypes.MANNEQUIN.create(level(), EntitySpawnReason.TRIGGERED);
        if (body == null) {
            return;
        }
        body.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        body.setPermanentlyInvulnerable(true);
        body.setNoGravity(true);
        body.setSilent(true);
        owner(core).ifPresent(team -> {
            List<EquipmentSlot> slots = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
            for (int i = 0; i < slots.size(); i++) {
                ItemStack armor = new ItemStack(ModItems.ARMOR.get(i).get());
                ModItems.paint(armor, team);
                body.setItemSlot(slots.get(i), armor);
            }
        });
        if (victim != null) {
            body.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, victim.getEyePosition());
        }
        level().addFreshEntity(body);
        spawned.add(body);
        run(ticks, age -> !body.isRemoved(), body::discard);
    }

    public static Component describe(Part part) {
        return Component.translatable("kulesavasi.part." + part.key());
    }
}
