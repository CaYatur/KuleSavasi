package com.cayadev.kulesavasi.trap;

import com.cayadev.kulesavasi.block.ModBlocks;
import com.cayadev.kulesavasi.core.Box;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.Reason;
import com.cayadev.kulesavasi.core.Relic;
import com.cayadev.kulesavasi.core.Stat;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.TeamState;
import com.cayadev.kulesavasi.core.trap.Circuit;
import com.cayadev.kulesavasi.core.trap.Part;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.net.ModPayloads;
import com.cayadev.kulesavasi.rules.WorldGuard;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Dünyadaki çekirdekler: tetikleri dinler, mantığı {@link Circuit}'e, etkileri {@link TrapEffects}'e bırakır. */
public final class Traps implements Circuit.World {
    /** Tuzağın kurbanı bu süre içinde düşerse başarı tuzağa yazılır. */
    private static final int SUCCESS = 300;

    private static final Map<Long, TrapCoreBlockEntity> CORES = new LinkedHashMap<>();
    /** Savaşta konabilecek çekirdek sayısı ve yeni konanların ayarlanabileceği son an. */
    private final Map<TeamColor, Integer> allowed = new java.util.EnumMap<>(TeamColor.class);
    private final Map<Long, Long> fresh = new HashMap<>();

    /** Oyuncunun tetikler için izlenen hareketi. */
    private static final class Walker {
        Vec3 pos = Vec3.ZERO;
        int still;
        boolean ground = true;
        boolean jumped;
        boolean swinging;
        boolean swung;
    }

    private record Touch(long core, long at) {
    }

    private record Noise(Vec3 pos, TeamColor team) {
    }

    private final GameService game;
    private final Circuit circuit = new Circuit(this, System.nanoTime());
    private final TrapEffects effects;
    private final Trial trial;
    private final Map<UUID, Walker> walkers = new HashMap<>();
    private final Map<UUID, Touch> touched = new HashMap<>();
    private final Map<UUID, BlockPos> selected = new HashMap<>();
    private final List<Noise> noises = new ArrayList<>();

    public Traps(GameService game) {
        this.game = game;
        this.effects = new TrapEffects(game, this);
        this.trial = new Trial(game, this);
    }

    private static Traps get() {
        GameService game = GameService.get();
        return game == null ? null : game.traps();
    }

    public TrapEffects effects() {
        return effects;
    }

    public Trial trial() {
        return trial;
    }

    // --- Çekirdeklerin listesi

    static void loaded(TrapCoreBlockEntity core) {
        if (!WorldGuard.isArena(core.getLevel())) {
            return;
        }
        CORES.put(core.getBlockPos().asLong(), core);
    }

    static void unloaded(TrapCoreBlockEntity core) {
        CORES.remove(core.getBlockPos().asLong(), core);
    }

    public static void serverStopped() {
        CORES.clear();
    }

    static TrapCoreBlockEntity core(BlockPos pos) {
        return CORES.get(pos.asLong());
    }

    public List<TrapCoreBlockEntity> of(Match match, TeamColor team) {
        Box area = match.layout().area(match.team(team).slot());
        List<TrapCoreBlockEntity> found = new ArrayList<>();
        for (TrapCoreBlockEntity core : CORES.values()) {
            BlockPos pos = core.getBlockPos();
            if (area.contains(pos.getX(), pos.getY(), pos.getZ())) {
                found.add(core);
            }
        }
        return found;
    }

    /** Alandaki bütün çekirdekler; yüklenmemiş parçalar yüklenir. */
    public List<TrapCoreBlockEntity> all(Match match, TeamColor team) {
        Box area = match.layout().area(match.team(team).slot());
        for (int x = area.minX() >> 4; x <= area.maxX() >> 4; x++) {
            for (int z = area.minZ() >> 4; z <= area.maxZ() >> 4; z++) {
                game.arena().getChunk(x, z);
            }
        }
        return of(match, team);
    }

    static BlockState surroundings(ServerLevel level, BlockPos pos) {
        for (Direction side : List.of(Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.UP)) {
            BlockState state = level.getBlockState(pos.relative(side));
            if (!(state.getBlock() instanceof Disguised) && plain(state)) {
                return state;
            }
        }
        return Blocks.STONE.defaultBlockState();
    }

    /** Kaplama olabilecek tam blok. */
    static boolean plain(BlockState state) {
        return state.isSolidRender() && !state.hasBlockEntity();
    }

    // --- Circuit.World

    @Override
    public Circuit.Node node(long pos) {
        TrapCoreBlockEntity core = CORES.get(pos);
        return core == null || core.isRemoved() ? null : core.node;
    }

    @Override
    public void effect(long pos, Circuit.Node node, int slot, UUID victim, double strength) {
        TrapCoreBlockEntity core = CORES.get(pos);
        LivingEntity body = victim != null && game.arena().getEntity(victim) instanceof LivingEntity living ? living : null;
        if (body == null) {
            body = nearest(core);
        }
        if (body instanceof ServerPlayer player) {
            touched.put(player.getUUID(), new Touch(pos, game.match().clock()));
        }
        effects.apply(core, node.effects[slot], node.effectValues[slot], body, strength);
    }

    /** Redstone ile çalışan çekirdeğin hedefi: yakındaki rakip. */
    private LivingEntity nearest(TrapCoreBlockEntity core) {
        Vec3 center = Vec3.atCenterOf(core.point == null ? core.getBlockPos() : core.point);
        ServerPlayer best = null;
        double distance = 36;
        for (PlayerState state : game.match().players()) {
            ServerPlayer player = game.server().getPlayerList().getPlayer(state.id());
            if (player != null && prey(core, player, state) && player.position().distanceToSqr(center) < distance) {
                distance = player.position().distanceToSqr(center);
                best = player;
            }
        }
        return best != null ? best : trial.dummy();
    }

    @Override
    public void redstone(long pos, int ticks) {
        TrapCoreBlockEntity core = CORES.get(pos);
        BlockState state = game.arena().getBlockState(core.getBlockPos());
        if (!state.is(ModBlocks.TRAP_CORE.get())) {
            return;
        }
        game.arena().setBlockAndUpdate(core.getBlockPos(), state.setValue(TrapCoreBlock.POWERED, ticks != 0));
        if (ticks > 0) {
            game.arena().scheduleTick(core.getBlockPos(), ModBlocks.TRAP_CORE.get(), ticks);
        }
    }

    @Override
    public void changed(long pos) {
        TrapCoreBlockEntity core = CORES.get(pos);
        if (core != null) {
            core.setChanged();
        }
    }

    // --- Çalışma

    /** Takımın parçaları şu an çalışıyor mu. */
    public static boolean powered(Match match, TeamColor team) {
        return !match.rules().trapsNeedGenerator || match.generatorWorks(team);
    }

    private TeamColor owner(TrapCoreBlockEntity core) {
        BlockPos pos = core.getBlockPos();
        return game.match().zoneAt(pos.getX(), pos.getY(), pos.getZ()).owner();
    }

    /** Bu çekirdek bu oyuncuda çalışır mı: rakip, ayakta ve korunmuyor. */
    boolean prey(TrapCoreBlockEntity core, LivingEntity player, PlayerState state) {
        return state.alive() && state.protection() == 0 && WorldGuard.isArena(player.level()) && owner(core) != null && owner(core) != state.team()
                && !game.match().truceBetween(owner(core), state.team());
    }

    static void signal(TrapCoreBlockEntity core, Circuit.Source source, UUID victim) {
        Traps traps = get();
        Match match = traps == null ? null : traps.game.match();
        if (match == null || core.getLevel() == null || !WorldGuard.isArena(core.getLevel())) {
            return;
        }
        boolean testing = traps.trial.covers(core.getBlockPos());
        TeamColor owner = traps.owner(core);
        if (!testing && (match.phase() != Phase.BATTLE || match.paused() || owner == null || !powered(match, owner))) {
            return;
        }
        traps.circuit.signal(core.getBlockPos().asLong(), source, victim, 0, testing);
    }

    void test(TrapCoreBlockEntity core, UUID victim) {
        // Tetiği ne olursa olsun, tetiklenmiş gibi başlar.
        circuit.signal(core.getBlockPos().asLong(), Circuit.Source.OWN, victim, 0, true);
    }

    boolean busy() {
        return circuit.busy();
    }

    /** Savaştaki ses: silah, yay, arbalet. */
    public static void noise(ServerPlayer player) {
        Traps traps = get();
        Match match = traps == null || !WorldGuard.isArena(player.level()) ? null : traps.game.match();
        PlayerState state = match == null ? null : match.player(player.getUUID());
        if (state != null) {
            traps.noises.add(new Noise(player.position(), state.team()));
        }
    }

    public void tick(Match match) {
        effects.tick(match);
        trial.tick(match);
        boolean running = match.phase() == Phase.BATTLE && !match.paused();
        if (!running && !trial.running()) {
            noises.clear();
            return;
        }
        if (running) {
            circuit.setRecharge(match.rules().trapRecharge);
            List<TrapCoreBlockEntity> cores = List.copyOf(CORES.values());
            for (PlayerState state : match.players()) {
                ServerPlayer player = game.server().getPlayerList().getPlayer(state.id());
                if (player == null || !WorldGuard.isArena(player.level())) {
                    continue;
                }
                Walker walker = watch(player);
                if (!state.alive()) {
                    continue;
                }
                for (TrapCoreBlockEntity core : cores) {
                    if (core.node.trigger != null && near(core, player) && prey(core, player, state) && powered(match, owner(core))) {
                        look(match, core, player, state, walker);
                    }
                }
            }
            for (com.cayadev.kulesavasi.clone.Clones.Clone clone : game.clones().all()) {
                com.cayadev.kulesavasi.clone.CloneEntity body = clone.entity();
                PlayerState state = match.player(body.owner());
                Walker walker = watch(body);
                for (TrapCoreBlockEntity core : cores) {
                    if (core.node.trigger != null && near(core, body) && prey(core, body, state) && powered(match, owner(core))) {
                        look(match, core, body, state, walker);
                    }
                }
            }
        }
        noises.clear();
        List<Circuit.Node> nodes = new ArrayList<>(CORES.size());
        CORES.values().forEach(core -> nodes.add(core.node));
        circuit.tick(nodes);
    }

    /** Uzaktaki çekirdeklere hiç bakılmaz; uzağa giden oyuncu içeride sayılmaz. */
    private static boolean near(TrapCoreBlockEntity core, LivingEntity player) {
        boolean near = player.distanceToSqr(Vec3.atCenterOf(core.getBlockPos())) < 32 * 32;
        if (!near && core.inside.remove(player.getUUID())) {
            core.progress.remove(player.getUUID());
        }
        return near;
    }

    private Walker watch(LivingEntity player) {
        Walker walker = walkers.computeIfAbsent(player.getUUID(), id -> new Walker());
        Vec3 now = player.position();
        walker.still = now.distanceToSqr(walker.pos) < 0.0025 ? walker.still + 1 : 0;
        walker.jumped = walker.ground && !player.onGround() && now.y > walker.pos.y + 0.1;
        walker.ground = player.onGround();
        walker.swung = player.isSwinging() && !walker.swinging;
        walker.swinging = player.isSwinging();
        walker.pos = now;
        return walker;
    }

    /** Oyuncu tetiğin koşuluna yeni girdiyse çekirdeğe işaret gider; içinde kaldıkça yinelenmez. */
    private void look(Match match, TrapCoreBlockEntity core, LivingEntity player, PlayerState state, Walker walker) {
        UUID id = player.getUUID();
        boolean met = met(match, core, player, state, walker);
        if (!met) {
            core.inside.remove(id);
            return;
        }
        if (core.inside.add(id) && passes(match, core, player)) {
            // Klonun tetiklediği tuzağın dolumu eksilmez.
            circuit.signal(core.getBlockPos().asLong(), Circuit.Source.OWN, id, 0, !(player instanceof ServerPlayer));
        }
    }

    /** Birinciyi geçiren ve geri döneni bekleyen tetiklerin ek koşulu. */
    private boolean passes(Match match, TrapCoreBlockEntity core, LivingEntity player) {
        UUID id = player.getUUID();
        if (core.node.trigger == Part.SECOND) {
            boolean second = core.firstPasser != null && !core.firstPasser.equals(id) && match.clock() - core.firstAt <= 600;
            if (!second) {
                core.firstPasser = id;
                core.firstAt = match.clock();
            } else {
                core.firstPasser = null;
            }
            return second;
        }
        if (core.node.trigger == Part.RETURNING) {
            // Girdiği taraf: ikinci girişi karşı taraftansa dönüyordur.
            Vec3 side = player.position().subtract(Vec3.atBottomCenterOf(core.getBlockPos())).multiply(1, 0, 1);
            Vec3 before = core.entered.put(id, side);
            return before != null && before.dot(side) < 0;
        }
        return true;
    }

    private boolean met(Match match, TrapCoreBlockEntity core, LivingEntity player, PlayerState state, Walker walker) {
        BlockPos pos = core.getBlockPos();
        Vec3 center = Vec3.atCenterOf(pos);
        AABB body = player.getBoundingBox();
        double distance = Math.sqrt(body.distanceToSqr(center));
        int value = core.node.triggerValue;
        return switch (core.node.trigger) {
            case PRESSURE -> body.maxX > pos.getX() && body.minX < pos.getX() + 1 && body.maxZ > pos.getZ() && body.minZ < pos.getZ() + 1
                    && body.minY >= pos.getY() - 0.1 && body.minY <= pos.getY() + 1.1 && (player.onGround() || core.form() == Form.OPEN);
            case LASER -> core.target != null && body.clip(center, Vec3.atCenterOf(core.target)).isPresent();
            case PROXIMITY, SECOND, RETURNING, BANNER -> distance <= (core.node.trigger == Part.PROXIMITY ? value : 3)
                    && (core.node.trigger != Part.BANNER || player instanceof ServerPlayer && match.relicsOf(state.id()).stream().anyMatch(relic -> relic.kind() == Relic.Kind.BANNER));
            case JUMP -> distance <= value && walker.jumped;
            case STAND -> distance <= 2.5 && walker.still >= value * 20;
            case CLIMB -> player.onClimbable() && (core.target == null ? distance <= 3
                    : Math.abs(player.getX() - core.target.getX() - 0.5) < 1.2 && Math.abs(player.getZ() - core.target.getZ() - 0.5) < 1.2 && Math.abs(player.getY() - core.target.getY()) < 6);
            case SPRINT -> distance <= value && player.isSprinting() && !player.isShiftKeyDown();
            case GUNSHOT -> noises.stream().anyMatch(noise -> noise.team() == state.team() && noise.pos().distanceTo(center) <= value) && distance <= value + 1;
            case SWING -> distance <= value && walker.swung;
            case LOOK -> gaze(core, player, value * 20);
            case CROWD -> distance <= 5 && crowd(match, core, center) >= value;
            case LOW_HEALTH -> distance <= 5 && player.getHealth() <= value * 2;
            default -> false;
        };
    }

    private int crowd(Match match, TrapCoreBlockEntity core, Vec3 center) {
        int count = 0;
        for (PlayerState state : match.players()) {
            ServerPlayer player = game.server().getPlayerList().getPlayer(state.id());
            if (player != null && prey(core, player, state) && player.getBoundingBox().distanceToSqr(center) <= 25) {
                count++;
            }
        }
        return count;
    }

    private boolean gaze(TrapCoreBlockEntity core, LivingEntity player, int needed) {
        Vec3 eye = player.getEyePosition();
        Vec3 to = Vec3.atCenterOf(core.getBlockPos()).subtract(eye);
        boolean seen = to.length() <= 24 && to.normalize().dot(player.getLookAngle()) > 0.6;
        if (seen) {
            Vec3 end = eye.add(player.getLookAngle().scale(24));
            BlockHitResult hit = game.arena().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
            seen = hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(core.getBlockPos());
        }
        int ticks = seen ? core.progress.merge(player.getUUID(), 1, Integer::sum) : 0;
        if (!seen) {
            core.progress.remove(player.getUUID());
        }
        return ticks >= needed;
    }

    // --- Dokunma: sandık, kapı, şalter

    /** Rakip bir bloğu kullandı. */
    public static void used(ServerPlayer player, BlockPos pos) {
        Traps traps = get();
        Match match = traps == null || !WorldGuard.isArena(player.level()) ? null : traps.game.match();
        PlayerState state = match == null || match.phase() != Phase.BATTLE || match.paused() ? null : match.player(player.getUUID());
        if (state == null) {
            return;
        }
        BlockState block = player.level().getBlockState(pos);
        for (TrapCoreBlockEntity core : List.copyOf(CORES.values())) {
            Part trigger = core.node.trigger;
            boolean kind = trigger == Part.CHEST_OPEN || trigger == Part.DOOR_OPEN || trigger == Part.SWITCH;
            if (kind && (same(player.level(), pos, block, core.target) || pos.equals(core.getBlockPos()) || TrapCoreBlock.isTop(block) && pos.below().equals(core.getBlockPos()))
                    && traps.prey(core, player, state)) {
                signal(core, Circuit.Source.OWN, player.getUUID());
            }
        }
    }

    /** Kontrol edilen klon kapı açtı: kapı tetikleri oyuncudaki gibi çalışır. */
    public void touched(com.cayadev.kulesavasi.clone.CloneEntity clone, BlockPos pos) {
        Match match = game.match();
        BlockState block = clone.level().getBlockState(pos);
        for (TrapCoreBlockEntity core : List.copyOf(CORES.values())) {
            if (core.node.trigger == Part.DOOR_OPEN && same((ServerLevel) clone.level(), pos, block, core.target) && prey(core, clone, match.player(clone.owner()))
                    && powered(match, owner(core))) {
                circuit.signal(core.getBlockPos().asLong(), Circuit.Source.OWN, clone.getUUID(), 0, true);
            }
        }
    }

    /** İki parçalı blokların (çift sandık, kapı) öbür yarısı da aynı blok sayılır. */
    static boolean same(ServerLevel level, BlockPos pos, BlockState state, BlockPos target) {
        if (target == null || pos.equals(target)) {
            return target != null;
        }
        if (state.getBlock() instanceof DoorBlock) {
            return target.equals(state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER ? pos.above() : pos.below());
        }
        return state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE
                && target.equals(pos.relative(ChestBlock.getConnectedDirection(state)));
    }

    /** Sandığı açık tutan rakip bir şey alınca. Her tick, yalnız açık pencereler için bakılır. */
    void containers(Match match) {
        for (TrapCoreBlockEntity core : List.copyOf(CORES.values())) {
            if (core.node.trigger != Part.CHEST_TAKE || core.target == null) {
                continue;
            }
            ServerPlayer viewer = null;
            for (PlayerState state : match.players()) {
                ServerPlayer player = game.server().getPlayerList().getPlayer(state.id());
                if (player != null && player.containerMenu != player.inventoryMenu && prey(core, player, state)
                        && player.distanceToSqr(Vec3.atCenterOf(core.target)) < 100) {
                    viewer = player;
                }
            }
            if (viewer == null || !(game.arena().getBlockEntity(core.target) instanceof Container container)) {
                core.lastItems = -1;
                continue;
            }
            int items = 0;
            for (int i = 0; i < container.getContainerSize(); i++) {
                items += container.getItem(i).getCount();
            }
            if (core.lastItems > items) {
                signal(core, Circuit.Source.OWN, viewer.getUUID());
            }
            core.lastItems = items;
        }
    }

    /** Takımdan biri kumandaya bastı. */
    static int remote(ServerPlayer player, int channel) {
        Traps traps = get();
        Match match = traps == null ? null : traps.game.match();
        PlayerState state = match == null ? null : match.player(player.getUUID());
        if (state == null || !state.alive()) {
            return 0;
        }
        int count = 0;
        for (TrapCoreBlockEntity core : List.copyOf(CORES.values())) {
            if (core.node.trigger == Part.REMOTE && core.node.triggerValue == channel && traps.owner(core) == state.team()
                    && player.distanceToSqr(Vec3.atCenterOf(core.getBlockPos())) <= 32 * 32) {
                signal(core, Circuit.Source.REMOTE, null);
                count++;
            }
        }
        return count;
    }

    // --- Rauntlar

    /** Savaş başında bütün dolumlar yenilenir. */
    public void refill(Match match) {
        for (TeamState team : match.teams()) {
            for (TrapCoreBlockEntity core : all(match, team.color())) {
                refill(match, core);
            }
        }
    }

    public void refill(Match match, TrapCoreBlockEntity core) {
        core.node.refill(match.rules().trapCharges);
        core.rest();
        core.setChanged();
    }

    /** Dolumu en az kalan çekirdeğe bir dolum ekler; hepsi doluysa false. */
    public boolean recharge(Match match, TeamColor team) {
        TrapCoreBlockEntity least = null;
        for (TrapCoreBlockEntity core : of(match, team)) {
            if (core.node.charges < match.rules().trapCharges && (least == null || core.node.charges < least.node.charges)) {
                least = core;
            }
        }
        if (least == null) {
            return false;
        }
        least.node.charges++;
        least.setChanged();
        return true;
    }

    /** Atölyeden alınan çekirdek savaşta da konur ve doksan saniye ayarlanabilir. */
    public void allow(TeamColor team) {
        allowed.merge(team, 1, Integer::sum);
    }

    /** Savaş bitti veya kapandı: yarım etkiler geri alınır. */
    public void reset() {
        circuit.clear();
        effects.clear();
        walkers.clear();
        touched.clear();
        noises.clear();
        allowed.clear();
        fresh.clear();
        CORES.values().forEach(TrapCoreBlockEntity::rest);
    }

    /** Canlanan oyuncuda etkiler yeniden tam güçle çalışır. */
    public void respawned(UUID player) {
        CORES.values().forEach(core -> core.forget(player));
        effects.free(player);
        touched.remove(player);
    }

    /** Rakip tuzakta düştüyse takımı haber alır, başarı kurana yazılır. */
    public void fell(Match match, UUID victim, TeamColor credit) {
        Touch touch = touched.remove(victim);
        TrapCoreBlockEntity core = touch == null || match.clock() - touch.at() > SUCCESS ? null : CORES.get(touch.core());
        if (core == null || owner(core) != credit) {
            return;
        }
        PlayerState builder = core.owner == null ? null : match.player(core.owner);
        if (builder != null) {
            builder.count(Stat.TRAPS, 1);
        }
        match.trapScores().merge(core.ownerName + ": " + title(core), 1, Integer::sum);
        game.tellTeam(match, credit, Component.translatable("kulesavasi.trap.worked", name(core)).withStyle(ChatFormatting.GREEN));
        game.log().add(match, com.cayadev.kulesavasi.game.MatchLog.Kind.TRAP, credit, "kulesavasi.log.trap.worked", core.getBlockPos().toShortString(),
                match.player(victim).name(), core.ownerName);
    }

    /** Özet için dilden bağımsız kısa ad: parçaların anahtarları. */
    private static String title(TrapCoreBlockEntity core) {
        List<String> keys = new ArrayList<>();
        for (Part part : core.node.effects) {
            if (part != null) {
                keys.add(part.key());
            }
        }
        return String.join("+", keys);
    }

    /** Oyuncuya gösterilen ad: tetik ve etkiler. */
    public static Component name(TrapCoreBlockEntity core) {
        if (core.customName != null && !core.customName.isEmpty()) {
            return Component.literal(core.customName);
        }
        return summary(core);
    }

    /** Tetiği ve etkileriyle kısa özet; özel ad verilmiş olsa da değişmez. */
    public static Component summary(TrapCoreBlockEntity core) {
        var text = Component.empty();
        boolean first = true;
        if (core.node.trigger != null) {
            text.append(Component.translatable("kulesavasi.part." + core.node.trigger.key()));
            first = false;
        }
        for (Part part : core.node.effects) {
            if (part != null) {
                text.append(first ? "" : " + ").append(Component.translatable("kulesavasi.part." + part.key()));
                first = false;
            }
        }
        return first ? Component.translatable("block.kulesavasi.trap_core") : text;
    }

    // --- Elle ayarlama

    /** Bu oyuncu bu çekirdeği şu an değiştirebilir mi. */
    static TrapCoreBlockEntity editable(ServerPlayer player, BlockPos pos) {
        TrapCoreBlockEntity core = pos == null ? null : core(pos);
        Traps traps = get();
        Match match = traps == null ? null : traps.game.match();
        PlayerState state = match == null ? null : match.player(player.getUUID());
        if (core == null || state == null || traps.owner(core) != state.team()
                || match.phase() != Phase.BUILD && !(match.phase() == Phase.BATTLE && match.clock() < traps.fresh.getOrDefault(core.getBlockPos().asLong(), 0L))) {
            return null;
        }
        return core;
    }

    /** Bu oyuncu bu çekirdeği görebilir mi: yalnız kendi takımının çekirdeği, her aşamada. */
    static TrapCoreBlockEntity viewable(ServerPlayer player, BlockPos pos) {
        TrapCoreBlockEntity core = pos == null ? null : core(pos);
        Traps traps = get();
        Match match = traps == null ? null : traps.game.match();
        PlayerState state = match == null ? null : match.player(player.getUUID());
        if (core == null || core.isRemoved() || state == null || traps.owner(core) != state.team()) {
            return null;
        }
        return core;
    }

    /** Çekirdeğin sahibi takım. */
    TeamColor teamOf(TrapCoreBlockEntity core) {
        return owner(core);
    }

    public BlockPos selection(ServerPlayer player) {
        return selected.get(player.getUUID());
    }

    void select(ServerPlayer player, BlockPos pos) {
        selected.put(player.getUUID(), pos);
    }

    /** Çekirdeğe boş elle tıklama: kendi takımı menüyü açar, rakip dokunmuş olur. */
    static void open(ServerPlayer player, BlockPos pos) {
        Traps traps = get();
        TrapCoreBlockEntity core = editable(player, pos);
        if (core == null || traps == null) {
            return;
        }
        traps.select(player, pos);
        ModPayloads.sendPage(player, TrapPages.core(traps.game, player, true));
    }

    /** Elde blokla tıklama: tam blok kaplama olur, patlayıcı yuvaya girer. */
    static boolean useOn(ServerPlayer player, BlockPos pos, ItemStack stack) {
        TrapCoreBlockEntity core = editable(player, pos);
        if (core == null || !(stack.getItem() instanceof BlockItem item)) {
            return false;
        }
        Block block = item.getBlock();
        if (block instanceof net.minecraft.world.level.block.TntBlock) {
            String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).toString();
            core.chargeCount = id.equals(core.charge) ? Math.min(3, core.chargeCount + 1) : 1;
            core.charge = id;
            player.sendOverlayMessage(Component.translatable("kulesavasi.trap.loaded", block.getName(), core.chargeCount));
        } else if (plain(block.defaultBlockState()) && !(block instanceof Disguised)) {
            core.look = block.defaultBlockState();
            player.sendOverlayMessage(Component.translatable("kulesavasi.trap.looks", block.getName()));
        } else {
            return false;
        }
        core.setChanged();
        return true;
    }

    /** Kaplama değişince çekirdeğin biçimi ve sahte kapının üstü de değişir. */
    void shape(TrapCoreBlockEntity core) {
        ServerLevel level = game.arena();
        BlockPos pos = core.getBlockPos();
        Form form = core.form();
        if (form == Form.DOOR && !level.getBlockState(pos.above()).isAir() && !TrapCoreBlock.isTop(level.getBlockState(pos.above()))) {
            core.cover = null;
            form = Form.CUBE;
        }
        BlockState state = level.getBlockState(pos).setValue(TrapCoreBlock.FORM, form).setValue(TrapCoreBlock.FACING, core.direction.getOpposite());
        level.setBlockAndUpdate(pos, state);
        if (form == Form.DOOR) {
            level.setBlockAndUpdate(pos.above(), ModBlocks.TRAP_TOP.get().defaultBlockState().setValue(TrapTopBlock.FACING, state.getValue(TrapCoreBlock.FACING)));
        } else if (TrapCoreBlock.isTop(level.getBlockState(pos.above()))) {
            level.setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState());
        }
        core.setChanged();
    }

    /** Çekirdek kalkınca kapının üst yarısı da kalkar. */
    public static void changed(net.minecraft.world.level.Level level, BlockPos pos, BlockState old, BlockState next) {
        Traps traps = get();
        Match match = traps == null ? null : traps.game.match();
        if (next.is(ModBlocks.TRAP_CORE.get()) && !old.is(ModBlocks.TRAP_CORE.get()) && match != null && match.phase() == Phase.BATTLE) {
            TeamColor owner = match.zoneAt(pos.getX(), pos.getY(), pos.getZ()).owner();
            if (owner != null && traps.allowed.getOrDefault(owner, 0) > 0) {
                traps.allowed.merge(owner, -1, Integer::sum);
                traps.fresh.put(pos.asLong(), match.clock() + 1800);
                if (core(pos) != null) {
                    traps.refill(match, core(pos));
                }
            }
        }
        if (old.is(ModBlocks.TRAP_CORE.get()) && !next.is(ModBlocks.TRAP_CORE.get()) && TrapCoreBlock.isTop(level.getBlockState(pos.above()))) {
            com.cayadev.kulesavasi.rules.Context.asSystem(() -> level.setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState()));
        }
    }

    /** Çekirdek yalnız yapımda ve sınır dolmadan konur. */
    public static Reason checkPlace(net.minecraft.world.level.Level level, BlockPos pos, BlockState next) {
        Traps traps = get();
        Match match = traps == null || !WorldGuard.isArena(level) || !next.is(ModBlocks.TRAP_CORE.get()) ? null : traps.game.match();
        if (match == null) {
            return Reason.ALLOWED;
        }
        TeamColor owner = match.zoneAt(pos.getX(), pos.getY(), pos.getZ()).owner();
        boolean bought = match.phase() == Phase.BATTLE && owner != null && traps.allowed.getOrDefault(owner, 0) > 0;
        if (match.phase() != Phase.BUILD && !bought || owner == null) {
            return Reason.POST_IN_BUILD;
        }
        return traps.of(match, owner).size() >= match.rules().maxCores ? Reason.TOO_MANY_CORES : Reason.ALLOWED;
    }
}
