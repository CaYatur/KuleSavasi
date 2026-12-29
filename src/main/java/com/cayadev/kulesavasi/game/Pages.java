package com.cayadev.kulesavasi.game;

import com.cayadev.kulesavasi.core.BanGroup;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.Stat;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.TeamState;
import com.cayadev.kulesavasi.core.Vote;
import com.cayadev.kulesavasi.net.PagePayload;
import com.cayadev.kulesavasi.rules.Bans;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

/** Menü sayfaları. Her sayfa o anki durumdan kurulur, düğmeler /kule komutlarıdır. */
public final class Pages {
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("dd.MM HH:mm").withZone(ZoneId.systemDefault());

    interface Page {
        /** Oyuncunun şu an açamayacağı sayfa için null. */
        PagePayload build(GameService game, ServerPlayer player, boolean open);
    }

    static final Map<String, Page> PAGES = new TreeMap<>();

    static {
        PAGES.put("oylar", Pages::votes);
        PAGES.put("kurallar", Pages::rules);
        PAGES.put("yedekler", Pages::backups);
        PAGES.put("kayit", Pages::log);
        PAGES.put("arsiv", Pages::archive);
        PAGES.put("savas", Pages::battle);
        PAGES.put("ozet", Pages::summary);
        PAGES.put("ayarlar", Pages::settings);
        PAGES.put("atolye", com.cayadev.kulesavasi.war.Shop::page);
        PAGES.put("roller", com.cayadev.kulesavasi.war.Shop::roles);
        PAGES.put("klon", com.cayadev.kulesavasi.clone.Clones::page);
        PAGES.put("yardim", Pages::guide);
        PAGES.put("silahlar", com.cayadev.kulesavasi.gun.Guns::page);
        PAGES.put("tuzak", com.cayadev.kulesavasi.trap.TrapPages::core);
        PAGES.put("tuzaksec", com.cayadev.kulesavasi.trap.TrapPages::core);
        PAGES.put("tuzaklar", com.cayadev.kulesavasi.trap.TrapPages::list);
    }

    private Pages() {
    }

    public static java.util.Set<String> names() {
        return PAGES.keySet();
    }

    public static PagePayload build(GameService game, ServerPlayer player, String id, boolean open) {
        Page page = PAGES.get(id);
        return page == null ? null : page.build(game, player, open);
    }

    static MutableComponent text(String key, Object... args) {
        return Component.translatable("kulesavasi.page." + key, args);
    }

    static PagePayload.Entry button(Component label, String command) {
        return new PagePayload.Entry(label, command, "", Component.empty(), true, false);
    }

    static PagePayload.Entry button(Component label, String command, boolean enabled) {
        return new PagePayload.Entry(label, command, "", Component.empty(), enabled, false);
    }

    // --- Oylar

    public static MutableComponent describe(Match match, Vote vote) {
        Object what = switch (vote.kind()) {
            case ITEM, BAN_ITEM -> GameService.itemName(vote.payload());
            case RESTORE -> vote.payload().replaceFirst("\\|.*", "");
            case FORFEIT -> {
                TeamState team = match.team(TeamColor.valueOf(vote.payload()));
                yield team == null ? vote.payload() : GameService.teamName(team);
            }
            default -> vote.payload();
        };
        Component starter = vote.starter() == null ? Component.translatable("kulesavasi.server") : GameService.teamName(match.team(vote.starter()));
        return Component.translatable("kulesavasi.vote." + vote.kind().name().toLowerCase(java.util.Locale.ROOT), starter, what);
    }

    private static PagePayload votes(GameService game, ServerPlayer player, boolean open) {
        Match match = game.match();
        PlayerState self = match == null ? null : match.player(player.getUUID());
        List<Component> text = new ArrayList<>();
        List<PagePayload.Entry> buttons = new ArrayList<>();
        if (match == null || match.votes().isEmpty()) {
            text.add(text("votes.none"));
        } else {
            for (Vote vote : match.votes()) {
                MutableComponent line = Component.literal("#" + vote.id() + " ").append(describe(match, vote)).append(" (" + (vote.left() + 19) / 20 + ")");
                for (TeamColor team : vote.asked()) {
                    Boolean answer = vote.answer(team);
                    line.append("\n  ").append(GameService.teamName(match.team(team))).append(": ")
                            .append(Component.translatable(answer == null ? "kulesavasi.vote.waiting" : answer ? "kulesavasi.vote.yes" : "kulesavasi.vote.no"));
                }
                text.add(line);
                if (self != null && vote.asked().contains(self.team())) {
                    buttons.add(button(Component.translatable("kulesavasi.vote.button.yes", "#" + vote.id()).withStyle(ChatFormatting.GREEN), "oy evet " + vote.id()));
                    buttons.add(button(Component.translatable("kulesavasi.vote.button.no", "#" + vote.id()).withStyle(ChatFormatting.RED), "oy hayir " + vote.id()));
                }
            }
        }
        return new PagePayload("oylar", text("votes"), text, buttons, 2, open);
    }

    // --- Kurallar

    private static PagePayload rules(GameService game, ServerPlayer player, boolean open) {
        Match match = game.match();
        boolean locked = game.rulesLocked();
        boolean organizer = GameService.isOrganizer(player);
        List<Component> text = new ArrayList<>();
        text.add(text(locked ? "rules.locked" : organizer ? "rules.edit" : "rules.look"));
        for (var entry : game.state().bans().items().entrySet()) {
            text.add(GameService.itemName(entry.getKey()).append(": ").append(Component.translatable(entry.getValue() ? "kulesavasi.ban.on" : "kulesavasi.ban.off")));
        }
        if (match != null && !match.askedItems().isEmpty()) {
            MutableComponent asked = text("rules.asked").withStyle(ChatFormatting.GREEN);
            match.askedItems().forEach(item -> asked.append(" ").append(GameService.itemName(item)));
            text.add(asked);
        }
        if (match != null && !match.voteBannedItems().isEmpty()) {
            MutableComponent vb = text("rules.vote_banned").withStyle(ChatFormatting.RED);
            match.voteBannedItems().forEach(item -> vb.append(" ").append(GameService.itemName(item)));
            text.add(vb);
        }
        List<PagePayload.Entry> buttons = new ArrayList<>();
        for (BanGroup group : BanGroup.values()) {
            boolean banned = Bans.list().banned(group);
            Component label = Component.translatable("kulesavasi.ban." + group.key()).append(": ")
                    .append(Component.translatable(banned ? "kulesavasi.ban.on" : "kulesavasi.ban.off").withStyle(banned ? ChatFormatting.RED : ChatFormatting.GREEN));
            buttons.add(new PagePayload.Entry(label, "yasak " + group.key() + (banned ? " ac" : " kapat"), group.items().getFirst(),
                    Component.translatable("kulesavasi.ban." + group.key() + ".hint"), organizer && !locked, false));
        }
        if (match != null && match.phase().running() && match.player(player.getUUID()) != null) {
            boolean hasHand = !player.getMainHandItem().isEmpty();
            buttons.add(new PagePayload.Entry(text("rules.ask_allow_hand"), "sor el izin", "", text("rules.ask_allow_hand.hint"), hasHand, false));
            buttons.add(new PagePayload.Entry(text("rules.ask_ban_hand"), "sor el yasakla", "", text("rules.ask_ban_hand.hint"), hasHand, false));
        }
        if (match != null) {
            for (String item : match.askedItems()) {
                Component lbl = Component.literal("✕ [+] ").withStyle(ChatFormatting.GREEN).append(GameService.itemName(item));
                buttons.add(new PagePayload.Entry(lbl, "sor kaldir " + item, item, text("rules.remove_voted.hint"), organizer, false));
            }
            for (String item : match.voteBannedItems()) {
                Component lbl = Component.literal("✕ [-] ").withStyle(ChatFormatting.RED).append(GameService.itemName(item));
                buttons.add(new PagePayload.Entry(lbl, "sor kaldir " + item, item, text("rules.remove_voted.hint"), organizer, false));
            }
        }
        return new PagePayload("kurallar", text("rules"), text, buttons, 2, open);
    }

    // --- Savaş

    private static PagePayload battle(GameService game, ServerPlayer player, boolean open) {
        Match match = game.match();
        PlayerState self = match == null ? null : match.player(player.getUUID());
        if (self == null || match.phase() != Phase.BATTLE) {
            return null;
        }
        List<Component> text = new ArrayList<>();
        text.add(text("battle.text"));
        List<PagePayload.Entry> buttons = new ArrayList<>();
        buttons.add(button(text("battle.respawn"), "canlan", match.canRespawn(self.id())));
        buttons.add(button(text("battle.give_up"), "vazgec", self.status() == PlayerState.Status.DOWNED || game.field().stuck(match, self)));
        buttons.add(button(text("battle.drop"), "birak", match.carriedBy(self.id()) != null || !match.relicsOf(self.id()).isEmpty()));
        if (match.paused()) {
            boolean ready = match.team(self.team()).resumeReady();
            buttons.add(button(text(ready ? "battle.not_ready" : "battle.resume"), ready ? "devam iptal" : "devam"));
        } else {
            buttons.add(button(text("battle.pause"), "durdur"));
        }
        if (match.truceOf(self.team()) != null) {
            buttons.add(button(text("battle.truce.longer"), "ateskes uzat"));
            buttons.add(button(text("battle.truce.end"), "ateskes bitir"));
        } else if (match.rules().truces) {
            buttons.add(button(text("battle.truce"), "ateskes"));
            List<TeamState> others = match.teams().stream().filter(team -> !team.eliminated() && team.color() != self.team()).toList();
            for (TeamState team : others.size() > 1 ? others : List.<TeamState>of()) {
                buttons.add(button(text("battle.truce.pair", GameService.teamName(team)), "ateskes " + team.color().key(), match.mayTruce(List.of(self.team(), team.color()))));
            }
        }
        for (TeamState team : match.teams()) {
            boolean away = team.color() != self.team() && !team.eliminated() && match.members(team.color()).stream().noneMatch(PlayerState::online);
            if (away) {
                buttons.add(new PagePayload.Entry(text("battle.forfeit", GameService.teamName(team)), "cekil " + team.color().key(), "", Component.empty(), true, true));
            }
        }
        return new PagePayload("savas", text("battle"), text, buttons, 2, open);
    }

    /** Raunt sonunda kendiliğinden açılır. */
    static PagePayload summary(GameService game, ServerPlayer player, boolean open) {
        Match match = game.match();
        if (match == null || match.phase() == Phase.LOBBY) {
            return null;
        }
        List<Component> text = new ArrayList<>();
        text.add(Component.translatable("kulesavasi.hud.round", match.round()).append(match.phase() != Phase.ENDED ? Component.empty()
                : Component.literal(": ").append(match.winner() == null ? Component.translatable("kulesavasi.finished.draw")
                : Component.translatable("kulesavasi.finished.win", GameService.teamName(match.team(match.winner()))))));
        for (TeamState team : match.teams()) {
            text.add(GameService.teamName(team).append(" ").append(text("summary.wins", team.wins(), team.lives())));
            for (PlayerState member : match.members(team.color())) {
                MutableComponent line = Component.literal("  " + member.name() + ": ");
                boolean first = true;
                for (Stat stat : Stat.values()) {
                    if (stat.shown(member.stat(stat)) > 0) {
                        line.append(first ? "" : ", ").append(Component.translatable(stat.key(), stat.shown(member.stat(stat))));
                        first = false;
                    }
                }
                text.add(first ? line.append("-") : line);
            }
        }
        match.trapScores().entrySet().stream().max(Map.Entry.comparingByValue()).ifPresent(best -> {
            String[] parts = best.getKey().split(": ", 2);
            MutableComponent name = Component.literal(parts[0] + ": ");
            boolean first = true;
            for (String part : parts.length < 2 || parts[1].isEmpty() ? new String[0] : parts[1].split("\\+")) {
                name.append(first ? "" : " + ").append(Component.translatable("kulesavasi.part." + part));
                first = false;
            }
            text.add(text("summary.trap", name, best.getValue()).withStyle(ChatFormatting.GOLD));
        });
        return new PagePayload("ozet", text("summary"), text, List.of(button(text("log"), "sayfa kayit")), 1, open);
    }

    // --- Ayarlar

    /** Menüden tıklanarak dolaşılan ayarlar ve değerleri. Ötekiler /kule ayar ile değişir. */
    private static final Map<String, List<String>> PRESETS = new java.util.LinkedHashMap<>();

    static {
        PRESETS.put("rounds.rounds", List.of("0", "1", "3", "5"));
        PRESETS.put("respawn.pool_per_player", List.of("2", "3", "4", "5", "0", "1"));
        PRESETS.put("downed.enabled", List.of("true", "false"));
        PRESETS.put("captives.enabled", List.of("true", "false"));
        PRESETS.put("objects.dog_tags", List.of("true", "false"));
        PRESETS.put("objects.banners", List.of("true", "false"));
        PRESETS.put("fight.last_stand", List.of("true", "false"));
        PRESETS.put("reward.objective", List.of("true", "false"));
        PRESETS.put("shop.shop", List.of("true", "false"));
        PRESETS.put("clones.clones", List.of("true", "false"));
        PRESETS.put("clones.leave_body", List.of("0", "30"));
        PRESETS.put("extras.roles", List.of("true", "false"));
        PRESETS.put("guns.guns", List.of("true", "false"));
        PRESETS.put("guns.rack_every", List.of("300", "120", "600"));
        PRESETS.put("traps.need_generator", List.of("true", "false"));
        PRESETS.put("traps.charges", List.of("3", "5", "1"));
        PRESETS.put("explosives.big_per_round", List.of("4", "8", "0", "2"));
        PRESETS.put("explosives.breacher", List.of("false", "true"));
        PRESETS.put("explosives.special_tnt_in_build", List.of("false", "true"));
        PRESETS.put("explosives.breach_tnt_price", List.of("150", "200", "9", "25", "50", "100"));
        PRESETS.put("match.friendly_fire", List.of("false", "true"));
        PRESETS.put("vote.ask_pause_on_disconnect", List.of("true", "false"));
        PRESETS.put("show.enabled", List.of("true", "false"));
        PRESETS.put("show.bomb_seconds", List.of("18", "20", "15"));
        PRESETS.put("show.stage_seconds", List.of("30", "45", "20"));
        PRESETS.put("show.custom_music", List.of("true", "false"));
    }

    private static PagePayload settings(GameService game, ServerPlayer player, boolean open) {
        boolean can = GameService.isOrganizer(player) && !game.rulesLocked();
        List<PagePayload.Entry> buttons = new ArrayList<>();
        PRESETS.forEach((name, values) -> {
            var setting = com.cayadev.kulesavasi.KuleConfig.settings().get(name);
            if (setting == null) {
                return;
            }
            String now = String.valueOf(setting.get());
            String next = values.get((values.indexOf(now) + 1) % values.size());
            Component value = now.equals("true") ? Component.translatable("kulesavasi.on") : now.equals("false") ? Component.translatable("kulesavasi.off") : Component.literal(now);
            buttons.add(new PagePayload.Entry(Component.translatable("kulesavasi.option." + name).append(": ").append(value), "ayar " + name + " " + next, "",
                    Component.translatable("kulesavasi.option." + name + ".hint"), can, false));
        });
        return new PagePayload("ayarlar", text("settings"), List.of(text(can ? "settings.text" : "settings.locked")), buttons, 2, open);
    }

    // --- Yedekler ve arşiv

    private static PagePayload backups(GameService game, ServerPlayer player, boolean open) {
        Match match = game.match();
        List<PagePayload.Entry> buttons = new ArrayList<>();
        boolean organizer = GameService.isOrganizer(player);
        buttons.add(button(text("backups.take"), "yedek al", organizer && match != null && match.phase() != Phase.LOBBY));
        for (Snapshots.Index index : game.backupsOfMatch()) {
            buttons.add(new PagePayload.Entry(describe(index), "sayfa yedek." + index.name, "", Component.empty(), organizer, false));
        }
        return new PagePayload("yedekler", text("backups"), List.of(text("backups.text")), buttons, 1, open);
    }

    public static MutableComponent describe(Snapshots.Index index) {
        return Component.literal(CLOCK.format(Instant.ofEpochMilli(index.time)) + "  ")
                .append(Component.translatable("kulesavasi.backup.reason." + index.reason)).append("  ")
                .append(Component.translatable("kulesavasi.hud.round", index.round));
    }

    /** Tek yedeğin geri yükleme seçenekleri. */
    public static PagePayload backup(GameService game, ServerPlayer player, String name, boolean open) {
        Match match = game.match();
        Snapshots.Index index = game.backups().find(name);
        if (match == null || index == null) {
            return null;
        }
        boolean organizer = GameService.isOrganizer(player);
        List<PagePayload.Entry> buttons = new ArrayList<>();
        buttons.add(new PagePayload.Entry(text("backup.all"), "yedek yukle " + name, "", text("backup.all.hint"), organizer, true));
        for (TeamState team : match.teams()) {
            buttons.add(new PagePayload.Entry(text("backup.team", GameService.teamName(team)), "yedek yukle " + name + " " + team.color().key(), "",
                    text("backup.team.hint"), organizer, true));
        }
        return new PagePayload("yedek." + name, describe(index), List.of(text("backup.text")), buttons, 1, open);
    }

    private static PagePayload archive(GameService game, ServerPlayer player, boolean open) {
        List<Component> text = new ArrayList<>();
        List<Snapshots.Index> all = Snapshots.list(game.backups().store().archive());
        text.add(all.isEmpty() ? text("archive.none") : text("archive.text", all.size()));
        List<PagePayload.Entry> buttons = new ArrayList<>();
        if (game.museum().touring(player)) {
            buttons.add(button(text("archive.leave"), "arsiv cik"));
        }
        for (Snapshots.Index index : all) {
            // Kimlerin oynadığı düğmenin üstüne gelince görünür, liste uzayınca sayfa dolmasın.
            buttons.add(new PagePayload.Entry(text("archive.open", describe(index)), "sayfa arsiv." + index.name, "", describeArchive(index), true, false));
        }
        return new PagePayload("arsiv", text("archive"), text, buttons, 1, open);
    }

    /** Arşivdeki tek arena: gezmeye nereden başlanacağı seçilir. */
    public static PagePayload archived(GameService game, ServerPlayer player, String name, boolean open) {
        Snapshots.Index index = game.museum().find(name);
        if (index == null) {
            return null;
        }
        List<PagePayload.Entry> buttons = new ArrayList<>();
        boolean canResume = GameService.isOrganizer(player) && index.state != null && !index.state.isEmpty() && !game.backups().busy();
        buttons.add(new PagePayload.Entry(text("archive.resume").withStyle(ChatFormatting.GREEN), "arsiv devam " + name, "",
                text("archive.resume.hint"), canResume, true));
        buttons.add(button(text("archive.walk"), "arsiv gez " + name));
        for (Snapshots.TeamInfo team : index.teams) {
            buttons.add(button(text("archive.walk.team", Component.literal(team.name).withColor(TeamColor.parse(team.color).orElse(TeamColor.GRAY).rgb())),
                    "arsiv gez " + name + " " + team.color));
        }
        if (game.museum().touring(player)) {
            buttons.add(button(text("archive.leave"), "arsiv cik"));
        }
        return new PagePayload("arsiv." + name, text("archive"), List.of(describeArchive(index), text("archive.hint")), buttons, 1, open);
    }

    static MutableComponent describeArchive(Snapshots.Index index) {
        MutableComponent line = describe(index);
        for (Snapshots.TeamInfo team : index.teams) {
            boolean won = team.color.equals(index.winner);
            line.append("\n  ").append(Component.literal(team.name).withColor(TeamColor.parse(team.color).orElse(TeamColor.GRAY).rgb()))
                    .append(": " + String.join(", ", team.players)).append(won ? Component.literal(" ").append(Component.translatable("kulesavasi.archive.won")).withStyle(ChatFormatting.GOLD) : Component.empty());
        }
        return line;
    }

    // --- Kayıt

    static MutableComponent line(MatchLog.Entry entry, boolean all) {
        Object[] args = entry.args().stream().map(GameService::readable).toArray();
        MutableComponent line = Component.literal(entry.time() + " ").withStyle(ChatFormatting.GRAY)
                .append(Component.translatable(entry.key(), args).withStyle(ChatFormatting.WHITE));
        if (all && entry.later() != null && !entry.later().isEmpty()) {
            line.append(Component.literal(" (" + entry.later() + ")").withStyle(ChatFormatting.DARK_GRAY));
        }
        return line;
    }

    private static PagePayload log(GameService game, ServerPlayer player, boolean open) {
        Match match = game.match();
        List<Component> text = new ArrayList<>();
        if (match != null) {
            PlayerState self = match.player(player.getUUID());
            boolean all = match.phase() == Phase.ENDED;
            text.add(text(all ? "log.all" : "log.own"));
            List<MatchLog.Entry> entries = game.log().visible(self == null ? null : self.team(), all);
            for (int i = entries.size() - 1; i >= Math.max(0, entries.size() - 200); i--) {
                text.add(line(entries.get(i), all));
            }
        }
        return new PagePayload("kayit", text("log"), text, List.of(), 1, open);
    }

    private static PagePayload guide(GameService game, ServerPlayer player, boolean open) {
        com.cayadev.kulesavasi.core.Rules rules = game.match() == null ? com.cayadev.kulesavasi.KuleConfig.rules() : game.match().rules();
        List<Component> lines = List.of(
                text("guide.guns").withStyle(ChatFormatting.GOLD),
                text("guide.traps").withStyle(ChatFormatting.AQUA),
                text("guide.tnt").withStyle(ChatFormatting.RED),
                text("guide.capture").withStyle(ChatFormatting.GREEN),
                text("guide.wings", rules.idleHold / 20, rules.watchHold / 20, rules.pointsCapture, rules.idleReward, rules.pointsHoldEvery / 20, rules.pointsHold).withStyle(ChatFormatting.YELLOW),
                text("guide.image").withStyle(ChatFormatting.LIGHT_PURPLE),
                text("guide.hud").withStyle(ChatFormatting.GRAY)
        );
        return new PagePayload("yardim", Component.translatable("kulesavasi.menu.page.yardim"), lines, List.of(), 1, open);
    }
}
