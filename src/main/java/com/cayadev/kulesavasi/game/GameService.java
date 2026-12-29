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
import com.cayadev.kulesavasi.core.Relic;
import com.cayadev.kulesavasi.core.Stat;
import com.cayadev.kulesavasi.core.StateFile;
import com.cayadev.kulesavasi.core.Team;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.TeamState;
import com.cayadev.kulesavasi.net.ModPayloads;
import com.cayadev.kulesavasi.rules.Context;
import com.cayadev.kulesavasi.clone.Clones;
import com.cayadev.kulesavasi.gun.Guns;
import com.cayadev.kulesavasi.rules.WorldGuard;
import com.cayadev.kulesavasi.trap.TrapPlan;
import com.cayadev.kulesavasi.trap.Traps;
import com.cayadev.kulesavasi.war.War;
import com.cayadev.kulesavasi.core.Vote;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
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
    /** Arenaların arası. 16'nın katıdır, böylece her arenanın parçaları aynı hizada başlar. */
    public static final int ARENA_STEP = 1024;
    private static GameService instance;

    private final MinecraftServer server;
    private final StateFile file;
    private final GameState state;
    private final Players players;
    private final Boundaries boundaries;
    private final Backups backups;
    private final MatchLog log;
    private final BattleField field;
    private final Traps traps;
    private final Guns guns;
    private final War war;
    private final Clones clones;
    private final Museum museum = new Museum(this);
    private final Outsiders outsiders = new Outsiders(this);
    private final Show show;
    private ArenaBuilder builder;
    private ArenaBuilder.WallDrop wallDrop;
    private boolean dirty;

    private GameService(MinecraftServer server) throws IOException {
        this.server = server;
        Path folder = server.getWorldPath(LevelResource.ROOT).resolve("kulesavasi");
        this.file = new StateFile(folder.resolve("durum.json"));
        this.state = file.read();
        this.backups = new Backups(this);
        this.log = new MatchLog(folder.resolve("kayit"));
        this.players = new Players(this);
        this.boundaries = new Boundaries(this);
        this.field = new BattleField(this);
        this.traps = new Traps(this);
        this.guns = new Guns(this);
        this.war = new War(this);
        this.clones = new Clones(this);
        this.show = new Show(this, folder.resolve("muzik"));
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

    public Boundaries boundaries() {
        return boundaries;
    }

    public Backups backups() {
        return backups;
    }

    public War war() {
        return war;
    }

    public Show show() {
        return show;
    }

    public Museum museum() {
        return museum;
    }

    public Outsiders outsiders() {
        return outsiders;
    }

    public Clones clones() {
        return clones;
    }

    public Players players() {
        return players;
    }

    /** Şeridin ortası, zemin yüksekliğinde. */
    public static net.minecraft.world.phys.Vec3 stripCenter(Match match) {
        return BattleField.center(match);
    }

    /** Verilen yerin altındaki zemin. */
    public static net.minecraft.world.phys.Vec3 floor(ServerLevel level, net.minecraft.world.phys.Vec3 at) {
        return BattleField.ground(level, at, (int) at.y - 24);
    }

    public Guns guns() {
        return guns;
    }

    /** Mermi isabeti de son vuran sayılır; ölüm ona yazılır. */
    public void struck(UUID victim, UUID attacker) {
        players.rememberHit(victim, attacker);
    }

    public Traps traps() {
        return traps;
    }

    public BattleField field() {
        return field;
    }

    public MatchLog log() {
        return log;
    }

    /** Açık maçın yedekleri, en yenisi başta. */
    public List<Snapshots.Index> backupsOfMatch() {
        Match match = match();
        return match == null ? List.of() : Snapshots.list(backups.store().backups()).stream().filter(index -> match.id().equals(index.match)).toList();
    }

    /** Savaşta yasaklar ve ayarlar değişmez. */
    public boolean rulesLocked() {
        return match() != null && (match().phase() == Phase.OPENING || match().phase() == Phase.BATTLE);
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
        backups.queueOldArenas();
        traps.effects().temps().recover();
        Match match = match();
        if (match == null) {
            return;
        }
        if (match.id() == null) {
            // 0.1.0 sürümünde başlamış maç
            match.setId("eski-" + Backups.now());
        }
        log.open(match);
        for (PlayerState player : match.players()) {
            match.setOnline(player.id(), false);
        }
        match.drainEvents();
        continueWork(match);
        if (match.phase() == Phase.ENDED && Snapshots.list(backups.store().archive()).stream().noneMatch(index -> match.id().equals(index.match))) {
            backups.take("raunt-sonu", done -> {
            });
        }
        KuleSavasi.LOGGER.info("Kule savaşı kaldığı yerden sürüyor: {}. raunt, aşama {}", match.round(), match.phase());
    }

    /** Geri yüklenen maçın duvarını, oyuncularını ve gizlemesini yerine getirir. */
    void continueFrom(Match match) {
        show.cancel();
        builder = null;
        wallDrop = null;
        continueWork(match);
        Veil.phaseChanged(this, match, Phase.ENDED, match.phase().confined() && match.phase() != Phase.OPENING ? Phase.BUILD : Phase.OPENING);
        players.syncTeams(match);
        for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
            players.sync(player);
        }
    }

    private void continueWork(Match match) {
        if (!match.arenaReady()) {
            startArenaJob(match);
        } else if ((match.phase() == Phase.OPENING || match.phase() == Phase.BATTLE) && !match.wallDown()) {
            wallDrop = new ArenaBuilder.WallDrop(arena(), match.layout(), 1);
        } else if (match.phase().confined() && match.phase() != Phase.OPENING && match.wallDown()) {
            startWallRaise(match);
        }
    }

    @SubscribeEvent
    public static void onStopping(ServerStoppingEvent event) {
        if (instance != null) {
            instance.traps.trial().finish();
            instance.clones.clear();
            instance.save();
            instance.backups.close();
        }
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        instance = null;
        Traps.serverStopped();
        Context.reset();
    }

    @SubscribeEvent
    public static void onLevelSave(LevelEvent.Save event) {
        if (instance != null && event.getLevel() instanceof ServerLevel level && WorldGuard.isArena(level)) {
            instance.save();
            instance.traps.effects().temps().saved();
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
        state.roster().ensureTeams(settings.teams());
        int index = state.takeArenaIndex();
        Match match = new Match(settings, index * ARENA_STEP, 0, KuleConfig.options());
        match.setId(Backups.now());
        state.setMatch(match);
        log.open(match);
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
        while (colors.size() < com.cayadev.kulesavasi.core.ArenaLayout.slotCount(match.arena().teams())) {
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
        match.setRules(KuleConfig.rules());
        match.setOptions(KuleConfig.options());
        if (!alone && match.phase() == Phase.LOBBY) {
            // Parçalı yapım: sonradan gelecekler için arenadaki bütün takımlar hazır olsun.
            state.roster().ensureTeams(match.arena().teams());
        }
        Match.StartProblem problem = match.startBuild(state.roster(), online, alone, !alone);
        if (problem == Match.StartProblem.NONE) {
            builder = ArenaBuilder.lines(arena(), match.layout(), () -> {
            });
            handleEvents(match);
        }
        return problem;
    }

    /** Maçı siler, herkesi maçtan önceki yerine döndürür. Arena ve kuleler dünyada kalır. */
    public void closeMatch() {
        show.cancel();
        if (match() != null && match().phase() != Phase.LOBBY) {
            traps.reset();
            war.clear(match());
            clones.clear();
        }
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
        backups.tick();
        Match match = match();
        if (match != null && !backups.busy()) {
            if (wallDrop != null && wallDrop.tick()) {
                wallDrop = null;
                match.setWallDown(true);
            }
            storeGear(match);
            if (!show.holdsClock()) {
                match.tick();
            }
            // Aşama değişince oyuncular önce hazırlanır, silahlar sonra dağıtılır.
            handleEvents(match);
            field.tick(match);
            traps.tick(match);
            guns.tick(match, false);
            war.tick(match);
            clones.tick(match);
            handleEvents(match);
            if (match.phase().running() && server.getTickCount() % 20 == 0) {
                for (TeamState team : match.teams()) {
                    Posts.syncBanner(this, match, team);
                }
            }
            for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
                players.tick(player);
            }
            if (match.phase().running()) {
                dirty = true;
            }
        } else {
            if (match == null) {
                field.tick(null);
            }
            // Maç yokken ve geri yükleme sürerken de silahlar çalışır; yoksa başlayan doldurma hiç bitmez, silah kilitlenirdi.
            guns.tick(match, true);
        }
        // Yağmur arena dünyasında hiç başlamaz.
        ServerLevel arena = arena();
        if (arena != null && arena.getRainLevel(1) > 0) {
            arena.setRainLevel(0);
            arena.setThunderLevel(0);
        }
        boundaries.tick();
        com.cayadev.kulesavasi.trap.TrapSight.tick(this);
        museum.tick();
        outsiders.tick();
        show.tick();
        Veil.tick(this);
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
                    PlayerState dead = match.player(id);
                    PlayerState by = killer == null ? null : match.player(killer);
                    String kind = by != null ? "kill" : team != null ? "trap" : "death";
                    broadcast(Component.translatable("kulesavasi.died." + kind, playerName(match, dead), by != null ? playerName(match, by)
                            : team != null ? teamName(match.team(team)) : ""));
                    ServerPlayer body = server.getPlayerList().getPlayer(id);
                    log.add(match, MatchLog.Kind.DEATH, null, "kulesavasi.log." + kind, body == null ? "" : body.blockPosition().toShortString(),
                            dead.name(), by != null ? by.name() : team != null ? match.team(team).name() : "");
                    ServerPlayer player = server.getPlayerList().getPlayer(id);
                    if (player != null) {
                        guns.broadcastKillfeed(player, killer);
                        players.sync(player);
                    }
                }
                case MatchEvent.PlayerRespawned(UUID id, boolean automatic, boolean free, int lives) -> {
                    PlayerState who = match.player(id);
                    broadcast(Component.translatable(free ? "kulesavasi.respawn.tag" : automatic ? "kulesavasi.respawn.auto" : "kulesavasi.respawn.done",
                            who.name(), teamName(match.team(who.team())), lives));
                    ServerPlayer player = server.getPlayerList().getPlayer(id);
                    if (player != null) {
                        players.bringBack(player, match, who);
                    }
                    traps.respawned(id);
                }
                case MatchEvent.PlayerDowned(UUID id, UUID downer, TeamColor by, boolean trap) -> {
                    PlayerState who = match.player(id);
                    PlayerState source = downer == null ? null : match.player(downer);
                    String kind = trap ? "trap" : source != null ? "kill" : "plain";
                    broadcast(Component.translatable("kulesavasi.downed." + kind, playerName(match, who), trap ? teamName(match.team(by))
                            : source != null ? playerName(match, source) : ""));
                    ServerPlayer body = server.getPlayerList().getPlayer(id);
                    log.add(match, MatchLog.Kind.DOWN, null, "kulesavasi.log.downed." + kind, body == null ? "" : body.blockPosition().toShortString(),
                            who.name(), trap ? match.team(by).name() : source != null ? source.name() : "");
                }
                case MatchEvent.PlayerRescued(UUID id, UUID helper, boolean prison) -> {
                    PlayerState who = match.player(id);
                    ServerPlayer player = server.getPlayerList().getPlayer(id);
                    if (player != null) {
                        players.standUp(player, match.rules().reviveHearts);
                    }
                    String key = prison ? "rescued" : "revived";
                    broadcast(Component.translatable("kulesavasi." + key, playerName(match, match.player(helper)), playerName(match, who)));
                    log.add(match, MatchLog.Kind.RESCUE, null, "kulesavasi.log." + key, "", match.player(helper).name(), who.name());
                }
                case MatchEvent.PlayerCarried(UUID id, UUID carrier) -> {
                    PlayerState who = match.player(id);
                    broadcast(Component.translatable("kulesavasi.carried", playerName(match, match.player(carrier)), playerName(match, who)));
                    ServerPlayer player = server.getPlayerList().getPlayer(carrier);
                    if (player != null) {
                        player.sendSystemMessage(Component.translatable("kulesavasi.carried.hint").withStyle(ChatFormatting.YELLOW));
                    }
                }
                case MatchEvent.PlayerDropped(UUID id) -> {
                    ServerPlayer player = server.getPlayerList().getPlayer(id);
                    if (player != null) {
                        field.unload(player);
                    }
                }
                case MatchEvent.PlayerImprisoned(UUID id, TeamColor captor) -> {
                    PlayerState who = match.player(id);
                    ServerPlayer player = server.getPlayerList().getPlayer(id);
                    if (player != null) {
                        field.unload(player);
                    }
                    broadcast(Component.translatable("kulesavasi.imprisoned", playerName(match, who), teamName(match.team(captor))));
                    log.add(match, MatchLog.Kind.OBJECTIVE, null, "kulesavasi.log.imprisoned", "", who.name(), match.team(captor).name());
                }
                case MatchEvent.LivesGained(TeamColor color, int amount, MatchEvent.Gain why) -> {
                    String key = "kulesavasi.gained." + why.name().toLowerCase(java.util.Locale.ROOT);
                    Component text = Component.translatable(key, teamName(match.team(color)), amount, match.team(color).lives());
                    if (why == MatchEvent.Gain.KILL) {
                        tellTeam(match, color, text);
                    } else {
                        broadcast(text);
                    }
                }
                case MatchEvent.LastStand(UUID id) -> {
                    PlayerState who = match.player(id);
                    broadcast(Component.translatable("kulesavasi.last_stand", playerName(match, who)).withStyle(ChatFormatting.GOLD));
                    log.add(match, MatchLog.Kind.OBJECTIVE, null, "kulesavasi.log.last_stand", "", who.name());
                }
                case MatchEvent.RelicChanged(Relic relic, Relic.State from, UUID by) -> onRelic(match, relic, from, by);
                case MatchEvent.GeneratorChanged(TeamColor color, boolean works, UUID by) -> {
                    broadcast(Component.translatable(works ? by == null ? "kulesavasi.generator.back" : "kulesavasi.generator.fixed" : "kulesavasi.generator.broken",
                            teamName(match.team(color)), match.rules().generatorDown / 20).withStyle(works ? ChatFormatting.GREEN : ChatFormatting.GOLD));
                    if (!works) {
                        log.add(match, MatchLog.Kind.OBJECTIVE, null, "kulesavasi.log.generator", "", match.team(color).name(), match.player(by).name());
                    }
                }
                case MatchEvent.TruceChanged(List<TeamColor> teams, MatchEvent.TruceStep step) -> {
                    MutableComponent names = Component.empty();
                    for (TeamColor color : teams) {
                        names.append(names.getSiblings().isEmpty() ? "" : ", ").append(teamName(match.team(color)));
                    }
                    int left = match.truceOf(teams.getFirst()) == null ? 0 : match.truceOf(teams.getFirst()).left();
                    broadcast(Component.translatable("kulesavasi.truce." + step.name().toLowerCase(java.util.Locale.ROOT), names, left / 20).withStyle(ChatFormatting.AQUA));
                    if (step == MatchEvent.TruceStep.STARTED) {
                        war.truceStarted(match, teams);
                        log.add(match, MatchLog.Kind.PHASE, null, "kulesavasi.log.truce", "");
                    }
                }
                case MatchEvent.WatchTaken(TeamColor color) -> broadcast(Component.translatable("kulesavasi.watch.taken", teamName(match.team(color))).withStyle(ChatFormatting.AQUA));
                case MatchEvent.WatchReveal(TeamColor color) -> {
                    war.reveal(match, color, match.rules().watchShow);
                    tellTeam(match, color, Component.translatable("kulesavasi.watch.show").withStyle(ChatFormatting.AQUA));
                }
                case MatchEvent.Paused() -> {
                    field.freezeWorld(true);
                    announce(Component.translatable("kulesavasi.paused").withStyle(ChatFormatting.AQUA), Component.translatable("kulesavasi.paused.hint"));
                    broadcast(Component.translatable("kulesavasi.paused.hint").withStyle(ChatFormatting.AQUA));
                }
                case MatchEvent.Resumed() -> announce(Component.translatable("kulesavasi.resumed").withStyle(ChatFormatting.GREEN), Component.empty());
                case MatchEvent.TeamEliminated(TeamColor color) ->
                        broadcast(Component.translatable("kulesavasi.eliminated", teamName(match.team(color))).withStyle(ChatFormatting.BOLD));
                case MatchEvent.VoteOpened(Vote vote) -> {
                    for (PlayerState member : match.players()) {
                        ServerPlayer player = server.getPlayerList().getPlayer(member.id());
                        if (player != null) {
                            player.sendSystemMessage(voteMessage(match, vote, vote.asked().contains(member.team())));
                        }
                    }
                }
                case MatchEvent.VoteClosed(Vote vote, boolean passed) -> closeVote(match, vote, passed);
                case MatchEvent.Finished(TeamColor winner) -> {
                    log.add(match, MatchLog.Kind.PHASE, null, winner == null ? "kulesavasi.log.draw" : "kulesavasi.log.won", "", winner == null ? "" : match.team(winner).name());
                    // Sonuç, gösteri bitince duyurulur.
                    if (!show.start(match)) {
                        finished(match);
                    }
                }
            }
            markDirty();
        }
    }

    /** Tamirde yaratıcı mod açılmadan: sandıklardaki ve yerdeki savaş eşyası saklanır, sonra ortaya çıkan her şey kopyadır. */
    private void storeGear(Match match) {
        if (match.startDepot()) {
            int kept = com.cayadev.kulesavasi.rules.Depot.take(arena(), match);
            KuleSavasi.LOGGER.info("Tamir için saklanan savaş eşyası: {}", kept);
            markDirty();
        }
    }

    /** Raunt sonucunun duyurusu ve özet sayfası. */
    void finished(Match match) {
        TeamColor winner = match.winner();
        Component title = winner == null ? Component.translatable("kulesavasi.finished.draw")
                : Component.translatable("kulesavasi.finished.win", teamName(match.team(winner)));
        announce(title, Component.translatable(match.nextRoundLeft() >= 0 ? "kulesavasi.finished.auto" : "kulesavasi.finished.next", match.nextRoundLeft() / 20));
        broadcast(title);
        if (match.finalRound()) {
            broadcast(champion(match));
        }
        for (PlayerState member : match.players()) {
            ServerPlayer player = server.getPlayerList().getPlayer(member.id());
            if (player != null) {
                ModPayloads.sendPage(player, Pages.build(this, player, "ozet", true));
            }
        }
    }

    private void onPhase(Match match, Phase from, Phase to) {
        show.phase(match, from, to);
        KuleSavasi.LOGGER.info("Aşama: {} -> {}", from, to);
        log.add(match, MatchLog.Kind.PHASE, null, "kulesavasi.log.phase", "", "#kulesavasi.phase." + to.name().toLowerCase(java.util.Locale.ROOT));
        Veil.phaseChanged(this, match, from, to);
        storeGear(match);
        if (to.running()) {
            com.cayadev.kulesavasi.rules.Sweep.ground(arena(), match, to == Phase.OPENING);
        }
        switch (to) {
            case BUILD -> {
                if (from == Phase.LOBBY) {
                    players.placeKitChests(match);
                    for (TeamState team : match.teams()) {
                        com.cayadev.kulesavasi.core.Box area = match.layout().area(team.slot());
                        Posts.ensure(this, match, team, new BlockPos(area.centerX(), match.layout().groundY() + 1, area.centerZ()));
                    }
                    broadcast(Component.translatable("kulesavasi.phase.build.start").withStyle(ChatFormatting.GREEN));
                } else if (from == Phase.ENDED) {
                    // Savaş bitince oyuncuların üstündeki onarım kitleri savaşta alınmıştır.
                    for (ServerPlayer online : server.getPlayerList().getPlayers()) {
                        if (match.player(online.getUUID()) != null) {
                            players.markWarKits(online);
                        }
                    }
                    startWallRaise(match);
                    broadcast(Component.translatable("kulesavasi.phase.repair.start", match.round()).withStyle(ChatFormatting.GREEN));
                }
            }
            case COUNTDOWN -> {
                match.setRules(KuleConfig.rules());
                match.setOptions(KuleConfig.options());
                traps.trial().finish();
                control(match);
            }
            case OPENING -> {
                builder = null;
                for (PlayerState ps : match.players()) {
                    ServerPlayer sp = server.getPlayerList().getPlayer(ps.id());
                    if (sp != null) {
                        com.cayadev.kulesavasi.gun.Guns.strip(sp);
                    }
                }
                for (TeamState team : match.teams()) {
                    int hidden = com.cayadev.kulesavasi.rules.Sweep.stored(arena(), match, team);
                    if (hidden > 0) {
                        tellTeam(match, team.color(), Component.translatable("kulesavasi.scan.swept", hidden).withStyle(ChatFormatting.YELLOW));
                    }
                }
                com.cayadev.kulesavasi.rules.Depot.giveBack(arena(), match);
                players.fillKitChests(match);
                TrapPlan.save(this, match);
                traps.refill(match);
                for (PlayerState state : match.players()) {
                    for (TeamState team : match.teams()) {
                        if (team.color() == state.team()) {
                            Posts.ensure(this, match, team, BlockPos.containing(players.basePoint(match, state)));
                        }
                    }
                }
                backups.take("raunt-basi", this::reportBackup);
                wallDrop = new ArenaBuilder.WallDrop(arena(), match.layout(), Math.max(1, match.options().opening() - 20));
                announce(Component.translatable("kulesavasi.phase.opening"), Component.empty());
            }
            case BATTLE -> {
                announce(Component.translatable("kulesavasi.phase.battle").withStyle(ChatFormatting.RED), Component.empty());
                if (match.idleOpen()) {
                    broadcast(Component.translatable("kulesavasi.objective.open", match.rules().idleHold / 20, match.rules().idleReward).withStyle(ChatFormatting.YELLOW));
                }
            }
            case ENDED -> {
                traps.reset();
                war.clear(match);
                clones.clear();
                backups.take("raunt-sonu", this::reportBackup);
            }
            default -> {
            }
        }
        players.syncTeams(match);
        for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
            players.sync(player);
        }
        save();
    }

    static MutableComponent playerName(Match match, PlayerState player) {
        return Component.literal(player.name()).withColor(player.team().rgb());
    }

    /** Bütün rauntların kazananı: en çok raunt alan; eşitlikte berabere. */
    private static Component champion(Match match) {
        TeamState best = null;
        boolean tie = true;
        for (TeamState team : match.teams()) {
            if (best == null || team.wins() > best.wins()) {
                best = team;
                tie = false;
            } else if (team.wins() == best.wins()) {
                tie = true;
            }
        }
        return (tie ? Component.translatable("kulesavasi.champion.draw") : Component.translatable("kulesavasi.champion", teamName(best), best.wins()))
                .withStyle(ChatFormatting.BOLD);
    }

    private void onRelic(Match match, Relic relic, Relic.State from, UUID by) {
        PlayerState who = by == null ? null : match.player(by);
        if (relic.kind() == Relic.Kind.TAG) {
            if (from == null) {
                ServerPlayer owner = server.getPlayerList().getPlayer(relic.player());
                net.minecraft.world.phys.Vec3 at = owner != null && WorldGuard.isArena(owner.level())
                        ? BattleField.ground(arena(), owner.position(), match.layout().bottomY()) : players.basePoint(match, match.player(relic.player()));
                match.placeRelic(relic, at.x, at.y, at.z);
            } else if (relic.state() == Relic.State.CARRIED && who != null) {
                tellTeam(match, relic.owner(), Component.translatable("kulesavasi.tag.taken", playerName(match, who), playerName(match, match.player(relic.player()))));
            }
            return;
        }
        Component owner = teamName(match.team(relic.owner()));
        Component text = switch (relic.state()) {
            case CARRIED -> Component.translatable("kulesavasi.banner.taken", playerName(match, who), owner);
            case DROPPED -> Component.translatable("kulesavasi.banner.dropped", owner);
            case AWAY -> Component.translatable("kulesavasi.banner.delivered", playerName(match, who), owner);
            case HOME -> Component.translatable("kulesavasi.banner.home", owner);
        };
        broadcast(text);
        if (relic.state() == Relic.State.AWAY) {
            log.add(match, MatchLog.Kind.OBJECTIVE, null, "kulesavasi.log.banner", "", who.name(), match.team(relic.owner()).name());
        }
        Posts.syncBanner(this, match, match.team(relic.owner()));
    }

    private void reportBackup(boolean done) {
        if (!done) {
            broadcast(Component.translatable("kulesavasi.backup.failed").withStyle(ChatFormatting.RED));
        }
    }

    // --- Savaştan önceki kontrol

    /** Sorunu olan takım yapıma döner ve sorunları yalnız kendisi görür. */
    private void control(Match match) {
        for (TeamState team : match.teams()) {
            List<Scan.Finding> found = Scan.team(arena(), match, team.color());
            if (!found.isEmpty()) {
                tellTeam(match, team.color(), scanMessage(found));
                match.clearReady(team.color());
            }
        }
    }

    public static Component scanMessage(List<Scan.Finding> found) {
        MutableComponent message = Component.translatable("kulesavasi.scan.found").withStyle(ChatFormatting.RED);
        for (Scan.Finding one : found) {
            boolean closed = one.what().endsWith(Scan.CLOSED_IN);
            Component what = closed ? Component.translatable("kulesavasi.scan.closed", itemName(one.what().replace(Scan.CLOSED_IN, ""))) : itemName(one.what());
            message.append(Component.literal("\n- ").append(what).append(" (" + one.pos().toShortString() + ")").withStyle(ChatFormatting.YELLOW));
        }
        return message;
    }

    // --- Oylama

    /**
     * Oylama açar. Yalnız çevrimiçi oyuncusu olan ve elenmemiş takımlara sorulur.
     *
     * @return aynı oylama zaten açıksa null
     */
    public Vote openVote(Vote.Kind kind, TeamColor starter, String payload) {
        Match match = match();
        List<TeamColor> asked = new ArrayList<>();
        for (TeamState team : match.teams()) {
            boolean online = match.members(team.color()).stream().anyMatch(PlayerState::online);
            if (online && !team.eliminated() && !(kind == Vote.Kind.FORFEIT && team.color().name().equals(payload))) {
                asked.add(team.color());
            }
        }
        Vote vote = match.openVote(kind, starter, payload, KuleConfig.VOTE_TIME.get() * 20, asked);
        handleEvents(match);
        return vote;
    }

    /** Ateşkes oylaması yalnız ilgili takımlara sorulur. */
    public Vote openTruce(TeamColor starter, List<TeamColor> others, boolean longer) {
        Match match = match();
        Vote vote = match.openVote(longer ? Vote.Kind.TRUCE_LONGER : Vote.Kind.TRUCE, starter, "", KuleConfig.VOTE_TIME.get() * 20, others);
        handleEvents(match);
        return vote;
    }

    private static Component voteMessage(Match match, Vote vote, boolean asked) {
        MutableComponent message = Component.translatable("kulesavasi.vote.opened", Pages.describe(match, vote)).withStyle(ChatFormatting.AQUA);
        if (asked) {
            message.append(" ").append(link("kulesavasi.vote.button.yes", "/kule oy evet " + vote.id(), ChatFormatting.GREEN))
                    .append(" ").append(link("kulesavasi.vote.button.no", "/kule oy hayir " + vote.id(), ChatFormatting.RED));
        }
        return message;
    }

    private static Component link(String key, String command, ChatFormatting color) {
        return Component.literal("[").append(Component.translatable(key, "")).append("]")
                .withStyle(style -> style.withColor(color).withBold(true).withClickEvent(new ClickEvent.RunCommand(command)));
    }

    private void closeVote(Match match, Vote vote, boolean passed) {
        broadcast(Component.translatable(passed ? "kulesavasi.vote.passed" : "kulesavasi.vote.failed", Pages.describe(match, vote))
                .withStyle(passed ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        log.add(match, MatchLog.Kind.VOTE, null, passed ? "kulesavasi.log.vote.passed" : "kulesavasi.log.vote.failed", "",
                "#kulesavasi.votekind." + vote.kind().name().toLowerCase(java.util.Locale.ROOT));
        if (!passed) {
            return;
        }
        switch (vote.kind()) {
            case ITEM -> match.allowVotedItem(vote.payload());
            case BAN_ITEM -> match.banVotedItem(vote.payload());
            case RESTORE -> {
                String[] parts = vote.payload().split("\\|");
                Snapshots.Index index = backups.find(parts[0]);
                if (index == null || !backups.restore(index, parts.length > 1 ? TeamColor.valueOf(parts[1]) : null)) {
                    broadcast(Component.translatable("kulesavasi.backup.failed").withStyle(ChatFormatting.RED));
                }
            }
            case PAUSE -> {
                match.pause();
                handleEvents(match);
            }
            case TRUCE -> {
                List<TeamColor> sides = new ArrayList<>(vote.asked());
                sides.add(vote.starter());
                match.startTruce(sides);
                handleEvents(match);
            }
            case TRUCE_LONGER -> {
                match.prolongTruce(vote.starter());
                handleEvents(match);
            }
            case FORFEIT -> {
                TeamColor gone = TeamColor.valueOf(vote.payload());
                if (match.withdraw(gone)) {
                    broadcast(Component.translatable("kulesavasi.withdrawn", teamName(match.team(gone))));
                    for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
                        players.sync(player);
                    }
                }
                handleEvents(match);
            }
            case OUTSIDERS -> outsiders.allowed(match, vote.payload());
            case POINTS -> {
                try {
                    int amount = Integer.parseInt(vote.payload());
                    match.grantPoints(vote.starter(), amount);
                } catch (NumberFormatException ignored) {
                }
            }
            default -> {
            }
        }
    }

    // --- Oyuncu olayları

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (instance != null && event.getEntity() instanceof ServerPlayer player) {
            instance.clones.returned(player.getUUID());
            instance.clones.joined(player);
            instance.show.login(player);
            instance.players.login(player);
            instance.show.join(player);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (instance != null && event.getEntity() instanceof ServerPlayer player) {
            instance.clones.leaveBody(player);
            instance.clones.removeAll(player.getUUID());
            instance.players.logout(player);
            instance.show.logout(player);
            instance.guns.forget(player.getUUID());
            instance.outsiders.forget(player.getUUID());
            instance.boundaries.hide(player.getUUID());
        }
    }

    /** Maç dışındaki ölümde yeniden doğan oyuncu. */
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (instance != null && event.getEntity() instanceof ServerPlayer player) {
            instance.guns.forget(player.getUUID());
            instance.players.sync(player);
        }
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (instance != null && event.getEntity() instanceof ServerPlayer player) {
            instance.guns.forget(player.getUUID());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onDamage(LivingIncomingDamageEvent event) {
        if (instance == null || !(event.getEntity() instanceof ServerPlayer victim) || instance.match() == null
                || instance.match().player(victim.getUUID()) == null || !WorldGuard.isArena(victim.level())) {
            return;
        }
        UUID attacker = Players.attackerOf(event.getSource());
        PlayerState state = instance.match().player(victim.getUUID());
        if (state.fireProof() && event.getSource().is(net.minecraft.tags.DamageTypeTags.IS_FIRE)) {
            event.setCanceled(true);
            victim.clearFire();
            return;
        }
        if (event.getSource().is(net.minecraft.tags.DamageTypeTags.IS_FALL) && instance.players.isOutsideFallProtected(victim)) {
            event.setCanceled(true);
            victim.resetFallDistance();
            if (instance.match().phase() != Phase.BUILD
                    && com.cayadev.kulesavasi.core.RuleEngine.isOutsideMap(instance.match().layout(), victim.getBlockX(), victim.getBlockY(), victim.getBlockZ())) {
                instance.players.sendHome(victim, instance.match(), state);
                victim.sendOverlayMessage(Component.translatable("kulesavasi.outside.returned").withStyle(ChatFormatting.YELLOW));
            }
            return;
        }
        if (instance.war.grapples().climbing(victim.getUUID())) {
            event.setCanceled(true);
            return;
        }
        if (attacker != null && !attacker.equals(victim.getUUID())) {
            instance.match().strike(attacker);
        }
        if (!instance.match().damageAllowed(victim.getUUID(), attacker)) {
            event.setCanceled(true);
        } else if (attacker != null && !attacker.equals(victim.getUUID())) {
            instance.players.rememberHit(victim.getUUID(), attacker);
        }
        if (!event.isCanceled()) {
            instance.clones.bodyHurt(victim.getUUID());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (instance != null && entity instanceof ServerPlayer player && instance.players.fall(player, event.getSource())) {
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

    public void tellTeam(Match match, TeamColor team, Component message) {
        for (PlayerState member : match.members(team)) {
            ServerPlayer player = server.getPlayerList().getPlayer(member.id());
            if (player != null) {
                player.sendSystemMessage(message);
            }
        }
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

    /** Kimlikten okunur ad: eşya, büyü veya olduğu gibi metin. */
    public static MutableComponent itemName(String id) {
        Identifier parsed = id.contains(":") ? Identifier.tryParse(id) : null;
        if (parsed != null && BuiltInRegistries.ITEM.containsKey(parsed)) {
            return new ItemStack(BuiltInRegistries.ITEM.getValue(parsed)).getHoverName().copy();
        }
        return Component.literal(id);
    }

    /** Kayıttaki metin: # ile başlayan çeviri anahtarı, iki nokta içeren eşya kimliğidir. */
    static Component readable(String text) {
        return text.startsWith("#") ? Component.translatable(text.substring(1)) : itemName(text);
    }

    public void logViolation(ServerPlayer player, Reason reason, BlockPos pos, String what) {
        Match match = match();
        PlayerState state = match == null ? null : match.player(player.getUUID());
        if (state != null) {
            state.count(Stat.VIOLATIONS, 1);
            log.add(match, MatchLog.Kind.VIOLATION, state.team(), "kulesavasi.log.violation", pos.toShortString(), state.name(),
                    "#" + reason.key() + ".short", what);
        }
    }
}
