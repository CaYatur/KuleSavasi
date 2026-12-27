package com.cayadev.kulesavasi.trap;

import static net.minecraft.commands.Commands.literal;

import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.trap.Part;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.net.ModPayloads;
import com.cayadev.kulesavasi.net.PagePayload;
import com.cayadev.kulesavasi.rules.Context;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Arrays;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** /kule tuzak: seçili çekirdeği ayarlar. Menüdeki düğmeler bunları çalıştırır. */
public final class TrapCommand {
    private interface Action {
        PagePayload run(GameService game, ServerPlayer player, TrapCoreBlockEntity core) throws CommandSyntaxException;
    }

    private TrapCommand() {
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> slot() {
        return Commands.argument("yuva", StringArgumentType.word()).suggests((context, builder) -> SharedSuggestionProvider.suggest(TrapPages.SLOTS, builder));
    }

    private static String slot(CommandContext<CommandSourceStack> context) {
        return StringArgumentType.getString(context, "yuva");
    }

    public static LiteralArgumentBuilder<CommandSourceStack> build() {
        return literal("tuzak")
                .executes(context -> page(context, TrapPages.list(GameService.get(), context.getSource().getPlayerOrException(), true)))
                .then(literal("ac").then(Commands.argument("yer", BlockPosArgument.blockPos()).executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    GameService.get().traps().select(player, BlockPosArgument.getBlockPos(context, "yer"));
                    return page(context, TrapPages.core(GameService.get(), player, true));
                })))
                .then(literal("sec").then(slot()
                        .executes(context -> page(context, TrapPages.choose(GameService.get(), context.getSource().getPlayerOrException(), slot(context), TrapPages.kindOf(slot(context)))))
                        .then(Commands.argument("tur", StringArgumentType.word()).executes(context -> {
                            Part.Kind kind = Arrays.stream(Part.Kind.values()).filter(each -> each.effect() && each.key().equals(StringArgumentType.getString(context, "tur"))).findFirst().orElse(Part.Kind.MOVE);
                            return page(context, TrapPages.choose(GameService.get(), context.getSource().getPlayerOrException(), slot(context), kind));
                        }))))
                .then(literal("tak").then(slot().then(Commands.argument("parca", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(Arrays.stream(Part.values()).map(Part::key), builder))
                        .executes(context -> edit(context, (game, player, core) -> put(game, player, core, slot(context), StringArgumentType.getString(context, "parca")))))))
                .then(literal("artir").then(slot().executes(context -> edit(context, (game, player, core) -> adjust(game, player, core, slot(context), 1)))))
                .then(literal("azalt").then(slot().executes(context -> edit(context, (game, player, core) -> adjust(game, player, core, slot(context), -1)))))
                .then(literal("yon").executes(context -> edit(context, (game, player, core) -> {
                    core.direction = player.getDirection();
                    Context.asSystem(() -> game.traps().shape(core));
                    return TrapPages.core(game, player, true);
                })))
                .then(literal("bosalt").executes(context -> edit(context, (game, player, core) -> {
                    TrapPages.SLOTS.forEach(slot -> TrapPages.set(core, slot, null, 0));
                    core.node.wires.clear();
                    core.target = null;
                    core.point = null;
                    Context.asSystem(() -> game.traps().shape(core));
                    return TrapPages.core(game, player, true);
                })))
                .then(literal("dene").executes(context -> edit(context, (game, player, core) -> {
                    if (!game.traps().trial().start(player, core)) {
                        player.sendOverlayMessage(TrapPages.text("test.busy"));
                    }
                    return null;
                })))
                .then(literal("adlandir").executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    GameService game = GameService.get();
                    TrapCoreBlockEntity core = Traps.viewable(player, game.traps().selection(player));
                    if (core == null) {
                        context.getSource().sendFailure(TrapPages.text("error.view"));
                        return 0;
                    }
                    ModPayloads.sendTrapRename(player, core.customName == null ? "" : core.customName);
                    return 1;
                }))
                .then(literal("isim").then(Commands.argument("ad", StringArgumentType.greedyString()).executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    GameService game = GameService.get();
                    TrapCoreBlockEntity core = Traps.viewable(player, game.traps().selection(player));
                    if (core == null) {
                        context.getSource().sendFailure(TrapPages.text("error.view"));
                        return 0;
                    }
                    String raw = StringArgumentType.getString(context, "ad");
                    core.customName = com.cayadev.kulesavasi.core.trap.TrapName.clears(raw) ? null
                            : com.cayadev.kulesavasi.core.trap.TrapName.clean(com.cayadev.kulesavasi.core.trap.TrapName.unquote(raw));
                    core.setChanged();
                    player.sendOverlayMessage(core.customName == null ? TrapPages.text("renamed.cleared") : TrapPages.text("renamed", core.customName));
                    PagePayload page = TrapPages.core(game, player, true);
                    if (page != null) {
                        ModPayloads.sendPage(player, page);
                    }
                    return 1;
                })))
                .then(literal("yenile").executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    GameService game = GameService.get();
                    Match match = game.match();
                    PlayerState state = match == null ? null : match.player(player.getUUID());
                    if (state == null || match.phase() != Phase.BUILD) {
                        context.getSource().sendFailure(Component.translatable("kulesavasi.error.phase"));
                        return 0;
                    }
                    int count = TrapPlan.renew(game, match, state.team());
                    game.tellTeam(match, state.team(), TrapPages.text("renewed", state.name(), count));
                    return page(context, TrapPages.list(game, player, false));
                }));
    }

    private static int page(CommandContext<CommandSourceStack> context, PagePayload page) throws CommandSyntaxException {
        if (page == null) {
            context.getSource().sendFailure(TrapPages.text("error"));
            return 0;
        }
        ModPayloads.sendPage(context.getSource().getPlayerOrException(), page);
        return 1;
    }

    private static int edit(CommandContext<CommandSourceStack> context, Action action) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        GameService game = GameService.get();
        TrapCoreBlockEntity core = Traps.editable(player, game.traps().selection(player));
        if (core == null) {
            context.getSource().sendFailure(TrapPages.text("error"));
            return 0;
        }
        PagePayload page = action.run(game, player, core);
        if (page != null) {
            ModPayloads.sendPage(player, page);
        }
        return 1;
    }

    private static PagePayload put(GameService game, ServerPlayer player, TrapCoreBlockEntity core, String slot, String key) {
        Part part = Part.parse(key);
        boolean fits = part != null && (slot.startsWith("etki") ? part.kind().effect() : part.kind() == TrapPages.kindOf(slot));
        if (TrapPages.SLOTS.contains(slot) && (fits || key.equals("yok"))) {
            TrapPages.set(core, slot, part, part == null ? 0 : part.start());
            if (slot.equals("kaplama")) {
                Context.asSystem(() -> game.traps().shape(core));
                if (part != null && core.cover == null) {
                    player.sendOverlayMessage(TrapPages.text("door.room"));
                }
            }
        }
        return TrapPages.core(game, player, true);
    }

    private static PagePayload adjust(GameService game, ServerPlayer player, TrapCoreBlockEntity core, String slot, int by) {
        Part part = TrapPages.SLOTS.contains(slot) ? TrapPages.part(core, slot) : null;
        if (part != null && part.adjustable()) {
            TrapPages.set(core, slot, part, part.clamp(TrapPages.value(core, slot) + by));
        }
        return TrapPages.core(game, player, true);
    }
}
