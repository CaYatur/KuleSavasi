package com.cayadev.kulesavasi.command;

import com.cayadev.kulesavasi.KuleConfig;
import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.ArenaSettings;
import com.cayadev.kulesavasi.core.BanGroup;
import com.cayadev.kulesavasi.core.BanList;
import com.cayadev.kulesavasi.core.Box;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.Region;
import com.cayadev.kulesavasi.core.RegionBook;
import com.cayadev.kulesavasi.core.Roster;
import com.cayadev.kulesavasi.core.Team;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.Vote;
import com.cayadev.kulesavasi.core.Zone;
import com.cayadev.kulesavasi.game.ArenaBuilder;
import com.cayadev.kulesavasi.game.Backup;
import com.cayadev.kulesavasi.core.shop.Good;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.war.Shop;
import com.cayadev.kulesavasi.game.Pages;
import com.cayadev.kulesavasi.game.Scan;
import com.cayadev.kulesavasi.net.ModPayloads;
import com.cayadev.kulesavasi.net.PagePayload;
import com.cayadev.kulesavasi.rules.Bans;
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
import java.util.List;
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
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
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
    private static final SuggestionProvider<CommandSourceStack> MEMBERS = (context, builder) ->
            SharedSuggestionProvider.suggest(GameService.get().state().roster().memberNames().stream().map(StringArgumentType::escapeIfRequired), builder);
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
                .then(literal("vazgec").executes(run(KuleCommand::giveUp)))
                .then(literal("birak").executes(run((context, game) -> {
                    PlayerState state = self(context, game);
                    if (state == null || game.match().carriedBy(state.id()) == null && game.match().relicsOf(state.id()).isEmpty()) {
                        return fail(context, "kulesavasi.error.nothing_carried");
                    }
                    game.players().letGo(context.getSource().getPlayerOrException());
                    return 1;
                })))
                .then(literal("durdur").executes(run((context, game) -> {
                    PlayerState state = self(context, game);
                    if (state == null || game.match().phase() != Phase.BATTLE || game.match().paused()) {
                        return fail(context, "kulesavasi.error.phase");
                    }
                    return game.openVote(Vote.Kind.PAUSE, state.team(), "") == null ? fail(context, "kulesavasi.error.vote_open") : 1;
                })))
                .then(literal("devam").executes(run((context, game) -> resume(context, game, true)))
                        .then(literal("iptal").executes(run((context, game) -> resume(context, game, false)))))
                .then(literal("cekil").then(word("takim").suggests(TEAMS).executes(run(KuleCommand::forfeit))))
                .then(literal("ozet").executes(run((context, game) -> page(context, game, "ozet", true))))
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
                .then(backup())
                .then(literal("arsiv").executes(run((context, game) -> page(context, game, "arsiv", true)))
                        .then(literal("cik").executes(run((context, game) -> game.players().endTour(context.getSource().getPlayerOrException()) ? 1
                                : fail(context, "kulesavasi.error.museum.outside"))))
                        .then(literal("devam").requires(ORGANIZER).then(Commands.argument("kayit", StringArgumentType.string())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(GameService.get().backups().archived(), builder))
                                .executes(run((context, game) -> {
                                    String name = StringArgumentType.getString(context, "kayit");
                                    com.cayadev.kulesavasi.game.Snapshots.Index index = game.backups().findArchived(name);
                                    if (index == null) {
                                        return fail(context, "kulesavasi.error.archive.not_found");
                                    }
                                    if (index.state == null || index.state.isEmpty()) {
                                        return fail(context, "kulesavasi.error.archive.no_state");
                                    }
                                    return game.backups().resumeFromArchive(index) ? 1 : fail(context, "kulesavasi.backup.failed");
                                }))))
                        .then(literal("gez").then(Commands.argument("kayit", StringArgumentType.string())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(GameService.get().backups().archived(), builder))
                                .executes(run((context, game) -> tour(context, game, "")))
                                .then(Commands.argument("takim", StringArgumentType.word()).executes(run((context, game) -> tour(context, game, text(context, "takim"))))))))
                .then(literal("izle").executes(run((context, game) -> {
                            String problem = game.outsiders().ask(context.getSource().getPlayerOrException());
                            return problem.isEmpty() ? 1 : fail(context, problem);
                        }))
                        .then(literal("birak").executes(run((context, game) -> game.outsiders().leave(context.getSource().getPlayerOrException()) ? 1
                                : fail(context, "kulesavasi.error.watch.phase")))))
                .then(literal("kayit").executes(run((context, game) -> log(context, game))))
                .then(literal("sayfa").then(Commands.argument("ad", StringArgumentType.string())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(Pages.names(), builder))
                        .executes(run((context, game) -> page(context, game, text(context, "ad"), true)))
                        .then(literal("yenile").executes(run((context, game) -> page(context, game, text(context, "ad"), false))))))
                .then(literal("oy").then(literal("evet").executes(run((context, game) -> vote(context, game, true, 0)))
                                .then(number("no").executes(run((context, game) -> vote(context, game, true, IntegerArgumentType.getInteger(context, "no"))))))
                        .then(literal("hayir").executes(run((context, game) -> vote(context, game, false, 0)))
                                .then(number("no").executes(run((context, game) -> vote(context, game, false, IntegerArgumentType.getInteger(context, "no")))))))
                .then(literal("evet").executes(run((context, game) -> vote(context, game, true, 0)))
                        .then(number("no").executes(run((context, game) -> vote(context, game, true, IntegerArgumentType.getInteger(context, "no"))))))
                .then(literal("hayir").executes(run((context, game) -> vote(context, game, false, 0)))
                        .then(number("no").executes(run((context, game) -> vote(context, game, false, IntegerArgumentType.getInteger(context, "no"))))))
                .then(literal("puan").then(literal("iste").then(Commands.argument("miktar", IntegerArgumentType.integer(1, 10000))
                        .executes(run((context, game) -> askPoints(context, game, IntegerArgumentType.getInteger(context, "miktar")))))))
                .then(literal("sor")
                        .then(literal("izin").then(Commands.argument("esya", IdentifierArgument.id())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggestResource(BuiltInRegistries.ITEM.keySet(), builder))
                                .executes(run(KuleCommand::ask))))
                        .then(literal("yasakla").then(Commands.argument("esya", IdentifierArgument.id())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggestResource(BuiltInRegistries.ITEM.keySet(), builder))
                                .executes(run(KuleCommand::askBan))))
                        .then(literal("el")
                                .then(literal("izin").executes(run((context, game) -> askHand(context, game, false))))
                                .then(literal("yasakla").executes(run((context, game) -> askHand(context, game, true)))))
                        .then(literal("kaldir").requires(ORGANIZER).then(Commands.argument("esya", IdentifierArgument.id())
                                .executes(run(KuleCommand::removeVoted))))
                        .then(Commands.argument("esya", IdentifierArgument.id())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggestResource(BuiltInRegistries.ITEM.keySet(), builder))
                                .executes(run(KuleCommand::ask))))
                .then(literal("kontrol").executes(run(KuleCommand::control)))
                .then(bans())
                .then(com.cayadev.kulesavasi.trap.TrapCommand.build())
                .then(literal("atolye").executes(run((context, game) -> page(context, game, "atolye", true)))
                        .then(literal("raf").then(Commands.argument("raf", StringArgumentType.word()).executes(run((context, game) -> {
                            for (Good.Shelf shelf : Good.Shelf.values()) {
                                if (shelf.key().equals(text(context, "raf"))) {
                                    return shop(context, game, shelf);
                                }
                            }
                            return 0;
                        }))))
                        .then(literal("al").then(Commands.argument("urun", StringArgumentType.word())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(java.util.Arrays.stream(Good.values()).map(Good::key), builder))
                                .executes(run((context, game) -> {
                                    Good good = Good.parse(text(context, "urun"));
                                    boolean done = Shop.buy(game, context.getSource().getPlayerOrException(), good);
                                    shop(context, game, good == null ? Good.Shelf.AMMO : good.shelf());
                                    return done ? 1 : 0;
                                }))))
                        .then(literal("yol").then(Commands.argument("yol", StringArgumentType.word()).executes(run((context, game) -> {
                            boolean done = Shop.upgrade(game, context.getSource().getPlayerOrException(), com.cayadev.kulesavasi.core.shop.Path.parse(text(context, "yol")));
                            shop(context, game, Good.Shelf.AMMO);
                            return done ? 1 : 0;
                        })))))
                .then(literal("rol").then(Commands.argument("rol", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(List.of("rescuer", "engineer", "archer", "yok"), builder))
                        .executes(run((context, game) -> {
                            PlayerState state = self(context, game);
                            if (state == null || !game.match().chooseRole(state.id(), com.cayadev.kulesavasi.core.Role.parse(text(context, "rol")))) {
                                return fail(context, "kulesavasi.role.cannot");
                            }
                            return page(context, game, "roller", false);
                        }))))
                .then(literal("klon").executes(run((context, game) -> page(context, game, "klon", true)))
                        .then(number("no").then(Commands.argument("is", StringArgumentType.word())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(List.of("git", "dolas", "saldir", "don", "kontrol", "kaldir"), builder))
                                .executes(run((context, game) -> game.clones().order(context.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(context, "no"), text(context, "is")) ? 1
                                        : fail(context, "kulesavasi.clone.not_now"))))))
                .then(literal("harita").executes(run((context, game) -> game.clones().map().show(context.getSource().getPlayerOrException(), null) ? 1 : 0))
                        .then(Commands.argument("kat", IntegerArgumentType.integer(-64, 64)).executes(run((context, game) -> game.clones().map().show(context.getSource().getPlayerOrException(),
                                IntegerArgumentType.getInteger(context, "kat")) ? 1 : 0))))
                .then(literal("ateskes").executes(run((context, game) -> truce(context, game, null)))
                        .then(literal("uzat").executes(run((context, game) -> {
                            PlayerState state = self(context, game);
                            com.cayadev.kulesavasi.core.Truce truce = state == null ? null : game.match().truceOf(state.team());
                            return truce == null || game.openTruce(state.team(), truce.teams(), true) == null ? fail(context, "kulesavasi.truce.none") : 1;
                        })))
                        .then(literal("bitir").executes(run((context, game) -> {
                            PlayerState state = self(context, game);
                            if (state == null || !game.match().endTruce(state.team())) {
                                return fail(context, "kulesavasi.truce.none");
                            }
                            game.handleEvents(game.match());
                            return 1;
                        })))
                        .then(word("takim").suggests(TEAMS).executes(run((context, game) -> truce(context, game, text(context, "takim"))))))
                .then(literal("silah").then(Commands.argument("tur", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(List.of("rifle", "shotgun", "sniper"), builder))
                        .executes(run((context, game) -> {
                            com.cayadev.kulesavasi.core.gun.Gun gun = com.cayadev.kulesavasi.core.gun.Gun.parse(text(context, "tur"));
                            PlayerState state = self(context, game);
                            if (state == null || gun == null || !game.match().chooseGun(state.id(), gun)) {
                                return fail(context, "kulesavasi.gun.cannot_choose");
                            }
                            return page(context, game, "silahlar", false);
                        }))))
                .then(settings())
                .then(profiles()));
    }

    // --- Sayfalar, oylar, kayıt

    private static int page(CommandContext<CommandSourceStack> context, GameService game, String id, boolean open) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        PagePayload page = id.startsWith("yedek.") ? Pages.backup(game, player, id.substring(6), open)
                : id.startsWith("arsiv.") ? Pages.archived(game, player, id.substring(6), open) : Pages.build(game, player, id, open);
        if (page == null) {
            return fail(context, "kulesavasi.error.page");
        }
        ModPayloads.sendPage(player, page);
        return 1;
    }

    private static int tour(CommandContext<CommandSourceStack> context, GameService game, String team) throws CommandSyntaxException {
        String problem = game.museum().visit(context.getSource().getPlayerOrException(), text(context, "kayit"), team);
        return problem.isEmpty() ? 1 : fail(context, problem);
    }

    private static int vote(CommandContext<CommandSourceStack> context, GameService game, boolean yes, int number) throws CommandSyntaxException {
        PlayerState state = self(context, game);
        if (state == null) {
            return fail(context, "kulesavasi.reason.not_in_match");
        }
        Vote vote = null;
        for (Vote open : game.match().votes()) {
            if (open.asked().contains(state.team()) && (number == 0 || open.id() == number)) {
                vote = open;
            }
        }
        if (vote == null || !game.match().answerVote(vote.id(), state.team(), yes)) {
            return fail(context, "kulesavasi.error.vote");
        }
        game.tellTeam(game.match(), state.team(), Component.translatable(yes ? "kulesavasi.vote.said.yes" : "kulesavasi.vote.said.no", state.name()));
        game.handleEvents(game.match());
        return 1;
    }

    /** Yasak bir eşyayı rakiplere sorar. */
    private static int askPoints(CommandContext<CommandSourceStack> context, GameService game, int amount) throws CommandSyntaxException {
        Match match = game.match();
        ServerPlayer player = context.getSource().getPlayerOrException();
        PlayerState state = match == null ? null : match.player(player.getUUID());
        if (state == null || !match.phase().running()) {
            return fail(context, "kulesavasi.error.not_in_match");
        }
        if (!match.rules().shop) {
            return fail(context, "kulesavasi.error.shop_off");
        }
        Vote opened = game.openVote(Vote.Kind.POINTS, state.team(), String.valueOf(amount));
        if (opened == null) {
            return fail(context, "kulesavasi.error.vote_open");
        }
        if (opened.asked().isEmpty()) {
            context.getSource().sendSuccess(() -> Component.translatable("kulesavasi.points.auto_granted", amount).withStyle(ChatFormatting.GREEN), false);
        } else {
            context.getSource().sendSuccess(() -> Component.translatable("kulesavasi.points.requested", amount).withStyle(ChatFormatting.AQUA), false);
        }
        return 1;
    }

    private static int ask(CommandContext<CommandSourceStack> context, GameService game) throws CommandSyntaxException {
        PlayerState state = self(context, game);
        String item = IdentifierArgument.getId(context, "esya").toString();
        if (state == null || !game.match().phase().running()) {
            return fail(context, "kulesavasi.error.phase");
        }
        if (!BuiltInRegistries.ITEM.containsKey(IdentifierArgument.getId(context, "esya")) || !Bans.banned(game.match(), item)) {
            return fail(context, "kulesavasi.error.not_banned");
        }
        return game.openVote(Vote.Kind.ITEM, state.team(), item) == null ? fail(context, "kulesavasi.error.vote_open") : 1;
    }

    /** Serbest bir eşyayı oylamayla yasaklamayı önerir (#29). */
    private static int askBan(CommandContext<CommandSourceStack> context, GameService game) throws CommandSyntaxException {
        PlayerState state = self(context, game);
        net.minecraft.resources.Identifier id = IdentifierArgument.getId(context, "esya");
        String item = id.toString();
        if (state == null || !game.match().phase().running()) {
            return fail(context, "kulesavasi.error.phase");
        }
        if (!BuiltInRegistries.ITEM.containsKey(id) || Bans.banned(game.match(), item)) {
            return fail(context, "kulesavasi.error.already_banned");
        }
        return game.openVote(Vote.Kind.BAN_ITEM, state.team(), item) == null ? fail(context, "kulesavasi.error.vote_open") : 1;
    }

    /** Eldeki eşya için oylamayla izin veya yasak önerir (#29). */
    private static int askHand(CommandContext<CommandSourceStack> context, GameService game, boolean ban) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        PlayerState state = self(context, game);
        if (state == null || !game.match().phase().running()) {
            return fail(context, "kulesavasi.error.phase");
        }
        if (player.getMainHandItem().isEmpty()) {
            return fail(context, "kulesavasi.error.empty_hand");
        }
        String item = Bans.name(player.getMainHandItem().getItem());
        if (ban) {
            if (Bans.banned(game.match(), item)) {
                return fail(context, "kulesavasi.error.already_banned");
            }
            return game.openVote(Vote.Kind.BAN_ITEM, state.team(), item) == null ? fail(context, "kulesavasi.error.vote_open") : 1;
        }
        if (!Bans.banned(game.match(), item)) {
            return fail(context, "kulesavasi.error.not_banned");
        }
        return game.openVote(Vote.Kind.ITEM, state.team(), item) == null ? fail(context, "kulesavasi.error.vote_open") : 1;
    }

    /** Kurucu: sorarak izin verilen veya yasaklanan bir eşyayı listeden kaldırır (#29). */
    private static int removeVoted(CommandContext<CommandSourceStack> context, GameService game) throws CommandSyntaxException {
        if (game.match() == null) {
            return fail(context, "kulesavasi.error.no_arena");
        }
        String item = IdentifierArgument.getId(context, "esya").toString();
        if (!game.match().removeVotedItem(item)) {
            return fail(context, "kulesavasi.error.not_in_list");
        }
        game.markDirty();
        game.broadcast(Component.translatable("kulesavasi.vote.item_removed", GameService.itemName(item)).withStyle(ChatFormatting.YELLOW));
        return 1;
    }

    private static int control(CommandContext<CommandSourceStack> context, GameService game) throws CommandSyntaxException {
        PlayerState state = self(context, game);
        if (state == null || game.match().phase() != Phase.BUILD) {
            return fail(context, "kulesavasi.error.phase");
        }
        List<Scan.Finding> found = Scan.team(game.arena(), game.match(), state.team());
        return ok(context, found.isEmpty() ? Component.translatable("kulesavasi.scan.clean").withStyle(ChatFormatting.GREEN) : GameService.scanMessage(found));
    }

    private static int log(CommandContext<CommandSourceStack> context, GameService game) {
        if (game.match() == null) {
            return fail(context, "kulesavasi.error.no_match");
        }
        ServerPlayer player = context.getSource().getPlayer();
        if (player != null) {
            ModPayloads.sendPage(player, Pages.build(game, player, "kayit", true));
            return 1;
        }
        return ok(context, Component.literal(String.valueOf(game.log().entries().size())));
    }

    // --- Yedek

    private static LiteralArgumentBuilder<CommandSourceStack> backup() {
        return literal("yedek").requires(ORGANIZER)
                .then(literal("al").executes(run(KuleCommand::take)))
                .then(literal("liste").executes(run((context, game) -> {
                    MutableComponent message = Component.translatable("kulesavasi.backup.list");
                    game.backupsOfMatch().forEach(index -> message.append("\n" + index.name + " ").append(Pages.describe(index)));
                    return ok(context, message);
                })))
                .then(literal("yukle").then(word("ad").suggests((context, builder) ->
                                SharedSuggestionProvider.suggest(GameService.get().backupsOfMatch().stream().map(index -> StringArgumentType.escapeIfRequired(index.name)), builder))
                        .executes(run((context, game) -> restore(context, game, null)))
                        .then(word("takim").suggests(TEAMS).executes(run((context, game) -> {
                            Team team = game.state().roster().find(text(context, "takim"));
                            return team == null || game.match() == null || game.match().team(team.color()) == null ? fail(context, "kulesavasi.error.no_team")
                                    : restore(context, game, team.color());
                        })))))
                .then(literal("dosya").executes(run((context, game) -> {
                    try {
                        return ok(context, Component.translatable("kulesavasi.backup.files", Backup.take(game.server()).getFileName().toString()));
                    } catch (IOException e) {
                        KuleSavasi.LOGGER.error("Dosya kopyası alınamadı", e);
                        return fail(context, "kulesavasi.backup.failed");
                    }
                })));
    }

    private static int take(CommandContext<CommandSourceStack> context, GameService game) {
        if (game.match() == null || game.match().phase() == Phase.LOBBY || game.backups().busy()) {
            return fail(context, "kulesavasi.error.phase");
        }
        CommandSourceStack source = context.getSource();
        String[] name = new String[1];
        name[0] = game.backups().take("elle", done -> {
            if (done) {
                source.sendSuccess(() -> Component.translatable("kulesavasi.backup.done", name[0]), false);
            } else {
                source.sendFailure(Component.translatable("kulesavasi.backup.failed"));
            }
        });
        return 1;
    }

    /** Yedeğe dönmek bütün takımların onayını ister. */
    private static int restore(CommandContext<CommandSourceStack> context, GameService game, TeamColor scope) {
        String name = text(context, "ad");
        if (game.match() == null || game.backups().busy() || game.backupsOfMatch().stream().noneMatch(index -> index.name.equals(name))) {
            return fail(context, "kulesavasi.error.backup");
        }
        ServerPlayer player = context.getSource().getPlayer();
        PlayerState state = player == null ? null : game.match().player(player.getUUID());
        String payload = name + (scope == null ? "" : "|" + scope.name());
        return game.openVote(Vote.Kind.RESTORE, state == null ? null : state.team(), payload) == null ? fail(context, "kulesavasi.error.vote_open") : 1;
    }

    // --- Yasaklar ve ayarlar

    private static LiteralArgumentBuilder<CommandSourceStack> bans() {
        LiteralArgumentBuilder<CommandSourceStack> root = literal("yasak").executes(run((context, game) -> page(context, game, "kurallar", true)));
        for (BanGroup group : BanGroup.values()) {
            root.then(literal(group.key()).requires(ORGANIZER)
                    .then(literal("ac").executes(run((context, game) -> ban(context, game, group, false))))
                    .then(literal("kapat").executes(run((context, game) -> ban(context, game, group, true)))));
        }
        return root.then(literal("esya").requires(ORGANIZER).then(Commands.argument("esya", IdentifierArgument.id())
                .suggests((context, builder) -> SharedSuggestionProvider.suggestResource(BuiltInRegistries.ITEM.keySet(), builder))
                .then(literal("ac").executes(run((context, game) -> banItem(context, game, false))))
                .then(literal("kapat").executes(run((context, game) -> banItem(context, game, true))))
                .then(literal("grup").executes(run((context, game) -> banItem(context, game, null))))));
    }

    private static int ban(CommandContext<CommandSourceStack> context, GameService game, BanGroup group, boolean banned) {
        if (game.rulesLocked()) {
            return fail(context, "kulesavasi.error.locked");
        }
        game.state().bans().set(group, banned);
        game.save();
        game.broadcast(Component.translatable("kulesavasi.ban.changed", Component.translatable("kulesavasi.ban." + group.key()),
                Component.translatable(banned ? "kulesavasi.ban.on" : "kulesavasi.ban.off")));
        return 1;
    }

    private static int banItem(CommandContext<CommandSourceStack> context, GameService game, Boolean banned) {
        if (game.rulesLocked()) {
            return fail(context, "kulesavasi.error.locked");
        }
        String item = IdentifierArgument.getId(context, "esya").toString();
        game.state().bans().set(item, banned);
        game.save();
        game.broadcast(Component.translatable("kulesavasi.ban.changed", GameService.itemName(item),
                Component.translatable(game.state().bans().banned(item) ? "kulesavasi.ban.on" : "kulesavasi.ban.off")));
        return 1;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> settings() {
        return literal("ayar").requires(ORGANIZER).then(word("ad").suggests((context, builder) -> SharedSuggestionProvider.suggest(KuleConfig.settings().keySet(), builder))
                .executes(run((context, game) -> {
                    String name = text(context, "ad");
                    var setting = KuleConfig.settings().get(name);
                    if (setting == null) {
                        return fail(context, "kulesavasi.error.setting");
                    }
                    int[] range = KuleConfig.range(name);
                    return ok(context, range == null ? Component.translatable("kulesavasi.setting", name, String.valueOf(setting.get()), String.valueOf(setting.getDefault()))
                            : Component.translatable("kulesavasi.setting.number", name, String.valueOf(setting.get()), String.valueOf(setting.getDefault()), range[0], range[1]));
                }))
                .then(word("deger").executes(run((context, game) -> {
                    String name = text(context, "ad");
                    if (game.rulesLocked()) {
                        return fail(context, "kulesavasi.error.locked");
                    }
                    if (!KuleConfig.settings().containsKey(name) || !KuleConfig.change(name, text(context, "deger"))) {
                        int[] range = KuleConfig.range(name);
                        if (range != null) {
                            context.getSource().sendFailure(Component.translatable("kulesavasi.error.setting_range", name, range[0], range[1]));
                            return 0;
                        }
                        return fail(context, "kulesavasi.error.setting");
                    }
                    game.broadcast(Component.translatable("kulesavasi.setting.changed", name, text(context, "deger")));
                    return 1;
                }))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> profiles() {
        SuggestionProvider<CommandSourceStack> names = (context, builder) ->
                SharedSuggestionProvider.suggest(GameService.get().state().profiles().keySet().stream().map(StringArgumentType::escapeIfRequired), builder);
        return literal("profil").requires(ORGANIZER)
                .then(literal("kaydet").then(word("ad").executes(run((context, game) -> {
                    game.state().profiles().put(text(context, "ad"), game.state().bans().copy());
                    game.save();
                    return ok(context, Component.translatable("kulesavasi.profile.saved", text(context, "ad")));
                }))))
                .then(literal("yukle").then(word("ad").suggests(names).executes(run((context, game) -> {
                    BanList profile = game.state().profiles().get(text(context, "ad"));
                    if (profile == null) {
                        return fail(context, "kulesavasi.error.profile");
                    }
                    if (game.rulesLocked()) {
                        return fail(context, "kulesavasi.error.locked");
                    }
                    game.state().setBans(profile.copy());
                    game.save();
                    game.broadcast(Component.translatable("kulesavasi.profile.loaded", text(context, "ad")));
                    return 1;
                }))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, Integer> number(String name) {
        return Commands.argument(name, IntegerArgumentType.integer(1));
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
                        .then(Commands.argument("oyuncu", EntityArgument.players()).requires(ORGANIZER)
                                .executes(run((context, game) -> {
                                    int done = 0;
                                    for (ServerPlayer player : EntityArgument.getPlayers(context, "oyuncu")) {
                                        done += join(context, game, player) > 0 ? 1 : 0;
                                    }
                                    return done;
                                })))))
                .then(literal("ayril")
                        .executes(run((context, game) -> leave(context, game, context.getSource().getPlayerOrException())))
                        .then(Commands.argument("oyuncu", StringArgumentType.greedyString()).requires(ORGANIZER).suggests(MEMBERS)
                                .executes(run(KuleCommand::leaveNamed))))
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

    /** Yapım sürerken (parçalı yapım) takıma sonradan katılınabilir. */
    private static boolean joinOpen(GameService game) {
        return !locked(game) || game.match().phase() == Phase.BUILD;
    }

    private static int join(CommandContext<CommandSourceStack> context, GameService game, ServerPlayer player) {
        Team team = game.state().roster().find(text(context, "takim"));
        if (team == null) {
            return fail(context, "kulesavasi.error.no_team");
        }
        if (!joinOpen(game)) {
            return fail(context, "kulesavasi.error.teams_locked");
        }
        Match match = game.match();
        boolean building = match != null && match.phase() == Phase.BUILD;
        if (building && match.team(team.color()) == null) {
            return fail(context, "kulesavasi.error.team_not_in_match");
        }
        PlayerState current = building ? match.player(player.getUUID()) : null;
        if (current != null && current.team() == team.color()) {
            return fail(context, "kulesavasi.error.already_in_team");
        }
        game.state().roster().join(player.getUUID(), player.getScoreboardName(), team);
        if (building) {
            if (current != null) {
                match.removePlayer(player.getUUID());
            }
            game.players().add(player, team.color());
        }
        game.save();
        game.broadcast(Component.translatable("kulesavasi.team.joined", player.getDisplayName(), GameService.teamName(team)));
        return 1;
    }

    /**
     * Kurucu bir üyeyi takımdan çıkarır. Ad ya da UUID ile çevrimdışı üyeler de çıkarılır;
     * seçici (@a gibi) verilirse bulunan çevrimiçi oyuncular çıkarılır.
     */
    private static int leaveNamed(CommandContext<CommandSourceStack> context, GameService game) throws CommandSyntaxException {
        String text = text(context, "oyuncu").strip();
        if (text.startsWith("@")) {
            com.mojang.brigadier.StringReader reader = new com.mojang.brigadier.StringReader(text);
            net.minecraft.commands.arguments.selector.EntitySelector selector = EntityArgument.players().parse(reader, context.getSource());
            if (reader.canRead()) {
                throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherUnknownArgument().createWithContext(reader);
            }
            int done = 0;
            for (ServerPlayer player : selector.findPlayers(context.getSource())) {
                done += leave(context, game, player) > 0 ? 1 : 0;
            }
            return done;
        }
        ServerPlayer online = game.server().getPlayerList().getPlayerByName(text);
        if (online != null) {
            return leave(context, game, online);
        }
        UUID id = game.state().roster().memberId(text);
        if (id == null) {
            return fail(context, "kulesavasi.error.no_member");
        }
        online = game.server().getPlayerList().getPlayer(id);
        if (online != null) {
            return leave(context, game, online);
        }
        if (locked(game)) {
            return fail(context, "kulesavasi.error.teams_locked");
        }
        String name = null;
        for (Team team : game.state().roster().teams()) {
            if (team.members().containsKey(id)) {
                name = team.members().get(id);
            }
        }
        Team team = game.state().roster().leave(id);
        if (team == null) {
            return fail(context, "kulesavasi.error.not_in_team");
        }
        game.save();
        game.broadcast(Component.translatable("kulesavasi.team.left", Component.literal(name), GameService.teamName(team)));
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
        RequiredArgumentBuilder<CommandSourceStack, Integer> count = Commands.argument("takim_sayisi", IntegerArgumentType.integer(2, 8));
        count.executes(run((context, game) -> create(context, game, settings(context))));
        count.then(literal("kucuk").executes(run((context, game) -> create(context, game, settings(context).sized(0)))));
        count.then(literal("orta").executes(run((context, game) -> create(context, game, settings(context).sized(1)))));
        count.then(literal("buyuk").executes(run((context, game) -> create(context, game, settings(context).sized(2)))));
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

    /** Yerdeyken beklemeyi bırakmak veya hapis tuzağından hak harcayıp çıkmak. */
    private static int giveUp(CommandContext<CommandSourceStack> context, GameService game) throws CommandSyntaxException {
        PlayerState state = self(context, game);
        boolean done = state != null && (game.match().giveUp(state.id()) || game.field().stuck(game.match(), state) && game.match().leavePrison(state.id()));
        if (!done) {
            return fail(context, "kulesavasi.error.give_up");
        }
        game.handleEvents(game.match());
        return 1;
    }

    private static int resume(CommandContext<CommandSourceStack> context, GameService game, boolean ready) throws CommandSyntaxException {
        PlayerState state = self(context, game);
        if (state == null || !game.match().setResumeReady(state.team(), ready)) {
            return fail(context, "kulesavasi.error.phase");
        }
        game.broadcast(Component.translatable(ready ? "kulesavasi.resume.ready" : "kulesavasi.resume.not_ready", GameService.teamName(game.match().team(state.team()))));
        return 1;
    }

    private static int forfeit(CommandContext<CommandSourceStack> context, GameService game) throws CommandSyntaxException {
        PlayerState state = self(context, game);
        Team team = game.state().roster().find(text(context, "takim"));
        if (state == null || team == null || game.match().team(team.color()) == null || team.color() == state.team()
                || game.match().members(team.color()).stream().anyMatch(PlayerState::online) || game.match().team(team.color()).eliminated()) {
            return fail(context, "kulesavasi.error.forfeit");
        }
        return game.openVote(Vote.Kind.FORFEIT, state.team(), team.color().name()) == null ? fail(context, "kulesavasi.error.vote_open") : 1;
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
                .then(literal("cikar").then(Commands.argument("oyuncu", StringArgumentType.greedyString()).suggests(MEMBERS).executes(run((context, game) -> {
                    String text = text(context, "oyuncu").strip();
                    UUID id;
                    Component shown;
                    ServerPlayer player = null;
                    if (text.startsWith("@")) {
                        com.mojang.brigadier.StringReader reader = new com.mojang.brigadier.StringReader(text);
                        net.minecraft.commands.arguments.selector.EntitySelector selector = EntityArgument.player().parse(reader, context.getSource());
                        if (reader.canRead()) {
                            throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherUnknownArgument().createWithContext(reader);
                        }
                        player = selector.findSinglePlayer(context.getSource());
                    } else {
                        player = game.server().getPlayerList().getPlayerByName(text);
                    }
                    Match match = game.match();
                    if (player != null) {
                        id = player.getUUID();
                        shown = player.getDisplayName();
                    } else {
                        id = match == null ? null : match.players().stream().filter(member -> member.name().equalsIgnoreCase(text)
                                || member.id().toString().equalsIgnoreCase(text)).map(PlayerState::id).findFirst().orElse(null);
                        if (id == null) {
                            id = game.state().roster().memberId(text);
                        }
                        if (id == null) {
                            return fail(context, "kulesavasi.error.no_member");
                        }
                        player = game.server().getPlayerList().getPlayer(id);
                        PlayerState member = match == null ? null : match.player(id);
                        shown = Component.literal(member != null ? member.name() : text);
                    }
                    if (match == null || !match.removePlayer(id)) {
                        return fail(context, "kulesavasi.error.phase");
                    }
                    game.state().roster().leave(id);
                    if (player != null) {
                        game.players().sync(player);
                    }
                    game.save();
                    return ok(context, Component.translatable("kulesavasi.player.removed", shown));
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

    private static int shop(CommandContext<CommandSourceStack> context, GameService game, Good.Shelf shelf) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        com.cayadev.kulesavasi.net.PagePayload page = Shop.page(game, player, shelf, true);
        if (page == null) {
            return fail(context, "kulesavasi.error.phase");
        }
        com.cayadev.kulesavasi.net.ModPayloads.sendPage(player, page);
        return 1;
    }

    /** Takım yazılmazsa sahadaki bütün takımlara sorulur. */
    private static int truce(CommandContext<CommandSourceStack> context, GameService game, String name) throws CommandSyntaxException {
        PlayerState state = self(context, game);
        if (state == null || !state.alive()) {
            return fail(context, "kulesavasi.error.phase");
        }
        List<com.cayadev.kulesavasi.core.TeamColor> sides = new java.util.ArrayList<>();
        for (com.cayadev.kulesavasi.core.TeamState team : game.match().teams()) {
            if (!team.eliminated() && team.color() != state.team() && (name == null || team.name().equalsIgnoreCase(name) || team.color().key().equals(name))) {
                sides.add(team.color());
            }
        }
        List<com.cayadev.kulesavasi.core.TeamColor> all = new java.util.ArrayList<>(sides);
        all.add(state.team());
        if (sides.isEmpty() || !game.match().mayTruce(all)) {
            return fail(context, "kulesavasi.truce.cannot");
        }
        return game.openTruce(state.team(), sides, false) == null ? fail(context, "kulesavasi.error.vote_open") : 1;
    }
}
