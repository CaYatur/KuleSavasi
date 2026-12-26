package com.cayadev.kulesavasi.command;

import com.cayadev.kulesavasi.KuleConfig;
import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.ArenaSettings;
import com.cayadev.kulesavasi.core.Box;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.Region;
import com.cayadev.kulesavasi.core.RegionBook;
import com.cayadev.kulesavasi.core.Roster;
import com.cayadev.kulesavasi.core.Team;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.Zone;
import com.cayadev.kulesavasi.game.ArenaBuilder;
import com.cayadev.kulesavasi.game.Backup;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.net.ModPayloads;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

/** /kule ve altındakiler. Menüdeki düğmeler de bunları çalıştırır, bu yüzden bütün yetki denetimi buradadır. */
public final class KuleCommand {
    private static final Predicate<CommandSourceStack> ORGANIZER = Commands.hasPermission(Commands.LEVEL_GAMEMASTERS);
    private static final Map<UUID, Corner[]> SELECTIONS = new HashMap<>();
    private static final SuggestionProvider<CommandSourceStack> TEAMS = (context, builder) ->
            SharedSuggestionProvider.suggest(GameService.get().state().roster().teams().stream().map(team -> team.color().key()), builder);
    private static final SuggestionProvider<CommandSourceStack> COLORS = (context, builder) ->
            SharedSuggestionProvider.suggest(Arrays.stream(TeamColor.values()).map(TeamColor::key), builder);
    private static final SuggestionProvider<CommandSourceStack> REGIONS = (context, builder) ->
            SharedSuggestionProvider.suggest(GameService.get().state().regions().regions().stream().map(region -> StringArgumentType.escapeIfRequired(region.name())), builder);

    private record Corner(String world, BlockPos pos) {
    }

    private interface Action {
        int run(CommandContext<CommandSourceStack> context, GameService game) throws CommandSyntaxException;
    }

    private KuleCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(literal("kule")
                .executes(run((context, game) -> {
                    if (context.getSource().getPlayer() == null) {
                        return help(context.getSource());
                    }
                    ModPayloads.openMenu(game, context.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(literal("yardim").executes(run((context, game) -> help(context.getSource()))))
                .then(team())
                .then(arena())
                .then(region())
                .then(player())
                .then(literal("basla").requires(ORGANIZER)
                        .executes(run((context, game) -> start(context, game, false)))
                        .then(literal("tek").executes(run((context, game) -> start(context, game, true)))))
                .then(literal("hazir").executes(run((context, game) -> ready(context, game, true)))
                        .then(literal("iptal").executes(run((context, game) -> ready(context, game, false)))))
                .then(literal("canlan").executes(run(KuleCommand::respawn)))
                .then(literal("dogus").executes(run(KuleCommand::spawn)))
                .then(literal("sandik").executes(run(KuleCommand::chest)))
                .then(literal("yeniraunt").requires(ORGANIZER).executes(run((context, game) -> {
                    if (game.match() == null || !game.match().nextRound()) {
                        return fail(context, "kulesavasi.error.phase");
                    }
                    game.handleEvents(game.match());
                    return 1;
                })))
                .then(literal("bitir").requires(ORGANIZER).executes(run((context, game) -> {
                    if (game.match() == null || !game.match().stop()) {
                        return fail(context, "kulesavasi.error.phase");
                    }
                    game.handleEvents(game.match());
                    return 1;
                })))
                .then(literal("kapat").requires(ORGANIZER).executes(run((context, game) -> {
                    if (game.match() == null) {
                        return fail(context, "kulesavasi.error.no_match");
                    }
                    if (game.match().phase().running()) {
                        return fail(context, "kulesavasi.error.close_running");
                    }
                    game.closeMatch();
                    game.broadcast(Component.translatable("kulesavasi.closed"));
                    return 1;
                })))
                .then(literal("durum").executes(run(KuleCommand::status)))
                .then(literal("yedek").requires(ORGANIZER)
                        .then(literal("al").executes(run(KuleCommand::backup)))
                        .then(literal("liste").executes(run((context, game) -> {
                            try {
                                return ok(context, Component.literal(String.join("\n", Backup.list(game.server()))));
                            } catch (IOException e) {
                                KuleSavasi.LOGGER.error("Yedekler okunamadı", e);
                                return fail(context, "kulesavasi.backup.failed");
                            }
                        })))));
    }

    // --- Takım

    private static LiteralArgumentBuilder<CommandSourceStack> team() {
        return literal("takim")
                .then(literal("kur").requires(ORGANIZER).then(word("ad").then(word("renk").suggests(COLORS).executes(run((context, game) -> {
                    TeamColor color = TeamColor.parse(text(context, "renk")).orElse(null);
                    if (color == null) {
                        return fail(context, "kulesavasi.error.color");
                    }
                    Team team = game.state().roster().create(text(context, "ad"), color);
                    if (team == null) {
                        return fail(context, "kulesavasi.error.team_taken");
                    }
                    game.save();
                    return ok(context, Component.translatable("kulesavasi.team.created", GameService.teamName(team)));
                })))))
                .then(literal("sil").requires(ORGANIZER).then(word("takim").suggests(TEAMS).executes(run((context, game) -> {
                    Team team = game.state().roster().find(text(context, "takim"));
                    if (team == null) {
                        return fail(context, "kulesavasi.error.no_team");
                    }
                    if (locked(game)) {
                        return fail(context, "kulesavasi.error.teams_locked");
                    }
                    game.state().roster().delete(team.color());
                    game.state().regions().removeOwnedBy(team.color());
                    game.save();
                    return ok(context, Component.translatable("kulesavasi.team.deleted", GameService.teamName(team)));
                }))))
                .then(literal("katil").then(word("takim").suggests(TEAMS)
                        .executes(run((context, game) -> join(context, game, context.getSource().getPlayerOrException())))
                        .then(Commands.argument("oyuncu", EntityArgument.player()).requires(ORGANIZER)
                                .executes(run((context, game) -> join(context, game, EntityArgument.getPlayer(context, "oyuncu")))))))
                .then(literal("ayril")
                        .executes(run((context, game) -> leave(context, game, context.getSource().getPlayerOrException())))
                        .then(Commands.argument("oyuncu", EntityArgument.player()).requires(ORGANIZER)
                                .executes(run((context, game) -> leave(context, game, EntityArgument.getPlayer(context, "oyuncu"))))))
                .then(literal("liste").executes(run((context, game) -> {
                    MutableComponent message = Component.translatable("kulesavasi.team.list");
                    for (Team team : game.state().roster().teams()) {
                        message.append("\n").append(GameService.teamName(team)).append(": " + String.join(", ", team.members().values()));
                    }
                    return ok(context, message);
                })))
                .then(literal("bilgi")
                        .executes(run((context, game) -> info(context, game, game.state().roster().teamOf(context.getSource().getPlayerOrException().getUUID()))))
                        .then(word("takim").suggests(TEAMS)
                                .executes(run((context, game) -> info(context, game, game.state().roster().find(text(context, "takim")))))));
    }

    /** Takımlar yalnız lobide değişir. */
    private static boolean locked(GameService game) {
        return game.match() != null && game.match().phase() != Phase.LOBBY;
    }

    private static int join(CommandContext<CommandSourceStack> context, GameService game, ServerPlayer player) {
        Team team = game.state().roster().find(text(context, "takim"));
        if (team == null) {
            return fail(context, "kulesavasi.error.no_team");
        }
        if (locked(game)) {
            return fail(context, "kulesavasi.error.teams_locked");
        }
        game.state().roster().join(player.getUUID(), player.getScoreboardName(), team);
        game.save();
        game.broadcast(Component.translatable("kulesavasi.team.joined", player.getDisplayName(), GameService.teamName(team)));
        return 1;
    }

    private static int leave(CommandContext<CommandSourceStack> context, GameService game, ServerPlayer player) {
        if (locked(game)) {
            return fail(context, "kulesavasi.error.teams_locked");
        }
        Team team = game.state().roster().leave(player.getUUID());
        if (team == null) {
            return fail(context, "kulesavasi.error.not_in_team");
        }
        game.save();
        game.broadcast(Component.translatable("kulesavasi.team.left", player.getDisplayName(), GameService.teamName(team)));
        return 1;
    }

    private static int info(CommandContext<CommandSourceStack> context, GameService game, Team team) {
        if (team == null) {
            return fail(context, "kulesavasi.error.no_team");
        }
        MutableComponent message = GameService.teamName(team).append(" (" + team.color().key() + ")");
        team.members().forEach((id, name) -> message.append("\n- " + name)
                .append(Component.translatable(game.server().getPlayerList().getPlayer(id) == null ? "kulesavasi.offline" : "kulesavasi.online").withStyle(ChatFormatting.GRAY)));
        return ok(context, message);
    }

    // --- Arena

    private static LiteralArgumentBuilder<CommandSourceStack> arena() {
        RequiredArgumentBuilder<CommandSourceStack, Integer> count = Commands.argument("takim_sayisi", IntegerArgumentType.integer(2, 4));
        count.executes(run((context, game) -> create(context, game, settings(context))));
        count.then(literal("kucuk").executes(run((context, game) -> create(context, game, settings(context).withArea(35, 51)))));
        count.then(literal("orta").executes(run((context, game) -> create(context, game, settings(context)))));
        count.then(literal("buyuk").executes(run((context, game) -> create(context, game, settings(context).withArea(67, 115)))));
        count.then(literal("ozel").then(Commands.argument("uzunluk", IntegerArgumentType.integer(9, 256))
                .then(Commands.argument("genislik", IntegerArgumentType.integer(9, 256)).executes(run((context, game) -> create(context, game,
                        settings(context).withArea(IntegerArgumentType.getInteger(context, "uzunluk"), IntegerArgumentType.getInteger(context, "genislik"))))))));
        return literal("arena")
                .then(literal("kur").requires(ORGANIZER).then(count))
                .then(literal("git").executes(run((context, game) -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    Match match = game.match();
                    if (match == null || !match.arenaReady()) {
                        return fail(context, "kulesavasi.error.no_match");
                    }
                    if (match.phase() != Phase.LOBBY) {
                        return fail(context, "kulesavasi.error.phase");
                    }
                    player.teleportTo(game.arena(), match.originX(), ArenaBuilder.platformY(match.layout()) + 1, match.layout().inner().centerZ(), Set.of(), 0, 30, true);
                    return 1;
                })))
                .then(literal("don").executes(run((context, game) -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    if (player.level() != game.arena() || game.match() != null && game.match().player(player.getUUID()) != null) {
                        return fail(context, "kulesavasi.error.phase");
                    }
                    game.players().toOverworld(player);
                    return 1;
                })));
    }

    private static ArenaSettings settings(CommandContext<CommandSourceStack> context) {
        return KuleConfig.arena(IntegerArgumentType.getInteger(context, "takim_sayisi"));
    }

    private static int create(CommandContext<CommandSourceStack> context, GameService game, ArenaSettings settings) {
        if (game.match() != null && game.match().phase() != Phase.LOBBY) {
            return fail(context, "kulesavasi.error.match_open");
        }
        if (game.buildPercent() >= 0) {
            return fail(context, "kulesavasi.error.arena_busy");
        }
        String problem = settings.problem();
        if (!problem.isEmpty()) {
            return fail(context, "kulesavasi.error.arena." + problem);
        }
        game.createArena(settings);
        game.broadcast(Component.translatable("kulesavasi.arena.started", settings.teams(), settings.length(), settings.width()));
        return 1;
    }

    // --- Maç

    private static int start(CommandContext<CommandSourceStack> context, GameService game, boolean alone) {
        Match.StartProblem problem = game.startBuild(alone);
        return problem == Match.StartProblem.NONE ? 1 : fail(context, "kulesavasi.error.start." + problem.name().toLowerCase(Locale.ROOT));
    }

    private static PlayerState self(CommandContext<CommandSourceStack> context, GameService game) throws CommandSyntaxException {
        return game.match() == null ? null : game.match().player(context.getSource().getPlayerOrException().getUUID());
    }

    private static int ready(CommandContext<CommandSourceStack> context, GameService game, boolean ready) throws CommandSyntaxException {
        PlayerState state = self(context, game);
        if (state == null) {
            return fail(context, "kulesavasi.reason.not_in_match");
        }
        if (!game.match().setReady(state.id(), ready)) {
            return fail(context, "kulesavasi.error.phase");
        }
        game.broadcast(Component.translatable(ready ? "kulesavasi.ready" : "kulesavasi.unready", context.getSource().getDisplayName()));
        if (ready && game.match().round() == 1) {
            context.getSource().sendSystemMessage(Component.translatable("kulesavasi.ready.warning").withStyle(ChatFormatting.YELLOW));
        }
        game.handleEvents(game.match());
        return 1;
    }

    private static int respawn(CommandContext<CommandSourceStack> context, GameService game) throws CommandSyntaxException {
        PlayerState state = self(context, game);
        if (state == null || !game.match().respawn(state.id())) {
            return fail(context, "kulesavasi.error.respawn");
        }
        game.handleEvents(game.match());
        return 1;
    }

    private static int spawn(CommandContext<CommandSourceStack> context, GameService game) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        PlayerState state = self(context, game);
        BlockPos pos = player.blockPosition();
        if (state == null || game.match().phase() != Phase.BUILD
                || !game.match().zoneAt(pos.getX(), pos.getY(), pos.getZ()).equals(Zone.area(state.team()))) {
            return fail(context, "kulesavasi.error.own_area");
        }
        game.match().team(state.team()).setSpawn(pos.getX(), pos.getY(), pos.getZ());
        game.save();
        return ok(context, Component.translatable("kulesavasi.spawn.set", pos.toShortString()));
    }

    private static int chest(CommandContext<CommandSourceStack> context, GameService game) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        PlayerState state = self(context, game);
        if (state == null || !game.players().moveKitChest(state, player.blockPosition(), player.getDirection().getOpposite())) {
            return fail(context, "kulesavasi.error.chest");
        }
        game.save();
        return ok(context, Component.translatable("kulesavasi.kit.moved"));
    }

    private static int status(CommandContext<CommandSourceStack> context, GameService game) {
        Match match = game.match();
        if (match == null) {
            return fail(context, "kulesavasi.error.no_match");
        }
        MutableComponent message = Component.translatable("kulesavasi.phase." + match.phase().name().toLowerCase(Locale.ROOT));
        if (game.buildPercent() >= 0) {
            message.append(" (" + game.buildPercent() + "%)");
        }
        match.teams().forEach(team -> message.append("\n").append(GameService.teamName(team)).append(": ")
                .append(Component.translatable("kulesavasi.status.team", match.aliveCount(team.color()), match.members(team.color()).size(), team.lives())));
        return ok(context, message);
    }

    private static int backup(CommandContext<CommandSourceStack> context, GameService game) {
        try {
            return ok(context, Component.translatable("kulesavasi.backup.done", Backup.take(game.server()).getFileName().toString()));
        } catch (IOException e) {
            KuleSavasi.LOGGER.error("Yedek alınamadı", e);
            return fail(context, "kulesavasi.backup.failed");
        }
    }

    // --- Yapım sürerken oyuncu katma ve çıkarma

    private static LiteralArgumentBuilder<CommandSourceStack> player() {
        return literal("oyuncu").requires(ORGANIZER)
                .then(literal("ekle").then(Commands.argument("oyuncu", EntityArgument.player()).then(word("takim").suggests(TEAMS).executes(run((context, game) -> {
                    ServerPlayer player = EntityArgument.getPlayer(context, "oyuncu");
                    Team team = game.state().roster().find(text(context, "takim"));
                    if (team == null) {
                        return fail(context, "kulesavasi.error.no_team");
                    }
                    if (game.match() == null || !game.players().add(player, team.color())) {
                        return fail(context, "kulesavasi.error.phase");
                    }
                    game.state().roster().join(player.getUUID(), player.getScoreboardName(), team);
                    game.save();
                    game.broadcast(Component.translatable("kulesavasi.team.joined", player.getDisplayName(), GameService.teamName(team)));
                    return 1;
                })))))
                .then(literal("cikar").then(Commands.argument("oyuncu", EntityArgument.player()).executes(run((context, game) -> {
                    ServerPlayer player = EntityArgument.getPlayer(context, "oyuncu");
                    if (game.match() == null || !game.match().removePlayer(player.getUUID())) {
                        return fail(context, "kulesavasi.error.phase");
                    }
                    game.state().roster().leave(player.getUUID());
                    game.players().sync(player);
                    game.save();
                    return ok(context, Component.translatable("kulesavasi.player.removed", player.getDisplayName()));
                }))));
    }

    // --- Bölge

    private static LiteralArgumentBuilder<CommandSourceStack> region() {
        return literal("bolge")
                .then(literal("sec").requires(ORGANIZER).then(Commands.argument("kose", IntegerArgumentType.integer(1, 2)).executes(run((context, game) -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    int corner = IntegerArgumentType.getInteger(context, "kose");
                    Corner[] corners = SELECTIONS.computeIfAbsent(player.getUUID(), id -> new Corner[2]);
                    corners[corner - 1] = new Corner(player.level().dimension().identifier().toString(), player.blockPosition());
                    return ok(context, Component.translatable("kulesavasi.region.corner", corner, player.blockPosition().toShortString()));
                }))))
                .then(literal("kur").requires(ORGANIZER).then(word("ad").then(word("takim").suggests(TEAMS).executes(run(KuleCommand::createRegion)))))
                .then(literal("sil").requires(ORGANIZER).then(word("ad").suggests(REGIONS).executes(run((context, game) -> {
                    if (!game.state().regions().remove(text(context, "ad"))) {
                        return fail(context, "kulesavasi.error.no_region");
                    }
                    game.save();
                    return ok(context, Component.translatable("kulesavasi.region.deleted", text(context, "ad")));
                }))))
                .then(literal("devret").requires(ORGANIZER).then(word("ad").suggests(REGIONS).then(word("takim").suggests(TEAMS).executes(run((context, game) -> {
                    Team team = game.state().roster().find(text(context, "takim"));
                    if (team == null) {
                        return fail(context, "kulesavasi.error.no_team");
                    }
                    if (game.state().regions().byName(text(context, "ad")) == null) {
                        return fail(context, "kulesavasi.error.no_region");
                    }
                    if (game.state().regions().transfer(text(context, "ad"), team.color()) != RegionBook.Result.OK) {
                        return fail(context, "kulesavasi.error.region.overlaps");
                    }
                    game.save();
                    return ok(context, Component.translatable("kulesavasi.region.transferred", text(context, "ad"), GameService.teamName(team)));
                })))))
                .then(literal("liste").executes(run((context, game) -> {
                    MutableComponent message = Component.translatable("kulesavasi.region.list");
                    for (Region region : game.state().regions().regions()) {
                        message.append("\n").append(describe(game.state().roster(), region));
                    }
                    return ok(context, message);
                })))
                .then(literal("bilgi")
                        .executes(run((context, game) -> {
                            ServerPlayer player = context.getSource().getPlayerOrException();
                            BlockPos pos = player.blockPosition();
                            Region region = game.state().regions().at(player.level().dimension().identifier().toString(), pos.getX(), pos.getY(), pos.getZ());
                            return region == null ? fail(context, "kulesavasi.error.no_region") : ok(context, describe(game.state().roster(), region));
                        }))
                        .then(word("ad").suggests(REGIONS).executes(run((context, game) -> {
                            Region region = game.state().regions().byName(text(context, "ad"));
                            return region == null ? fail(context, "kulesavasi.error.no_region") : ok(context, describe(game.state().roster(), region));
                        }))))
                .then(literal("goster")
                        .executes(run((context, game) -> show(context, game, 30)))
                        .then(literal("sonsuz").executes(run((context, game) -> show(context, game, 0))))
                        .then(Commands.argument("saniye", IntegerArgumentType.integer(1, 3600))
                                .executes(run((context, game) -> show(context, game, IntegerArgumentType.getInteger(context, "saniye"))))))
                .then(literal("gizle").executes(run((context, game) -> {
                    game.boundaries().hide(context.getSource().getPlayerOrException().getUUID());
                    return ok(context, Component.translatable("kulesavasi.region.hidden"));
                })));
    }

    private static int show(CommandContext<CommandSourceStack> context, GameService game, int seconds) throws CommandSyntaxException {
        game.boundaries().show(context.getSource().getPlayerOrException().getUUID(), seconds);
        return ok(context, Component.translatable("kulesavasi.region.shown"));
    }

    private static int createRegion(CommandContext<CommandSourceStack> context, GameService game) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        Corner[] corners = SELECTIONS.get(player.getUUID());
        if (corners == null || corners[0] == null || corners[1] == null || !corners[0].world().equals(corners[1].world())) {
            return fail(context, "kulesavasi.error.region.corners");
        }
        if (corners[0].world().equals(KuleSavasi.ARENA.identifier().toString())) {
            return fail(context, "kulesavasi.error.region.arena");
        }
        Team team = game.state().roster().find(text(context, "takim"));
        if (team == null) {
            return fail(context, "kulesavasi.error.no_team");
        }
        BlockPos a = corners[0].pos();
        BlockPos b = corners[1].pos();
        Region region = new Region(text(context, "ad"), corners[0].world(),
                Box.ofCorners(a.getX(), a.getY(), a.getZ(), b.getX(), b.getY(), b.getZ()), team.color());
        RegionBook.Result result = game.state().regions().add(region);
        if (result != RegionBook.Result.OK) {
            return fail(context, "kulesavasi.error.region." + result.name().toLowerCase(Locale.ROOT));
        }
        game.save();
        return ok(context, Component.translatable("kulesavasi.region.created", describe(game.state().roster(), region)));
    }

    private static Component describe(Roster roster, Region region) {
        Team team = roster.byColor(region.owner());
        Box box = region.box();
        return Component.literal(region.name() + " - ").append(team == null ? Component.literal(region.owner().key()) : GameService.teamName(team))
                .append(" - " + box.sizeX() + "x" + box.sizeY() + "x" + box.sizeZ() + " (" + box.minX() + " " + box.minY() + " " + box.minZ()
                        + " / " + box.maxX() + " " + box.maxY() + " " + box.maxZ() + ")");
    }

    // --- Kısaltmalar

    private static int help(CommandSourceStack source) {
        source.sendSystemMessage(Component.translatable("kulesavasi.help"));
        if (ORGANIZER.test(source)) {
            source.sendSystemMessage(Component.translatable("kulesavasi.help.organizer"));
        }
        return 1;
    }

    private static com.mojang.brigadier.Command<CommandSourceStack> run(Action action) {
        return context -> {
            GameService game = GameService.get();
            return game == null ? 0 : action.run(context, game);
        };
    }

    private static int ok(CommandContext<CommandSourceStack> context, Component message) {
        context.getSource().sendSuccess(() -> message, false);
        return 1;
    }

    private static int fail(CommandContext<CommandSourceStack> context, String key) {
        context.getSource().sendFailure(Component.translatable(key));
        return 0;
    }

    private static String text(CommandContext<CommandSourceStack> context, String name) {
        return StringArgumentType.getString(context, name);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> literal(String name) {
        return Commands.literal(name);
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> word(String name) {
        return Commands.argument(name, StringArgumentType.string());
    }
}
