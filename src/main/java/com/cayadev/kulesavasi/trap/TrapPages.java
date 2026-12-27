package com.cayadev.kulesavasi.trap;

import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.trap.Part;
import com.cayadev.kulesavasi.core.trap.TrapStatus;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.net.PagePayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

/** Çekirdek menüsü: yuvalar, parça listeleri, takımın bütün tuzakları. Seçili çekirdek sunucuda tutulur. */
public final class TrapPages {
    /** Menüdeki yuva adları: tetik, etki 1-3, bağ 1-3, kaplama. */
    public static final List<String> SLOTS = List.of("tetik", "etki1", "etki2", "etki3", "bag1", "bag2", "bag3", "kaplama");

    private TrapPages() {
    }

    static MutableComponent text(String key, Object... args) {
        return Component.translatable("kulesavasi.trap." + key, args);
    }

    static MutableComponent name(Part part) {
        return Component.translatable("kulesavasi.part." + part.key());
    }

    private static MutableComponent amount(Part part, int value) {
        Object shown = part.unit() == Part.Unit.HALF_SECONDS ? value / 2.0 : value;
        return Component.translatable("kulesavasi.unit." + part.unit().key(), shown);
    }

    static Part part(TrapCoreBlockEntity core, String slot) {
        return switch (slot) {
            case "tetik" -> core.node.trigger;
            case "kaplama" -> core.cover;
            default -> slot.startsWith("etki") ? core.node.effects[index(slot)] : core.node.links[index(slot)];
        };
    }

    static int value(TrapCoreBlockEntity core, String slot) {
        return switch (slot) {
            case "tetik" -> core.node.triggerValue;
            case "kaplama" -> 0;
            default -> slot.startsWith("etki") ? core.node.effectValues[index(slot)] : core.node.linkValues[index(slot)];
        };
    }

    private static int index(String slot) {
        return slot.charAt(slot.length() - 1) - '1';
    }

    /** Yuvaya parça takar; null boşaltır. */
    public static void set(TrapCoreBlockEntity core, String slot, Part part, int value) {
        switch (slot) {
            case "tetik" -> {
                core.node.trigger = part;
                core.node.triggerValue = value;
            }
            case "kaplama" -> core.cover = part;
            default -> {
                Part[] parts = slot.startsWith("etki") ? core.node.effects : core.node.links;
                int[] values = slot.startsWith("etki") ? core.node.effectValues : core.node.linkValues;
                parts[index(slot)] = part;
                values[index(slot)] = value;
            }
        }
        core.setChanged();
    }

    private static PagePayload.Entry button(Component label, String command, String icon, Component hint, boolean enabled, boolean closes) {
        return new PagePayload.Entry(label, command, icon, hint, enabled, closes);
    }

    static boolean usesExplosive(TrapCoreBlockEntity core) {
        for (Part part : core.node.effects) {
            if (part == Part.CHARGE) {
                return true;
            }
        }
        return false;
    }

    static TrapStatus.State state(GameService game, TrapCoreBlockEntity core) {
        Match match = game.match();
        TeamColor team = game.traps().teamOf(core);
        boolean powered = team == null || Traps.powered(match, team);
        return TrapStatus.of(powered, core.node.charges, core.node.cooldown, usesExplosive(core), core.chargeCount);
    }

    private static ChatFormatting color(TrapStatus.State state) {
        return switch (state) {
            case READY -> ChatFormatting.GREEN;
            case COOLDOWN -> ChatFormatting.YELLOW;
            case EMPTY, NO_EXPLOSIVE, GENERATOR_OFF -> ChatFormatting.RED;
        };
    }

    /** Durum rozeti: Hazır, Bekliyor: Xs, Dolum bitti, Patlayıcı yok, Jeneratör kapalı. */
    static MutableComponent badge(GameService game, TrapCoreBlockEntity core) {
        TrapStatus.State state = state(game, core);
        MutableComponent label = state == TrapStatus.State.COOLDOWN
                ? text("status.cooldown", TrapStatus.seconds(core.node.cooldown))
                : text("status." + state.key());
        return label.withStyle(color(state));
    }

    static Component charges(GameService game, TrapCoreBlockEntity core) {
        if (TrapStatus.unlimited(core.node.charges)) {
            return text("status.unlimited");
        }
        int max = Math.max(core.node.charges, game.match().rules().trapCharges);
        return Component.literal(core.node.charges + "/" + max);
    }

    /** Tek satırlık canlı durum: rozet, dolum, varsa patlayıcı. */
    static MutableComponent statusLine(GameService game, TrapCoreBlockEntity core) {
        MutableComponent line = badge(game, core).append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY))
                .append(text("status.charges", charges(game, core)).withStyle(ChatFormatting.GRAY));
        if (usesExplosive(core)) {
            line.append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY))
                    .append(text("status.explosive", core.chargeCount).withStyle(core.chargeCount > 0 ? ChatFormatting.GRAY : ChatFormatting.RED));
        }
        return line;
    }

    /** Seçili çekirdeğin sayfası. Savaşta da açılır ama yalnız okunur; ayar yalnız yapımda değişir. */
    public static PagePayload core(GameService game, ServerPlayer player, boolean open) {
        TrapCoreBlockEntity core = Traps.viewable(player, game.traps().selection(player));
        if (core == null) {
            return null;
        }
        boolean editable = Traps.editable(player, core.getBlockPos()) != null;
        List<Component> text = new ArrayList<>();
        if (core.customName != null && !core.customName.isEmpty()) {
            text.add(text("named", core.customName, Traps.summary(core)).withStyle(ChatFormatting.AQUA));
        }
        text.add(statusLine(game, core));
        if (!editable) {
            text.add(text("readonly").withStyle(ChatFormatting.GRAY));
        }
        text.add(text("where", core.getBlockPos().toShortString(), core.direction.getSerializedName().toUpperCase(java.util.Locale.ROOT)));
        warnings(game, core, text);
        for (long wire : core.node.wires) {
            BlockPos to = BlockPos.of(wire);
            TrapCoreBlockEntity other = Traps.core(to);
            text.add(text("wire", to.toShortString(), other == null ? Component.literal("?") : Traps.name(other)));
        }
        List<PagePayload.Entry> buttons = new ArrayList<>();
        for (String slot : SLOTS) {
            Part part = part(core, slot);
            MutableComponent label = text("slot." + slot).append(": ").append(part == null ? text("empty").withStyle(ChatFormatting.GRAY) : name(part));
            if (part != null && part.adjustable()) {
                label.append(" ").append(amount(part, value(core, slot)));
            }
            buttons.add(button(label, "tuzak sec " + slot, part == null ? "" : part.icon(), part == null ? Component.empty() : Component.translatable("kulesavasi.part." + part.key() + ".hint"),
                    editable, false));
            boolean adjustable = editable && part != null && part.adjustable();
            buttons.add(button(Component.literal("-"), "tuzak azalt " + slot, "", Component.empty(), adjustable, false));
            buttons.add(button(Component.literal("+"), "tuzak artir " + slot, "", Component.empty(), adjustable, false));
        }
        buttons.add(button(text("test").withStyle(ChatFormatting.GREEN), "tuzak dene", "minecraft:armor_stand", text("test.hint"), editable, true));
        buttons.add(button(text("turn"), "tuzak yon", "minecraft:compass", text("turn.hint"), editable, false));
        buttons.add(button(text("clear").withStyle(ChatFormatting.RED), "tuzak bosalt", "", text("clear.hint"), editable, false));
        buttons.add(button(text("rename"), "tuzak adlandir", "minecraft:name_tag", text("rename.hint"), true, false));
        buttons.add(button(text("list"), "sayfa tuzaklar", "", Component.empty(), true, false));
        Component title = core.customName != null && !core.customName.isEmpty() ? Component.literal(core.customName) : text("title");
        return new PagePayload("tuzak", title, text, buttons, 3, open);
    }

    private static void warnings(GameService game, TrapCoreBlockEntity core, List<Component> text) {
        if (core.node.trigger != null && core.node.trigger.needsTarget() && core.target == null) {
            text.add(text("warn.target").withStyle(ChatFormatting.RED));
        }
        if (core.node.trigger == null && !core.node.has(Part.REDSTONE_IN)) {
            text.add(text("warn.trigger").withStyle(ChatFormatting.YELLOW));
        }
        for (Part part : core.node.effects) {
            boolean point = part == Part.WALL_CLOSE || part == Part.ONE_WAY || part == Part.CEILING || part == Part.GHOST || part == Part.FAKE_EXIT;
            if (point && core.point == null) {
                text.add(text("warn.point", name(part)).withStyle(ChatFormatting.RED));
            }
            if (part == Part.CHARGE) {
                text.add(core.chargeCount == 0 ? text("warn.charge").withStyle(ChatFormatting.RED) : text("charge", GameService.itemName(core.charge), core.chargeCount));
            }
        }
        if (core.target != null) {
            text.add(text("target", core.target.toShortString()));
        }
        if (core.point != null) {
            text.add(text("point", core.point.toShortString()));
        }
        text.add(text("looks", core.disguise().getBlock().getName()));
        Match match = game.match();
        TeamColor team = match.zoneAt(core.getBlockPos().getX(), core.getBlockPos().getY(), core.getBlockPos().getZ()).owner();
        if (!Traps.powered(match, team)) {
            text.add(text("warn.generator").withStyle(ChatFormatting.RED));
        }
    }

    /** Yuvaya takılabilecek parçalar. Etkiler üç kümeye ayrılır. */
    public static PagePayload choose(GameService game, ServerPlayer player, String slot, Part.Kind kind) {
        TrapCoreBlockEntity core = Traps.editable(player, game.traps().selection(player));
        if (core == null || !SLOTS.contains(slot)) {
            return null;
        }
        List<PagePayload.Entry> buttons = new ArrayList<>();
        buttons.add(button(text("back"), "sayfa tuzak", "", Component.empty(), true, false));
        buttons.add(button(text("remove"), "tuzak tak " + slot + " yok", "", Component.empty(), part(core, slot) != null, false));
        if (slot.startsWith("etki")) {
            for (Part.Kind each : List.of(Part.Kind.MOVE, Part.Kind.DAMAGE, Part.Kind.TRICK)) {
                buttons.add(button(text("kind." + each.key()).withStyle(each == kind ? ChatFormatting.GOLD : ChatFormatting.WHITE), "tuzak sec " + slot + " " + each.key(), "",
                        Component.empty(), each != kind, false));
            }
            buttons.add(button(Component.literal(" "), "", "", Component.empty(), false, false));
        }
        for (Part part : Part.of(kind)) {
            buttons.add(button(name(part), "tuzak tak " + slot + " " + part.key(), part.icon(), Component.translatable("kulesavasi.part." + part.key() + ".hint"),
                    part != part(core, slot), false));
        }
        return new PagePayload("tuzaksec", text("slot." + slot), List.of(text("choose")), buttons, 2, true);
    }

    static Part.Kind kindOf(String slot) {
        return slot.equals("tetik") ? Part.Kind.TRIGGER : slot.equals("kaplama") ? Part.Kind.COVER : slot.startsWith("bag") ? Part.Kind.LINK : Part.Kind.MOVE;
    }

    /** Takımın bütün çekirdekleri. */
    public static PagePayload list(GameService game, ServerPlayer player, boolean open) {
        Match match = game.match();
        PlayerState self = match == null ? null : match.player(player.getUUID());
        if (self == null) {
            return null;
        }
        List<TrapCoreBlockEntity> cores = game.traps().of(match, self.team());
        boolean building = match.phase() == com.cayadev.kulesavasi.core.Phase.BUILD;
        List<Component> text = new ArrayList<>();
        text.add(text("count", cores.size(), match.rules().maxCores));
        if (!Traps.powered(match, self.team())) {
            text.add(text("warn.generator").withStyle(ChatFormatting.RED));
        }
        List<PagePayload.Entry> buttons = new ArrayList<>();
        int saved = match.trapPlans().getOrDefault(self.team(), List.of()).size();
        buttons.add(button(text("renew", saved).withStyle(ChatFormatting.GREEN), "tuzak yenile", "minecraft:anvil", text("renew.hint"), building && saved > 0, false));
        for (TrapCoreBlockEntity core : cores) {
            BlockPos pos = core.getBlockPos();
            MutableComponent label = Component.literal(pos.toShortString() + " ").append(Traps.name(core).copy().withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY)).append(statusLine(game, core));
            buttons.add(button(label, "tuzak ac " + pos.getX() + " " + pos.getY() + " " + pos.getZ(), core.node.trigger == null ? "" : core.node.trigger.icon(),
                    core.customName == null ? Component.empty() : Traps.summary(core), true, false));
        }
        return new PagePayload("tuzaklar", text("list"), text, buttons, 1, open);
    }

}
