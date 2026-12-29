package com.cayadev.kulesavasi.rules;

import com.cayadev.kulesavasi.core.ActionType;
import com.cayadev.kulesavasi.core.Actor;
import com.cayadev.kulesavasi.core.ArenaLayout;
import com.cayadev.kulesavasi.core.Box;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Reason;
import com.cayadev.kulesavasi.core.RuleEngine;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.Zone;
import com.cayadev.kulesavasi.game.GameService;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.context.ParsedCommandNode;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Komutla yapılan iş, elle yapılanla aynı kurala uyar. Oyuncunun (yetkili olsa da) veya komut bloğunun komutu
 * çalışırken burada bir kayıt açılır; dokunduğu her yer {@link WorldGuard#check} ile sorulur.
 *
 * <p>Kutusu belli olan komut (/fill, /clone, /fillbiome) izinsiz bir yere taşıyorsa hiç başlamaz. Nereye
 * uzanacağı baştan bilinmeyen iş (/place, WorldEdit) izinsiz yerleri atlar ve kaç blok atladığını söyler.
 * Sunucu konsolunun ve modun kendi komutlarının kaydı açılmaz.
 */
public final class CommandGuard {
    /** Bundan büyük kutu oyunun kendi sınırına takılır; taramak yerine kapıya bırakılır. */
    private static final long LARGEST = 4_000_000;

    private static final ArrayDeque<Scope> OPEN = new ArrayDeque<>();
    /** Komut dışında (fırça gibi) atlananlar; tick sonunda söylenir. */
    private static final Map<UUID, Tally> LOOSE = new HashMap<>();
    private static boolean fromBlock;
    /** WorldEdit kurulu ama bu sürümü tanınmıyor: denetlenemediği için arenada kapalı tutulur. */
    private static boolean worldEditUnknown;

    private CommandGuard() {
    }

    /** İzinsiz olduğu için atlanan bloklar. */
    static final class Tally {
        private final @Nullable ServerPlayer player;
        private final @Nullable CommandSourceStack source;
        private final String command;
        private final Map<Reason, int[]> skipped = new EnumMap<>(Reason.class);
        private final Map<Reason, BlockPos> first = new EnumMap<>(Reason.class);
        private String banned = "";
        /** Rakibin gizli alanı okunmak istendi; boş sayıldı. */
        private boolean unread;
        private @Nullable Component refusal;

        Tally(@Nullable ServerPlayer player, @Nullable CommandSourceStack source, String command) {
            this.player = player;
            this.source = source;
            this.command = command;
        }

        void skip(Reason reason, BlockPos pos, String what) {
            skipped.computeIfAbsent(reason, key -> new int[1])[0]++;
            first.computeIfAbsent(reason, key -> pos.immutable());
            if (!what.isEmpty()) {
                banned = what;
            }
        }

        void tell() {
            skipped.forEach((reason, count) -> {
                MutableComponent text = Component.translatable("kulesavasi.command.skipped", count[0], text(reason, reason == Reason.BANNED ? banned : command));
                if (player != null) {
                    player.sendSystemMessage(text.withStyle(ChatFormatting.RED));
                    log(player, reason, first.get(reason), command);
                } else if (source != null) {
                    source.sendFailure(text);
                }
            });
            skipped.clear();
            if (unread && player != null) {
                player.sendSystemMessage(Component.translatable("kulesavasi.command.unread").withStyle(ChatFormatting.RED));
                log(player, Reason.ENEMY_AREA, player.blockPosition(), command);
            }
            unread = false;
            if (refusal != null && source != null) {
                source.sendFailure(refusal);
            }
            refusal = null;
        }
    }

    /** Yasak listesi metinle aranır; büyük bir /fill aynı bloğu binlerce kez sormasın. */
    private static final class BanCache {
        private final Map<BlockState, Boolean> known = new java.util.IdentityHashMap<>();

        boolean blocked(Level level, BlockState state) {
            Boolean blocked = known.get(state);
            if (blocked == null) {
                blocked = Bans.blocked(level, state);
                known.put(state, blocked);
            }
            return blocked;
        }
    }

    private static final class Scope {
        /** Oyunun hatayı oyuncuya göstermediği komut: "execute as/at/if" ve /function. */
        private final boolean silent;
        private BanCache bans = new BanCache();
        private final @Nullable ServerPlayer player;
        private final Actor machine;
        private final Tally tally;
        /** {@link Context} yığınında bu komutu tanıtan yazı; kimliğiyle karşılaştırılır. */
        private final Actor mark = new Actor(Actor.Kind.PLAYER, null, true, false);
        private final Map<String, BlockPos> corners = new HashMap<>();
        private @Nullable Object cornersOf;
        private @Nullable Level level;
        private Actor actor = Actor.UNKNOWN;

        Scope(@Nullable ServerPlayer player, Actor machine, Tally tally, boolean silent) {
            this.silent = silent;
            this.player = player;
            this.machine = machine;
            this.tally = tally;
        }

        /** Komutun o dünyada kim sayılacağı; oyuncu başka dünyadan yazmış olabilir. */
        Actor actor(Level where) {
            if (level != where) {
                level = where;
                bans = new BanCache();
                actor = player == null ? machine : WorldGuard.actorOf(player, where);
            }
            return actor;
        }
    }

    // --- Komutun başı ve sonu

    public static void worldEditUnknown() {
        worldEditUnknown = true;
    }

    static boolean worldEditClosed(Level level) {
        return worldEditUnknown && WorldGuard.guarded(level);
    }

    /** Sıradaki komutu bir komut bloğu (veya vagonu) veriyor. */
    public static void commandBlock() {
        fromBlock = true;
    }

    public static void run(ParseResults<CommandSourceStack> parsed, Runnable work) {
        boolean block = fromBlock;
        fromBlock = false;
        CommandSourceStack source = parsed.getContext().getSource();
        ServerPlayer player = source.getEntity() instanceof ServerPlayer one ? one : null;
        String name = parsed.getContext().getNodes().isEmpty() ? "" : parsed.getContext().getNodes().getFirst().getNode().getName();
        if (GameService.get() == null || player == null && !block || name.equals("kule") || !source.getServer().isSameThread()) {
            work.run();
            return;
        }
        Actor machine = Actor.machine(null);
        if (player == null && WorldGuard.guarded(source.getLevel())) {
            machine = WorldGuard.machineAt(source.getLevel(), BlockPos.containing(source.getPosition()));
        }
        open(new Scope(player, machine, new Tally(player, source, "/" + name), name.equals("function") || forked(parsed)), work);
    }

    private static boolean forked(ParseResults<CommandSourceStack> parsed) {
        for (CommandContext<CommandSourceStack> context = parsed.getContext().build(""); context != null; context = context.getChild()) {
            if (context.isForked()) {
                return true;
            }
        }
        return false;
    }

    /** Komut olmayan ama oyuncunun uzaktan blok değiştirdiği iş: yapı bloğu, yapboz bloğu. */
    public static void run(ServerPlayer player, String what, Runnable work) {
        if (GameService.get() == null || !player.level().getServer().isSameThread()) {
            work.run();
            return;
        }
        open(new Scope(player, Actor.machine(null), new Tally(player, null, what), false), work);
    }

    private static void open(Scope scope, Runnable work) {
        OPEN.push(scope);
        Context.push(scope.mark);
        try {
            work.run();
        } finally {
            Context.pop();
            OPEN.remove(scope);
            scope.tally.tell();
        }
    }

    private static @Nullable Scope current() {
        Scope scope = OPEN.peek();
        return scope != null && Context.current() == scope.mark ? scope : null;
    }

    static void reset() {
        OPEN.clear();
        fromBlock = false;
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        if (!LOOSE.isEmpty()) {
            LOOSE.values().forEach(Tally::tell);
            LOOSE.clear();
        }
    }

    // --- Kapı

    /** Blok kapısı bir komut için mi soruluyor. */
    static boolean asking(Actor actor) {
        Scope scope = OPEN.peek();
        return scope != null && scope.mark == actor;
    }

    /** {@link WorldGuard#allowChange} komut için buraya sorar; izin yoksa sayar. */
    static boolean allowChange(Level level, BlockPos pos, BlockState next) {
        Scope scope = OPEN.peek();
        BlockState old = level.getBlockState(pos);
        if (old == next) {
            return true;
        }
        Reason reason = change(level, pos, scope.actor(level), next, scope.bans);
        if (!reason.allowed()) {
            scope.tally.skip(reason, pos, reason == Reason.BANNED ? Bans.name(next.getBlock().asItem()) : "");
        }
        return reason.allowed();
    }

    /** Elle koymaktan farkı: aynı bloğun yönünü veya durumunu değiştirmek de dokunmak sayılır. */
    private static Reason change(Level level, BlockPos pos, Actor actor, BlockState next, BanCache bans) {
        Reason reason = WorldGuard.check(level, pos, actor, actor.kind() != Actor.Kind.PLAYER ? ActionType.CHANGE : next.isAir() ? ActionType.BREAK : ActionType.PLACE);
        if (!reason.allowed()) {
            return reason;
        }
        return bans.blocked(level, next) ? Reason.BANNED : WorldGuard.checkPost(level, pos, next);
    }

    /** Alanın kendisi izinli, yalnız o blok özel: kutu bu yüzden durmaz, blok atlanır. */
    private static boolean single(Reason reason) {
        return reason == Reason.KIT_CHEST || reason == Reason.POST_IN_BUILD;
    }

    /**
     * Kutunun yazılamayacak ilk yeri.
     *
     * @return bütün kutu izinliyse null
     */
    private static @Nullable BlockPos closed(Level level, Box box, Actor actor) {
        if (box.volume() > LARGEST) {
            return null;
        }
        ActionType action = actor.kind() == Actor.Kind.PLAYER ? ActionType.PLACE : ActionType.CHANGE;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = box.minX(); x <= box.maxX(); x++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                for (int y = box.minY(); y <= box.maxY(); y++) {
                    Reason reason = WorldGuard.check(level, pos.set(x, y, z), actor, action);
                    if (!reason.allowed() && !single(reason)) {
                        return pos.immutable();
                    }
                }
            }
        }
        return null;
    }

    /** Maç sürerken rakibin alanı komutla da okunamaz; yoksa gizli kule kopyalanabilir veya blok blok sorulabilirdi. */
    private static boolean hidden(Level level, Box box, @Nullable TeamColor team) {
        Match match = WorldGuard.isArena(level) ? GameService.get().match() : null;
        if (match == null || !match.phase().running()) {
            return false;
        }
        ArenaLayout layout = match.layout();
        for (int slot = 0; slot < layout.slots(); slot++) {
            if (layout.owner(slot) != null && layout.owner(slot) != team && layout.area(slot).intersects(box)) {
                return true;
            }
        }
        return false;
    }

    // --- Komutların verdiği yerler

    /** Blok yeri alan bütün komutlar yerlerini buradan geçirir. İzinsizse komut hiçbir şey değiştirmeden durur. */
    public static BlockPos located(CommandContext<CommandSourceStack> context, ServerLevel level, String name, BlockPos pos) throws CommandSyntaxException {
        Scope scope = current();
        if (scope == null || !WorldGuard.guarded(level) || context.getNodes().isEmpty()) {
            return pos;
        }
        if (scope.cornersOf != context) {
            scope.cornersOf = context;
            scope.corners.clear();
        }
        scope.corners.put(name, pos);
        List<String> words = new ArrayList<>();
        for (ParsedCommandNode<CommandSourceStack> node : context.getNodes()) {
            words.add(node.getNode().getName());
        }
        BlockPos from = scope.corners.get("from");
        BlockPos to = scope.corners.get("to");
        BlockPos begin = scope.corners.getOrDefault("begin", scope.corners.get("start"));
        BlockPos end = scope.corners.get("end");
        BlockPos destination = scope.corners.get("destination");
        switch (words.getFirst()) {
            case "fill", "fillbiome" -> {
                if (from != null && to != null) {
                    write(scope, level, box(from, to));
                }
            }
            case "clone" -> {
                if (!name.equals("destination") && begin != null && end != null) {
                    read(scope, level, box(begin, end));
                    if (words.contains("move")) {
                        write(scope, level, box(begin, end));
                    }
                }
                if (begin != null && end != null && destination != null) {
                    write(scope, level, moved(box(begin, end), destination));
                }
            }
            case "setblock", "place" -> write(scope, level, box(pos, pos));
            case "loot" -> touch(scope, level, pos, name.equals("targetPos"));
            case "item" -> touch(scope, level, pos, name.equals("pos"));
            case "data" -> touch(scope, level, pos, name.equals("targetPos") && !words.contains("get"));
            case "execute", "if", "unless", "store" -> {
                touch(scope, level, pos, name.equals("targetPos") && words.contains("store"));
                if (begin != null && end != null) {
                    read(scope, level, box(begin, end));
                    if (destination != null) {
                        read(scope, level, moved(box(begin, end), destination));
                    }
                }
            }
            default -> {
            }
        }
        return pos;
    }

    private static Box box(BlockPos a, BlockPos b) {
        return Box.ofCorners(a.getX(), a.getY(), a.getZ(), b.getX(), b.getY(), b.getZ());
    }

    private static Box moved(Box size, BlockPos to) {
        return new Box(to.getX(), to.getY(), to.getZ(), to.getX() + size.sizeX() - 1, to.getY() + size.sizeY() - 1, to.getZ() + size.sizeZ() - 1);
    }

    private static void touch(Scope scope, ServerLevel level, BlockPos pos, boolean change) throws CommandSyntaxException {
        if (change) {
            write(scope, level, box(pos, pos));
        } else {
            read(scope, level, box(pos, pos));
        }
    }

    private static void write(Scope scope, ServerLevel level, Box box) throws CommandSyntaxException {
        Actor actor = scope.actor(level);
        BlockPos pos = closed(level, box, actor);
        if (pos != null) {
            throw refuse(scope, WorldGuard.check(level, pos, actor, actor.kind() == Actor.Kind.PLAYER ? ActionType.PLACE : ActionType.CHANGE), pos);
        }
    }

    private static void read(Scope scope, ServerLevel level, Box box) throws CommandSyntaxException {
        if (hidden(level, box, scope.actor(level).team())) {
            throw refuse(scope, Reason.ENEMY_AREA, new BlockPos(box.minX(), box.minY(), box.minZ()));
        }
    }

    private static Component text(Reason reason, String what) {
        return Component.translatable(reason.key(), reason == Reason.BANNED ? GameService.itemName(what) : what);
    }

    private static CommandSyntaxException refuse(Scope scope, Reason reason, BlockPos pos) {
        if (scope.player != null) {
            log(scope.player, reason, pos, scope.tally.command);
        }
        Component text = Component.translatable("kulesavasi.command.refused", text(reason, scope.tally.command));
        if (scope.silent) {
            scope.tally.refusal = text;
        }
        return new SimpleCommandExceptionType(text).create();
    }

    private static void log(ServerPlayer player, Reason reason, BlockPos pos, String command) {
        if (reason != Reason.PAUSED && reason != Reason.DEAD && GameService.get() != null) {
            GameService.get().logViolation(player, reason, pos, command);
        }
    }

    // --- Varlıklar

    /** Rakip alandaki varlık (askı, çerçeve, köylü) komutla seçilemez: ne silinir, ne taşınır, ne okunur. */
    public static List<? extends Entity> reachable(List<? extends Entity> found) {
        Scope scope = current();
        if (scope == null || found.isEmpty()) {
            return found;
        }
        List<Entity> kept = new ArrayList<>(found.size());
        for (Entity entity : found) {
            if (entity instanceof Player || !foreign(entity.level(), entity.blockPosition(), scope.actor(entity.level()))) {
                kept.add(entity);
            }
        }
        return kept.size() == found.size() ? found : kept;
    }

    private static boolean foreign(Level level, BlockPos pos, Actor actor) {
        return WorldGuard.guarded(level) && WorldGuard.isEnemyGround(WorldGuard.zoneAt(level, pos), actor.team())
                && !WorldGuard.check(level, pos, actor, actor.kind() == Actor.Kind.PLAYER ? ActionType.BREAK_ENTITY : ActionType.CHANGE).allowed();
    }

    /** /summon ve "execute summon". */
    public static void summoning(ServerLevel level, BlockPos pos) throws CommandSyntaxException {
        Scope scope = current();
        if (scope != null && WorldGuard.guarded(level)) {
            write(scope, level, box(pos, pos));
        }
    }

    /** /tp: gizli yapımda rakip alana ne oyuncu ne başka varlık gönderilir. */
    public static void teleporting(Entity target, ServerLevel level, BlockPos to) throws CommandSyntaxException {
        Scope scope = current();
        Reason reason = scope == null ? Reason.ALLOWED : landing(scope, target, level, to);
        if (!reason.allowed()) {
            throw refuse(scope, reason, to);
        }
    }

    private static Reason landing(Scope scope, Entity target, Level level, BlockPos to) {
        if (!WorldGuard.guarded(level)) {
            return Reason.ALLOWED;
        }
        Actor actor = scope.actor(level);
        if (!(target instanceof Player) && foreign(level, to, actor)) {
            return Reason.ENEMY_AREA;
        }
        Match match = WorldGuard.isArena(level) ? GameService.get().match() : null;
        if (match == null || !match.phase().confined() || RuleEngine.mayStand(match.phase(), match.layout(), actor.team(), to.getX(), to.getY(), to.getZ())) {
            return Reason.ALLOWED;
        }
        return to.getY() < match.layout().bottomY() ? Reason.ARENA_FLOOR : to.getY() > match.layout().flightTopY() ? Reason.TOO_HIGH : Reason.ENEMY_AREA;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onSpread(EntityTeleportEvent.SpreadPlayersCommand event) {
        Scope scope = current();
        if (scope == null) {
            return;
        }
        BlockPos to = BlockPos.containing(event.getTargetX(), event.getTargetY(), event.getTargetZ());
        Reason reason = landing(scope, event.getEntity(), event.getEntity().level(), to);
        if (!reason.allowed()) {
            event.setCanceled(true);
            scope.tally.skip(reason, to, "");
        }
    }

    /** Komutun dünyaya kattığı her varlık: /place içindeki yapının sandıklı vagonu, /loot spawn ile düşen eşya. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onJoin(EntityJoinLevelEvent event) {
        Scope scope = current();
        Entity entity = event.getEntity();
        if (scope == null || event.loadedFromDisk() || entity instanceof Player || !WorldGuard.guarded(event.getLevel())) {
            return;
        }
        Level level = event.getLevel();
        BlockPos pos = entity.blockPosition();
        Actor actor = scope.actor(level);
        // Oyuncunun ayağına düşen eşya (/give) nerede durduğuna bakılmadan serbesttir, rakip alan dışında.
        if ((entity instanceof ItemEntity || entity instanceof ExperienceOrb) && !foreign(level, pos, actor)) {
            return;
        }
        Reason reason = WorldGuard.check(level, pos, actor, actor.kind() == Actor.Kind.PLAYER ? ActionType.PLACE : ActionType.CHANGE);
        if (!reason.allowed()) {
            event.setCanceled(true);
            scope.tally.skip(reason, pos, "");
        }
    }

    // --- Başka yoldan yazanlar (WorldEdit, yapı bloğu)

    /** Bu kutu rakibin gizli alanına giriyor mu; giriyorsa oyuncuya nedeni söylenir. */
    public static boolean refusesReading(ServerPlayer player, Level level, BlockPos from, BlockPos to, String what) {
        if (GameService.get() == null || !hidden(level, box(from, to), WorldGuard.actorOf(player, level).team())) {
            return false;
        }
        WorldGuard.deny(player, Reason.ENEMY_AREA, from, what);
        return true;
    }

    /** Komutu yazan veya eşyayı kullanan oyuncudan bu blok gizli mi; okuyan araç (WorldEdit) onu boş görür. */
    public static boolean unreadable(Level level, BlockPos pos) {
        Scope scope = OPEN.peek();
        Actor actor = scope != null ? scope.actor(level) : Context.current();
        if (actor.kind() != Actor.Kind.PLAYER || GameService.get() == null || !hidden(level, box(pos, pos), actor.team())) {
            return false;
        }
        if (scope != null) {
            scope.tally.unread = true;
        }
        return true;
    }

    /** Bir oyuncunun, blok kapısından geçmeyen bir araçla yaptığı işin denetçisi. */
    public static final class Remote {
        private final ServerPlayer player;
        private final ServerLevel level;
        private final Actor actor;
        private final String tool;
        private final BanCache bans = new BanCache();

        public Remote(ServerPlayer player, ServerLevel level, String tool) {
            this.player = player;
            this.level = level;
            this.actor = WorldGuard.actorOf(player, level);
            this.tool = tool;
        }

        private Tally tally() {
            Scope scope = OPEN.peek();
            return scope != null && scope.player == player ? scope.tally : LOOSE.computeIfAbsent(player.getUUID(), key -> new Tally(player, null, tool));
        }

        private boolean pass(Reason reason, BlockPos pos, String what) {
            if (!reason.allowed()) {
                tally().skip(reason, pos, what);
            }
            return reason.allowed();
        }

        public boolean mayChange(BlockPos pos, BlockState next) {
            // Savaşta /fill nasıl kapalıysa bu da kapalıdır, kendi alanında bile.
            Reason reason = FairPlay.cheatsClosed() ? Reason.BANNED_COMMAND : WorldGuard.guarded(level) ? change(level, pos, actor, next, bans) : Reason.ALLOWED;
            return pass(reason, pos, reason == Reason.BANNED ? Bans.name(next.getBlock().asItem()) : "");
        }

        /** Varlık koymak veya biyom boyamak. */
        public boolean mayPlace(BlockPos pos) {
            Reason reason = FairPlay.cheatsClosed() ? Reason.BANNED_COMMAND : WorldGuard.guarded(level) ? WorldGuard.check(level, pos, actor, ActionType.PLACE) : Reason.ALLOWED;
            return pass(reason, pos, "");
        }

        /** Savaşta /tp gibi kapalı olan araçlar (pusulayla duvardan geçmek) için. */
        public static boolean travelClosed() {
            return FairPlay.cheatsClosed();
        }

        public boolean mayTouchEntity(BlockPos pos) {
            return !foreign(level, pos, actor);
        }
    }
}
