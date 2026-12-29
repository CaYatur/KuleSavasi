package com.cayadev.kulesavasi.rules;

import com.cayadev.kulesavasi.core.BanGroup;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.Reason;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.game.MatchLog;
import com.mojang.brigadier.ParseResults;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.neoforged.bus.api.EventPriority;
import com.cayadev.kulesavasi.core.RuleEngine;
import com.cayadev.kulesavasi.game.Players;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.CommandEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/** Herkese aynı kural: savaşta hile komutları, yasak patlamalar ve ışınlanma. */
public final class FairPlay {
    private static final Set<String> CLOSED = Set.of("gamemode", "defaultgamemode", "give", "item", "loot", "enchant", "effect", "xp", "experience",
            "attribute", "tp", "teleport", "spreadplayers", "ride", "rotate", "summon", "kill", "damage", "setblock", "fill", "fillbiome", "clone", "place",
            "data", "clear", "execute", "function", "schedule", "gamerule", "difficulty", "time", "weather", "tick", "locate", "spectate", "worldborder",
            "spawnpoint", "setworldspawn", "forceload", "stopwatch", "random", "team", "scoreboard", "swing", "recipe");

    private FairPlay() {
    }

    private static Match fighting() {
        GameService game = GameService.get();
        Match match = game == null ? null : game.match();
        return match != null && (match.phase() == Phase.BATTLE || match.phase() == Phase.OPENING) ? match : null;
    }

    /** Hile komutlarının herkese kapalı olduğu an. */
    static boolean cheatsClosed() {
        return fighting() != null;
    }

    /** WorldEdit komutlarını oyuna tek bir sınıftan ekler; adları tek tek yazılmaz. */
    private static boolean worldEdit(ParseResults<CommandSourceStack> parsed, String name) {
        return name.startsWith("/") || parsed.getContext().getNodes().stream().map(node -> node.getNode().getCommand())
                .anyMatch(command -> command != null && command.getClass().getName().contains("worldedit"));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onCommand(CommandEvent event) {
        Match match = fighting();
        ParseResults<CommandSourceStack> parsed = event.getParseResults();
        if (!parsed.getContext().getNodes().isEmpty() && parsed.getContext().getSource().getEntity() instanceof ServerPlayer editor
                && CommandGuard.worldEditClosed(editor.level()) && worldEdit(parsed, parsed.getContext().getNodes().getFirst().getNode().getName())) {
            event.setCanceled(true);
            editor.sendSystemMessage(Component.translatable("kulesavasi.command.worldedit_unknown").withStyle(ChatFormatting.RED));
            return;
        }
        if (match == null || parsed.getContext().getNodes().isEmpty()) {
            return;
        }
        String name = parsed.getContext().getNodes().getFirst().getNode().getName();
        name = name.substring(name.indexOf(':') + 1);
        if (!CLOSED.contains(name) && !worldEdit(parsed, name)) {
            return;
        }
        CommandSourceStack source = parsed.getContext().getSource();
        String text = parsed.getReader().getString();
        if (source.getEntity() instanceof ServerPlayer player) {
            event.setCanceled(true);
            WorldGuard.deny(player, Reason.BANNED_COMMAND, player.blockPosition(), "/" + name);
            player.sendSystemMessage(Component.translatable(Reason.BANNED_COMMAND.key(), "/" + name).withStyle(ChatFormatting.RED));
            return;
        }
        GameService game = GameService.get();
        game.broadcast(Component.translatable("kulesavasi.console", "/" + text.replaceFirst("^/", "")).withStyle(ChatFormatting.GOLD));
        game.log().add(match, MatchLog.Kind.COMMAND, null, "kulesavasi.log.command", "", text);
    }

    /** Yasak patlama hiç başlamaz: ne hasar verir ne blok kırar. */
    /** Aktif maç sırasında F3+F4, F3+N veya /gamemode ile elle oyun modu değiştirmeyi sunucuda engeller. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onGameModeChange(PlayerEvent.PlayerChangeGameModeEvent event) {
        if (Players.isInternalModeChange() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        GameService game = GameService.get();
        Match match = game == null ? null : game.match();
        if (match != null && RuleEngine.isGameModeLocked(match.phase(), match.player(player.getUUID()) != null)) {
            event.setCanceled(true);
            player.sendOverlayMessage(Component.translatable("kulesavasi.rule.gamemode_locked").withStyle(ChatFormatting.RED));
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onExplosion(ExplosionEvent.Start event) {
        GameService game = GameService.get();
        Match match = game == null || !WorldGuard.isArena(event.getLevel()) ? null : game.match();
        if (match == null || !Bans.banned(match, BanGroup.OP_EXPLOSION)) {
            return;
        }
        Entity source = event.getExplosion().getDirectSourceEntity();
        boolean banned = event.getExplosion().getDamageSource().is(DamageTypes.BAD_RESPAWN_POINT)
                || source != null && (source.getType() == EntityTypes.END_CRYSTAL || source.getType() == EntityTypes.WITHER || source.getType() == EntityTypes.WITHER_SKULL);
        if (banned) {
            event.setCanceled(true);
            if (event.getExplosion().getIndirectSourceEntity() instanceof ServerPlayer player) {
                WorldGuard.deny(player, Reason.BANNED_EXPLOSION, BlockPos.containing(event.getExplosion().center()));
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && Bans.blocked(event.getLevel(), event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onTeleport(EntityTeleportEvent event) {
        if (!(event instanceof EntityTeleportEvent.EnderPearl || event instanceof EntityTeleportEvent.ItemConsumption || event instanceof EntityTeleportEvent.EnderEntity)
                || !(event.getEntity() instanceof ServerPlayer player) || !WorldGuard.isArena(player.level())) {
            return;
        }
        Match match = GameService.get().match();
        if (match != null && match.phase().running() && Bans.banned(match, BanGroup.TELEPORT)) {
            event.setCanceled(true);
            WorldGuard.deny(player, Reason.BANNED_TELEPORT, player.blockPosition());
        }
    }

    /** Maçtaki oyuncu ve arenadaki eşyalar başka dünyaya geçemez. */
    @SubscribeEvent
    public static void onTravel(EntityTravelToDimensionEvent event) {
        GameService game = GameService.get();
        Match match = game == null ? null : game.match();
        if (match == null || !match.phase().running() || !WorldGuard.isArena(event.getEntity().level())) {
            return;
        }
        boolean member = !(event.getEntity() instanceof ServerPlayer player) || match.player(player.getUUID()) != null;
        if (member && event.getDimension() != event.getEntity().level().dimension()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onPortal(BlockEvent.PortalSpawnEvent event) {
        if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel level && WorldGuard.isArena(level)) {
            Match match = GameService.get().match();
            if (match != null && match.phase().running() && Bans.banned(match, BanGroup.TELEPORT)) {
                event.setCanceled(true);
            }
        }
    }
}
