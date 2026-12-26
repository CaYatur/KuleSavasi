package com.cayadev.kulesavasi.game;

import com.cayadev.kulesavasi.KuleConfig;
import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.command.KuleCommand;
import com.cayadev.kulesavasi.core.ArenaSettings;
import com.cayadev.kulesavasi.core.GameState;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.MatchEvent;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.Reason;
import com.cayadev.kulesavasi.core.StateFile;
import com.cayadev.kulesavasi.core.Team;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.TeamState;
import com.cayadev.kulesavasi.net.ModPayloads;
import com.cayadev.kulesavasi.rules.Context;
import com.cayadev.kulesavasi.rules.WorldGuard;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Sunucudaki oyunun merkezi: maçı ilerletir, olaylarını oyuna uygular, kaydeder. */
public final class GameService {
    private static GameService instance;

    private final MinecraftServer server;
    private final StateFile file;
    private final GameState state;
    private final Players players;
    private final Boundaries boundaries;
    private ArenaBuilder builder;
    private ArenaBuilder.WallDrop wallDrop;
    private boolean dirty;

    private GameService(MinecraftServer server) throws IOException {
        this.server = server;
        this.file = new StateFile(server.getWorldPath(LevelResource.ROOT).resolve("kulesavasi").resolve("durum.json"));
        this.state = file.read();
        this.players = new Players(this);
        this.boundaries = new Boundaries(this);
    }

    /** Sunucu çalışmıyorsa null. */
    public static GameService get() {
        return instance;
    }

    public GameState state() {
        return state;
    }

    public Match match() {
        return state.match();
    }

    public MinecraftServer server() {
        return server;
    }

    public Players players() {
        return players;
    }

    public Boundaries boundaries() {
        return boundaries;
    }

    public ServerLevel arena() {
        return server.getLevel(KuleSavasi.ARENA);
    }

    public static boolean isOrganizer(ServerPlayer player) {
        return Commands.LEVEL_GAMEMASTERS.check(player.permissions());
    }

    /** Arena kurulumunun yüzdesi; iş yoksa -1. */
    public int buildPercent() {
        return builder == null ? -1 : builder.percent();
    }

    // --- Açılış, kapanış, kayıt

    @SubscribeEvent
    public static void onStarted(ServerStartedEvent event) {
        try {
            instance = new GameService(event.getServer());
        } catch (IOException e) {
            // Bozuk kaydın üstüne yazmak kuleleri sahipsiz bırakırdı, bu yüzden açılış durur.
            throw new IllegalStateException("Kule Savaşı durum dosyası okunamadı, dosyaya dokunulmadı", e);
        }
        instance.resume();
    }

    /** Yarıda kalan işleri sürdürür. */
    private void resume() {
        Match match = match();
        if (match == null) {
            return;
        }
        for (PlayerState player : match.players()) {
            match.setOnline(player.id(), false);
        }
        match.drainEvents();
        if (!match.arenaReady()) {
            startArenaJob(match);
        } else if ((match.phase() == Phase.OPENING || match.phase() == Phase.BATTLE) && !match.wallDown()) {
            wallDrop = new ArenaBuilder.WallDrop(arena(), match.layout(), 1);
        } else if (match.phase().confined() && match.phase() != Phase.OPENING && match.wallDown()) {
            startWallRaise(match);
        }
        KuleSavasi.LOGGER.info("Kule savaşı kaldığı yerden sürüyor: {}. raunt, aşama {}", match.round(), match.phase());
    }

    @SubscribeEvent
    public static void onStopping(ServerStoppingEvent event) {
        if (instance != null) {
            instance.save();
        }
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        instance = null;
        Context.reset();
    }

    @SubscribeEvent
    public static void onLevelSave(LevelEvent.Save event) {
        if (instance != null && event.getLevel() instanceof ServerLevel level && WorldGuard.isArena(level)) {
            instance.save();
        }
    }

    public void markDirty() {
        dirty = true;
    }

    public void save() {
        try {
            file.write(StateFile.toJson(state));
            dirty = false;
        } catch (IOException e) {
            KuleSavasi.LOGGER.error("Kule savaşı durumu yazılamadı", e);
        }
    }

    // --- Arena

    /** Boş bir yere yeni arena kurar ve yeni lobi açar. */
    public void createArena(ArenaSettings settings) {
        int index = state.takeArenaIndex();
        Match match = new Match(settings, index * 1024, 0, KuleConfig.options());
        state.setMatch(match);
        startArenaJob(match);
        save();
    }

    private void startArenaJob(Match match) {
        List<TeamColor> colors = new ArrayList<>();
        for (Team team : state.roster().teams()) {
            if (colors.size() < match.arena().teams()) {
                colors.add(team.color());
            }
        }
        while (colors.size() < 4) {
            colors.add(null);
        }
        builder = ArenaBuilder.arena(arena(), match, colors, () -> {
            match.setArenaReady(true);
            broadcast(Component.translatable("kulesavasi.arena.ready").withStyle(ChatFormatting.GREEN));
            save();
        });
    }

    private void startWallRaise(Match match) {
        builder = ArenaBuilder.raiseWall(arena(), match.layout(), () -> {
            match.setWallDown(false);
            save();
        });
    }

    public Match.StartProblem startBuild(boolean alone) {
        Match match = match();
        if (match == null) {
            return Match.StartProblem.ARENA_NOT_READY;
        }
        List<UUID> online = new ArrayList<>();
        server.getPlayerList().getPlayers().forEach(player -> online.add(player.getUUID()));
        Match.StartProblem problem = match.startBuild(state.roster(), online, alone);
        if (problem == Match.StartProblem.NONE) {
            builder = ArenaBuilder.lines(arena(), match.layout(), () -> {
            });
            handleEvents(match);
        }
        return problem;
    }

    /** Maçı siler, herkesi maçtan önceki yerine döndürür. Arena ve kuleler dünyada kalır. */
    public void closeMatch() {
        state.setMatch(null);
        builder = null;
        wallDrop = null;
        for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
            players.sync(player);
        }
        players.clearTeams();
        save();
    }

    // --- Zaman

    @SubscribeEvent
    public static void onTickStart(ServerTickEvent.Pre event) {
        Context.reset();
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        if (instance != null) {
            instance.tick();
        }
    }

    private void tick() {
        if (builder != null) {
            ArenaBuilder current = builder;
            if (current.tick() && builder == current) {
                builder = null;
            }
        }
        Match match = match();
        if (match != null) {
            if (wallDrop != null && wallDrop.tick()) {
                wallDrop = null;
                match.setWallDown(true);
            }
            match.tick();
            handleEvents(match);
            for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
                players.tick(player);
            }
            if (match.phase().running()) {
                dirty = true;
            }
        }
        // Yağmur arena dünyasında hiç başlamaz.
        ServerLevel arena = arena();
        if (arena != null && arena.getRainLevel(1) > 0) {
            arena.setRainLevel(0);
            arena.setThunderLevel(0);
        }
        boundaries.tick();
        int time = server.getTickCount();
        if (time % 10 == 0) {
            ModPayloads.sendHud(this);
        }
        if (dirty && time % 200 == 0) {
            save();
        }
    }

    /** Maç olaylarını dünyaya uygular. */
    public void handleEvents(Match match) {
        for (MatchEvent event : match.drainEvents()) {
            switch (event) {
                case MatchEvent.PhaseChanged(Phase from, Phase to) -> onPhase(match, from, to);
                case MatchEvent.CountdownSecond(int seconds) -> announce(Component.literal(String.valueOf(seconds)).withStyle(ChatFormatting.GOLD),
                        Component.translatable("kulesavasi.countdown"));
                case MatchEvent.CountdownCancelled() -> broadcast(Component.translatable("kulesavasi.countdown.cancelled").withStyle(ChatFormatting.YELLOW));
                case MatchEvent.PlayerDied(UUID id, UUID killer, TeamColor team) -> {
                    ServerPlayer player = server.getPlayerList().getPlayer(id);
                    if (player != null) {
                        players.sync(player);
                    }
                }
                case MatchEvent.PlayerRespawned(UUID id, boolean automatic, int lives) -> {
                    PlayerState who = match.player(id);
                    broadcast(Component.translatable(automatic ? "kulesavasi.respawn.auto" : "kulesavasi.respawn.done",
                            who.name(), teamName(match.team(who.team())), lives));
                    ServerPlayer player = server.getPlayerList().getPlayer(id);
                    if (player != null) {
                        players.sync(player);
                    }
                }
                case MatchEvent.TeamEliminated(TeamColor color) ->
                        broadcast(Component.translatable("kulesavasi.eliminated", teamName(match.team(color))).withStyle(ChatFormatting.BOLD));
                case MatchEvent.Finished(TeamColor winner) -> {
                    Component title = winner == null ? Component.translatable("kulesavasi.finished.draw")
                            : Component.translatable("kulesavasi.finished.win", teamName(match.team(winner)));
                    announce(title, Component.translatable("kulesavasi.finished.next"));
                    broadcast(title);
                }
            }
            markDirty();
        }
    }

    private void onPhase(Match match, Phase from, Phase to) {
        KuleSavasi.LOGGER.info("Aşama: {} -> {}", from, to);
        switch (to) {
            case BUILD -> {
                if (from == Phase.LOBBY) {
                    players.placeKitChests(match);
                    broadcast(Component.translatable("kulesavasi.phase.build.start").withStyle(ChatFormatting.GREEN));
                } else if (from == Phase.ENDED) {
                    startWallRaise(match);
                    broadcast(Component.translatable("kulesavasi.phase.repair.start", match.round()).withStyle(ChatFormatting.GREEN));
                }
            }
            case OPENING -> {
                builder = null;
                players.fillKitChests(match);
                wallDrop = new ArenaBuilder.WallDrop(arena(), match.layout(), Math.max(1, match.options().opening() - 20));
                announce(Component.translatable("kulesavasi.phase.opening"), Component.empty());
            }
            case BATTLE -> announce(Component.translatable("kulesavasi.phase.battle").withStyle(ChatFormatting.RED), Component.empty());
            default -> {
            }
        }
        players.syncTeams(match);
        for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
            players.sync(player);
        }
        save();
    }

    // --- Oyuncu olayları

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (instance != null && event.getEntity() instanceof ServerPlayer player) {
            instance.players.login(player);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (instance != null && event.getEntity() instanceof ServerPlayer player) {
            instance.players.logout(player);
            instance.boundaries.hide(player.getUUID());
        }
    }

    /** Maç dışındaki ölümde yeniden doğan oyuncu. */
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (instance != null && event.getEntity() instanceof ServerPlayer player) {
            instance.players.sync(player);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onDamage(LivingIncomingDamageEvent event) {
        if (instance == null || !(event.getEntity() instanceof ServerPlayer victim) || instance.match() == null
                || instance.match().player(victim.getUUID()) == null || !WorldGuard.isArena(victim.level())) {
            return;
        }
        UUID attacker = Players.attackerOf(event.getSource());
        if (!instance.match().damageAllowed(victim.getUUID(), attacker)) {
            event.setCanceled(true);
        } else if (attacker != null && !attacker.equals(victim.getUUID())) {
            instance.players.rememberHit(victim.getUUID(), attacker);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (instance != null && entity instanceof ServerPlayer player && instance.players.die(player, event.getSource())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        KuleCommand.register(event.getDispatcher());
    }

    // --- Duyuru

    public void broadcast(Component message) {
        server.getPlayerList().broadcastSystemMessage(message, false);
    }

    private void announce(Component title, Component subtitle) {
        Match match = match();
        for (PlayerState state : match.players()) {
            ServerPlayer player = server.getPlayerList().getPlayer(state.id());
            if (player != null) {
                player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
                player.connection.send(new ClientboundSetTitleTextPacket(title));
            }
        }
    }

    public static MutableComponent teamName(TeamState team) {
        return Component.literal(team.name()).withColor(team.color().rgb());
    }

    public static MutableComponent teamName(Team team) {
        return Component.literal(team.name()).withColor(team.color().rgb());
    }

    /** Şimdilik sunucu günlüğüne yazılır; maç kaydı sonraki adımda buraya bağlanır. */
    public void logViolation(Entity player, Reason reason, BlockPos pos) {
        KuleSavasi.LOGGER.debug("Engellendi: {} {} {}", player.getScoreboardName(), reason, pos.toShortString());
    }
}
