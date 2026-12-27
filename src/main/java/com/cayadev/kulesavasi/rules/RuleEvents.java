package com.cayadev.kulesavasi.rules;

import com.cayadev.kulesavasi.core.ActionType;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.Actor;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Reason;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.Zone;
import com.cayadev.kulesavasi.core.ZoneType;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.game.ModAttachments;
import com.cayadev.kulesavasi.game.Origin;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.level.block.AbstractCauldronBlock;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.minecraft.util.TriState;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.PistonEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Oyunun olaylarını erken yakalar: işlem hiç başlamadan durur ve oyuncu nedenini görür. */
public final class RuleEvents {
    private RuleEvents() {
    }

    @SubscribeEvent
    public static void onBreak(BreakBlockEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player && WorldGuard.guarded(player.level())) {
            Reason reason = WorldGuard.check(player.level(), event.getPos(), WorldGuard.actorOf(player), ActionType.BREAK);
            if (!reason.allowed()) {
                event.setCanceled(true);
                WorldGuard.deny(player, reason, event.getPos());
            }
        }
    }

    @SubscribeEvent
    public static void onLeftClick(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player && WorldGuard.guarded(player.level())
                && event.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START) {
            if (WorldGuard.isArena(player.level())
                    && player.level().getBlockState(event.getPos()).is(com.cayadev.kulesavasi.block.ModBlocks.GENERATOR.get())
                    && GameService.get().field().tryStartSabotage(player, event.getPos())) {
                event.setCanceled(true);
                return;
            }
            Reason reason = WorldGuard.check(player.level(), event.getPos(), WorldGuard.actorOf(player), ActionType.BREAK);
            if (!reason.allowed()) {
                event.setCanceled(true);
                WorldGuard.deny(player, reason, event.getPos());
            }
        }
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !WorldGuard.guarded(player.level())) {
            return;
        }
        if (WorldGuard.isArena(player.level()) && event.getPlacedBlock().getBlock() instanceof com.cayadev.kulesavasi.trap.BlastBlock) {
            Match m = GameService.get().match();
            if (m != null && com.cayadev.kulesavasi.core.RuleEngine.isSpecialTntBlocked(m.phase(), m.rules().specialTntInBuild)) {
                event.setCanceled(true);
                player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("kulesavasi.rule.special_tnt_build_banned").withStyle(net.minecraft.ChatFormatting.RED));
                return;
            }
        }
        Reason reason = Reason.ALLOWED;
        if (event instanceof BlockEvent.EntityMultiPlaceEvent multi) {
            for (BlockSnapshot snapshot : multi.getReplacedBlockSnapshots()) {
                reason = WorldGuard.check(player.level(), snapshot.getPos(), WorldGuard.actorOf(player), ActionType.PLACE);
                if (!reason.allowed()) {
                    break;
                }
            }
        } else {
            reason = WorldGuard.check(player.level(), event.getPos(), WorldGuard.actorOf(player), ActionType.PLACE);
        }
        if (!reason.allowed()) {
            event.setCanceled(true);
            WorldGuard.deny(player, reason, event.getPos());
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer sp && WorldGuard.isArena(sp.level())
                && sp.level().getBlockState(event.getPos()).is(com.cayadev.kulesavasi.block.ModBlocks.CRATE.get())) {
            GameService g = GameService.get();
            if (g != null && g.match() != null && g.match().phase() == Phase.BATTLE) {
                g.war().supplies().holdCrate(sp, event.getPos());
                event.setCanceled(true);
                event.setCancellationResult(net.minecraft.world.InteractionResult.CONSUME);
                return;
            }
        }
        if (!(event.getEntity() instanceof ServerPlayer player) || !WorldGuard.guarded(player.level())) {
            return;
        }
        Level level = player.level();
        BlockPos pos = event.getPos();
        Actor actor = WorldGuard.actorOf(player);
        if (WorldGuard.isArena(level) && GameService.get().traps().effects().blocksDoor(player, pos)) {
            event.setCanceled(true);
            player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("kulesavasi.trap.one_way"));
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (WorldGuard.isArena(level) && event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND
                && state.is(com.cayadev.kulesavasi.block.ModBlocks.GENERATOR.get())
                && GameService.get().field().tryStartSabotage(player, pos)) {
            event.setCanceled(true);
            return;
        }
        Reason touch = WorldGuard.check(level, pos, actor, ActionType.INTERACT);
        boolean holding = !event.getItemStack().isEmpty();
        boolean placingBlock = holding && event.getItemStack().getItem() instanceof BlockItem;
        boolean placingOnFace = placingBlock || (holding && (event.getItemStack().getItem() instanceof net.minecraft.world.item.BucketItem
                || event.getItemStack().is(net.minecraft.world.item.Items.FLINT_AND_STEEL)
                || event.getItemStack().is(net.minecraft.world.item.Items.FIRE_CHARGE)));
        // Savaş sırasında rakip alandaki normal/özel TNT'leri çakmak veya ateş topuyla yakmaya açıkça izin ver!
        Match activeMatch = WorldGuard.isArena(level) ? GameService.get().match() : null;
        boolean ignitingEnemyTnt = activeMatch != null && activeMatch.phase() == Phase.BATTLE
                && state.getBlock() instanceof TntBlock
                && (event.getItemStack().is(net.minecraft.world.item.Items.FLINT_AND_STEEL)
                    || event.getItemStack().is(net.minecraft.world.item.Items.FIRE_CHARGE));
        // #28: Dış duvar/zemin/orta çizgi gibi bloğun yüzüne tıklayıp üstüne/yanına blok, ateş veya sıvı koyarken hedef konum (beside) denetlenir!
        BlockPos targetPos = (placingOnFace && !ignitingEnemyTnt && event.getFace() != null && !state.canBeReplaced()) ? pos.relative(event.getFace()) : pos;
        Reason use = ignitingEnemyTnt && touch.allowed()
                ? Reason.ALLOWED
                : WorldGuard.check(level, targetPos, actor, placingBlock ? ActionType.PLACE : ActionType.ITEM_ON_BLOCK);
        // Bu bloklar eldeki eşyayla başka bloğa döner; savaşta TNT yakma hariç müdahaledir.
        boolean altered = (!ignitingEnemyTnt && state.getBlock() instanceof TntBlock)
                || state.getBlock() instanceof AbstractCauldronBlock || state.getBlock() instanceof CakeBlock;
        if (!touch.allowed() || altered && !use.allowed()) {
            event.setUseBlock(TriState.FALSE);
        }
        if (holding && use.allowed() && !ignitingEnemyTnt && event.getFace() != null) {
            BlockPos beside = pos.relative(event.getFace());
            if (!placingBlock && !state.canBeReplaced()) {
                use = WorldGuard.check(level, beside, actor, ActionType.ITEM_ON_BLOCK);
            }
            if (use.allowed() && event.getItemStack().getItem() instanceof BlockItem item) {
                use = WorldGuard.checkPost(level, state.canBeReplaced() ? pos : beside, item.getBlock().defaultBlockState());
            }
        }
        if (!use.allowed()) {
            event.setUseItem(TriState.FALSE);
            boolean opens = touch.allowed() && !altered && (state.getMenuProvider(level, pos) != null || !holding);
            if (!opens && holding) {
                WorldGuard.deny(player, use, pos);
            } else if (!touch.allowed()) {
                WorldGuard.deny(player, touch, pos);
            }
        }
        if (touch.allowed() && event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND) {
            com.cayadev.kulesavasi.trap.Traps.used(player, pos);
        }
    }

    /** Kova ve tekne gibi, baktığı yere kendisi ışın atan eşyalar. */
    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !WorldGuard.guarded(player.level())
                || !(event.getItemStack().getItem() instanceof BoatItem)) {
            return;
        }
        if (player.pick(player.blockInteractionRange(), 1, true) instanceof BlockHitResult hit) {
            Reason reason = WorldGuard.check(player.level(), hit.getBlockPos().relative(hit.getDirection()), WorldGuard.actorOf(player), ActionType.PLACE);
            if (!reason.allowed()) {
                event.setCanceled(true);
                WorldGuard.deny(player, reason, hit.getBlockPos());
            }
        }
    }

    /** Tablo, çerçeve, askı ve vagon da elle kırılan şeylerdendir. */
    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        Entity target = event.getTarget();
        if (event.getEntity() instanceof ServerPlayer player && WorldGuard.guarded(player.level())
                && (target instanceof BlockAttachedEntity || target instanceof ArmorStand || target instanceof VehicleEntity)) {
            Reason reason = WorldGuard.check(player.level(), target.blockPosition(), WorldGuard.actorOf(player), ActionType.BREAK_ENTITY);
            if (!reason.allowed()) {
                event.setCanceled(true);
                WorldGuard.deny(player, reason, target.blockPosition());
            }
        }
    }

    /** Piston, itilen ve çekilen her bloğun eski ve yeni yerine bakar. Biri bile yasaksa hiç kımıldamaz. */
    @SubscribeEvent
    public static void onPiston(PistonEvent.Pre event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !WorldGuard.guarded(level)) {
            return;
        }
        Actor actor = WorldGuard.machineAt(level, event.getPos());
        boolean extend = event.getPistonMoveType().isExtend;
        if (extend && !allowed(level, event.getFaceOffsetPos(), actor)) {
            event.setCanceled(true);
            return;
        }
        PistonStructureResolver structure = event.getStructureHelper();
        if (structure == null || !structure.resolve()) {
            return;
        }
        Direction push = structure.getPushDirection();
        for (BlockPos pos : structure.getToPush()) {
            if (!allowed(level, pos, actor) || !allowed(level, pos.relative(push), actor)) {
                event.setCanceled(true);
                return;
            }
        }
        for (BlockPos pos : structure.getToDestroy()) {
            if (!allowed(level, pos, actor)) {
                event.setCanceled(true);
                return;
            }
        }
    }

    private static boolean allowed(Level level, BlockPos pos, Actor actor) {
        return WorldGuard.check(level, pos, actor, ActionType.CHANGE).allowed();
    }

    public static Actor actorOf(ServerExplosion explosion) {
        Entity source = explosion.getDirectSourceEntity();
        if (source != null && source.hasData(ModAttachments.ORIGIN)) {
            return Actor.explosion(source.getData(ModAttachments.ORIGIN).teamOrNull());
        }
        if (explosion.getIndirectSourceEntity() instanceof ServerPlayer player) {
            return Actor.explosion(WorldGuard.actorOf(player).team());
        }
        return Actor.explosion(WorldGuard.zoneAt(explosion.level(), BlockPos.containing(explosion.center())).owner());
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onExplosion(ExplosionEvent.Detonate event) {
        if (!WorldGuard.guarded(event.getLevel())) {
            return;
        }
        Actor actor = actorOf(event.getExplosion());
        event.getAffectedBlocks().removeIf(pos -> !allowed(event.getLevel(), pos, actor));
        if (event.getLevel() instanceof ServerLevel level) {
            com.cayadev.kulesavasi.war.CoverItem.shatter(level, event.getAffectedBlocks());
        }
        event.getAffectedEntities().removeIf(entity -> !(entity instanceof ServerPlayer) && !(entity instanceof com.cayadev.kulesavasi.clone.CloneEntity) && !(entity instanceof PrimedTnt) && !allowed(event.getLevel(), entity.blockPosition(), actor));
    }

    /** Sahibi baştan yazılır: atan oyuncu, yoksa çalıştıran düzeneğin takımı. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        Entity entity = event.getEntity();
        if (!(entity instanceof PrimedTnt || entity instanceof Projectile || entity instanceof FallingBlockEntity)
                || entity.hasData(ModAttachments.ORIGIN) || !WorldGuard.guarded(event.getLevel())) {
            return;
        }
        Entity owner = entity instanceof Projectile projectile ? projectile.getOwner() : entity instanceof PrimedTnt tnt ? tnt.getOwner() : null;
        TeamColor team = null;
        UUID player = null;
        if (owner instanceof ServerPlayer thrower) {
            team = WorldGuard.actorOf(thrower).team();
            player = thrower.getUUID();
            if (entity instanceof net.minecraft.world.entity.projectile.arrow.AbstractArrow) {
                com.cayadev.kulesavasi.trap.Traps.noise(thrower);
            }
        } else {
            Actor actor = Context.current();
            if (actor.kind() != Actor.Kind.UNKNOWN && actor.kind() != Actor.Kind.SYSTEM) {
                team = actor.team();
            }
            if (team == null) {
                team = WorldGuard.zoneAt(event.getLevel(), entity.blockPosition()).owner();
            }
        }
        entity.setData(ModAttachments.ORIGIN, new Origin(Optional.ofNullable(team), Optional.ofNullable(player)));
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void beforeEntityTick(EntityTickEvent.Pre event) {
        Entity entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel level) || !WorldGuard.isArena(level) || !entity.hasData(ModAttachments.ORIGIN)) {
            return;
        }
        // Yapımda hiçbir TNT, ok veya düşen blok kendi alanından çıkamaz.
        Match match = GameService.get().match();
        if (match != null && match.phase().confined()) {
            Zone zone = WorldGuard.zoneAt(level, entity.blockPosition());
            TeamColor team = entity.getData(ModAttachments.ORIGIN).teamOrNull();
            boolean above = zone.type() == ZoneType.ABOVE && match.layout().slotOf(team) >= 0
                    && match.layout().area(match.layout().slotOf(team)).containsColumn(entity.getBlockX(), entity.getBlockZ());
            if (!zone.ownedBy(team) && !above) {
                event.setCanceled(true);
                entity.discard();
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void pushEntity(EntityTickEvent.Pre event) {
        if (!event.isCanceled() && WorldGuard.guarded(event.getEntity().level())) {
            Context.push(WorldGuard.actorOf(event.getEntity()));
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void popEntity(EntityTickEvent.Post event) {
        if (WorldGuard.guarded(event.getEntity().level())) {
            Context.pop();
        }
    }
}
