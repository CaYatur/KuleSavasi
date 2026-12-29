package com.cayadev.kulesavasi.rules;

import com.cayadev.kulesavasi.KuleConfig;
import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.block.ModBlocks;
import com.cayadev.kulesavasi.block.Post;
import com.cayadev.kulesavasi.core.ActionType;
import com.cayadev.kulesavasi.core.Actor;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.Reason;
import com.cayadev.kulesavasi.core.RuleEngine;
import com.cayadev.kulesavasi.core.Team;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.TeamState;
import com.cayadev.kulesavasi.core.Zone;
import com.cayadev.kulesavasi.core.ZoneType;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.game.Museum;
import com.cayadev.kulesavasi.game.Posts;
import com.cayadev.kulesavasi.game.ModAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Oyundaki yerleri ve kişileri çekirdek kurallara çevirir. Kuralı kendisi yazmaz. */
public final class WorldGuard {
    private WorldGuard() {
    }

    public static boolean isArena(Level level) {
        return level.dimension() == KuleSavasi.ARENA;
    }

    /** Bu dünyada denetlenecek bir şey var mı. */
    public static boolean guarded(Level level) {
        GameService game = GameService.get();
        return game != null && level instanceof ServerLevel && (isArena(level) || Museum.is(level) || !game.state().regions().regions().isEmpty());
    }

    public static Zone zoneAt(Level level, BlockPos pos) {
        GameService game = GameService.get();
        if (isArena(level)) {
            Match match = game.match();
            return match == null ? Zone.OUTSIDE : match.zoneAt(pos.getX(), pos.getY(), pos.getZ());
        }
        return game.state().regions().zoneAt(level.dimension().identifier().toString(), pos.getX(), pos.getY(), pos.getZ(), KuleConfig.BUFFER.get());
    }

    public static Reason check(Level level, BlockPos pos, Actor actor, ActionType action) {
        if (Museum.is(level)) {
            return actor.kind() == Actor.Kind.SYSTEM || action == ActionType.INTERACT && Museum.usable(level.getBlockState(pos)) ? Reason.ALLOWED : Reason.MUSEUM;
        }
        Zone zone = zoneAt(level, pos);
        if (!isArena(level)) {
            return RuleEngine.checkRegion(actor, action, zone);
        }
        Match match = GameService.get().match();
        if (actor.kind() != Actor.Kind.SYSTEM && GameService.get().backups().busy()) {
            return Reason.RESTORING;
        }
        if (actor.kind() == Actor.Kind.PLAYER && match != null && match.paused()) {
            return Reason.PAUSED;
        }
        if (match != null && zone.owner() != null && actor.kind() != Actor.Kind.SYSTEM) {
            if (actor.team() != null && actor.team() != zone.owner() && match.truceBetween(actor.team(), zone.owner())) {
                return Reason.TRUCE;
            }
            if (actor.kind() == Actor.Kind.EXPLOSION && match.team(zone.owner()) != null && match.team(zone.owner()).fortress() > 0) {
                return Reason.FORTRESS;
            }
        }
        Phase phase = match == null ? Phase.LOBBY : match.phase();
        int round = match == null ? 1 : match.round();
        Reason reason = RuleEngine.checkArena(phase, round, actor, action, zone);
        if (reason.allowed() && phase.confined() && actor.kind() != Actor.Kind.SYSTEM && action != ActionType.INTERACT && isKitChest(match, pos)) {
            return Reason.KIT_CHEST;
        }
        if (reason.allowed() && actor.kind() != Actor.Kind.SYSTEM && (action == ActionType.BREAK || action == ActionType.CHANGE)
                && phase != Phase.LOBBY && phase != Phase.BUILD && level.getBlockState(pos).getBlock() instanceof Post) {
            return Reason.POST_IN_BUILD;
        }
        return reason;
    }

    private static boolean isKitChest(Match match, BlockPos pos) {
        for (PlayerState player : match.players()) {
            int[] chest = player.kitChest();
            if (chest != null && chest[0] == pos.getX() && chest[1] == pos.getY() && chest[2] == pos.getZ()) {
                return true;
            }
        }
        return false;
    }

    public static Actor actorOf(ServerPlayer player) {
        return actorOf(player, player.level());
    }

    /** Oyuncunun verilen dünyada kim sayılacağı; komutla başka dünyaya da dokunabilir. */
    public static Actor actorOf(ServerPlayer player, Level level) {
        GameService game = GameService.get();
        if (isArena(level)) {
            Match match = game.match();
            PlayerState state = match == null ? null : match.player(player.getUUID());
            if ((match == null || !match.phase().running()) && player.isCreative() && GameService.isOrganizer(player)) {
                return Actor.arenaEditor();
            }
            return state == null ? Actor.player(null, true) : Actor.player(state.team(), state.alive());
        }
        Team team = game.state().roster().teamOf(player.getUUID());
        return Actor.player(team == null ? null : team.color(), true);
    }

    /** Varlığın kendi işini yaparken kim sayılacağı. */
    public static Actor actorOf(Entity entity) {
        if (entity instanceof ServerPlayer player) {
            return actorOf(player);
        }
        TeamColor team = teamOf(entity);
        return entity instanceof Projectile ? Actor.projectile(team) : Actor.machine(team);
    }

    /** Sahibi bilinmiyorsa bulunduğu yerin sahibine bakılır. */
    public static TeamColor teamOf(Entity entity) {
        if (entity.hasData(ModAttachments.ORIGIN)) {
            return entity.getData(ModAttachments.ORIGIN).teamOrNull();
        }
        return zoneAt(entity.level(), entity.blockPosition()).owner();
    }

    public static Actor machineAt(Level level, BlockPos pos) {
        return Actor.machine(zoneAt(level, pos).owner());
    }

    /**
     * Her blok değişikliğinin geçtiği son kapı.
     *
     * @return değişiklik yapılabilir mi
     */
    public static boolean allowChange(Level level, BlockPos pos, BlockState newState) {
        if (level.restoringBlockSnapshots || !guarded(level) || !((ServerLevel) level).getServer().isSameThread()) {
            return true;
        }
        Actor actor = Context.current();
        if (actor.kind() == Actor.Kind.SYSTEM) {
            return true;
        }
        if (CommandGuard.asking(actor)) {
            return CommandGuard.allowChange(level, pos, newState);
        }
        BlockState old = level.getBlockState(pos);
        // Aynı bloğun açılması, kapanması, güç alması blok koymak sayılmaz.
        if (old.getBlock() == newState.getBlock() && old.getFluidState().equals(newState.getFluidState())) {
            return true;
        }
        // Savaş sırasında ateşlenen TNT'nin bloğu (TntBlock -> AIR) kalkabilsin; kırma hâlâ onBreak'te engellidir.
        if (isArena(level) && old.getBlock() instanceof net.minecraft.world.level.block.TntBlock && newState.isAir()
                && actor.kind() == Actor.Kind.PLAYER) {
            Match match = GameService.get().match();
            if (match != null && match.phase() == com.cayadev.kulesavasi.core.Phase.BATTLE) {
                return true;
            }
        }
        return check(level, pos, actor, actionFor(actor, old, newState)).allowed() && !Bans.blocked(level, newState)
                && checkPost(level, pos, newState).allowed();
    }

    /** Arenada bir blok değiştikten sonra, hangi yoldan değişirse değişsin, çağrılır. */
    public static void changed(Level level, BlockPos pos, BlockState old, BlockState next) {
        com.cayadev.kulesavasi.game.Veil.changed(level, pos, old, next);
        Posts.changed(level, pos, old, next);
        com.cayadev.kulesavasi.trap.Traps.changed(level, pos, old, next);
    }

    /** Görev bloğu yalnız yapımda ve takım başına bir tane konur. */
    public static Reason checkPost(Level level, BlockPos pos, BlockState next) {
        GameService game = GameService.get();
        Match match = game == null || !isArena(level) ? null : game.match();
        if (match != null && next.is(ModBlocks.CANNON.get()) && zoneAt(level, pos).type() != com.cayadev.kulesavasi.core.ZoneType.TEAM_AREA) {
            return Reason.OWN_AREA_ONLY;
        }
        // Çekirdek ve görev blokları takım alanında sayılır; tampona konan sayılmaz ve sınırı aşardı.
        if (match != null && match.phase() == Phase.BUILD && (next.is(ModBlocks.TRAP_CORE.get()) || next.getBlock() instanceof Post)
                && zoneAt(level, pos).type() == ZoneType.BUFFER) {
            return Reason.OWN_AREA_ONLY;
        }
        if (match == null || !(next.getBlock() instanceof Post post)) {
            return match == null ? Reason.ALLOWED : com.cayadev.kulesavasi.trap.Traps.checkPlace(level, pos, next);
        }
        TeamState team = match.team(zoneAt(level, pos).owner());
        if (match.phase() != Phase.BUILD || team == null) {
            return Reason.POST_IN_BUILD;
        }
        return Posts.taken(level, team, post.kind(), pos) ? Reason.ONE_PER_TEAM : Reason.ALLOWED;
    }

    private static ActionType actionFor(Actor actor, BlockState old, BlockState next) {
        if (actor.kind() != Actor.Kind.PLAYER) {
            return ActionType.CHANGE;
        }
        if (old.getBlock() == next.getBlock()) {
            return next.getFluidState().isEmpty() ? ActionType.FLUID_TAKE : ActionType.FLUID_PLACE;
        }
        if (next.isAir()) {
            return old.getBlock() instanceof LiquidBlock ? ActionType.FLUID_TAKE : ActionType.BREAK;
        }
        if (next.getBlock() instanceof LiquidBlock) {
            return ActionType.FLUID_PLACE;
        }
        return next.getBlock() instanceof BaseFireBlock ? ActionType.IGNITE : ActionType.PLACE;
    }

    /** Oyuncuya engellenen işlemin nedenini gösterir ve kayda yazar. */
    public static void deny(ServerPlayer player, Reason reason, BlockPos pos) {
        deny(player, reason, pos, "");
    }

    /** @param what yasak eşya gibi, nedenin yanında gösterilecek kimlik */
    public static void deny(ServerPlayer player, Reason reason, BlockPos pos, String what) {
        if (reason == Reason.DEAD || reason == Reason.PAUSED || reason == Reason.ITEM_LOCKED) {
            Reason tied = Hands.tied(player);
            tell(player, tied.allowed() ? reason : tied);
            return;
        }
        player.sendOverlayMessage(Component.translatable(reason.key(), GameService.itemName(what)).withStyle(ChatFormatting.RED));
        GameService.get().logViolation(player, reason, pos, what);
    }

    /** Kural ihlali sayılmayan engelin nedeni; kayda geçmez. */
    static void tell(ServerPlayer player, Reason reason) {
        player.sendOverlayMessage(Component.translatable(reason.key()).withStyle(ChatFormatting.RED));
    }

    public static boolean isEnemyGround(Zone zone, TeamColor team) {
        return (zone.type() == ZoneType.TEAM_AREA || zone.type() == ZoneType.BUFFER) && !zone.ownedBy(team);
    }
}
