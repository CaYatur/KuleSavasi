package com.cayadev.kulesavasi.net;

import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.Team;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.TeamState;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.game.Lines;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModPayloads {
    private static final Map<ServerPlayer, HudPayload> LAST = new WeakHashMap<>();

    private static final Map<ServerPlayer, LinesPayload> LAST_LINES = new WeakHashMap<>();
    private static final Map<ServerPlayer, BoundsPayload> LAST_BOUNDS = new WeakHashMap<>();
    private static final Map<ServerPlayer, CapturePayload> NEXT_CAPTURE = new WeakHashMap<>();
    private static final Map<ServerPlayer, CapturePayload> LAST_CAPTURE = new WeakHashMap<>();

    private ModPayloads() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("8");
        registrar.playToClient(HudPayload.TYPE, HudPayload.CODEC);
        registrar.playToClient(OpenMenuPayload.TYPE, OpenMenuPayload.CODEC);
        registrar.playToClient(PagePayload.TYPE, PagePayload.CODEC);
        registrar.playToClient(LinesPayload.TYPE, LinesPayload.CODEC);
        registrar.playToClient(ScreenPayload.TYPE, ScreenPayload.CODEC);
        registrar.playToClient(GunPayload.TYPE, GunPayload.CODEC);
        registrar.playToClient(CombatEventPayload.TYPE, CombatEventPayload.CODEC);
        registrar.playToClient(GlowPayload.TYPE, GlowPayload.CODEC);
        registrar.playToClient(ControlPayload.TYPE, ControlPayload.CODEC);
        registrar.playToClient(MapPayload.TYPE, MapPayload.CODEC);
        registrar.playToClient(BoundsPayload.TYPE, BoundsPayload.CODEC);
        registrar.playToClient(SmokePayload.TYPE, SmokePayload.CODEC);
        registrar.playToClient(RepairPayload.TYPE, RepairPayload.CODEC);
        registrar.playToClient(TrapStatusPayload.TYPE, TrapStatusPayload.CODEC);
        registrar.playToClient(TrapRenamePayload.TYPE, TrapRenamePayload.CODEC);
        registrar.playToClient(CapturePayload.TYPE, CapturePayload.CODEC);
        registrar.playToClient(SabotagePayload.Open.TYPE, SabotagePayload.Open.CODEC);
        registrar.playToClient(ImagePayloads.Open.TYPE, ImagePayloads.Open.CODEC);
        registrar.playToClient(ImagePayloads.Data.TYPE, ImagePayloads.Data.CODEC);
        registrar.playToServer(SteerPayload.TYPE, SteerPayload.CODEC, SteerPayload::handle);
        registrar.playToServer(ActionPayload.TYPE, ActionPayload.CODEC, ActionPayload::handle);
        registrar.playToServer(RefitPayload.TYPE, RefitPayload.CODEC, RefitPayload::handle);
        registrar.playToServer(SabotagePayload.Result.TYPE, SabotagePayload.Result.CODEC, SabotagePayload.Result::handle);
        registrar.playToServer(ImagePayloads.Config.TYPE, ImagePayloads.Config.CODEC, ImagePayloads.Config::handle);
        registrar.playToServer(ImagePayloads.Upload.TYPE, ImagePayloads.Upload.CODEC, ImagePayloads.Upload::handle);
        registrar.playToServer(ImagePayloads.Request.TYPE, ImagePayloads.Request.CODEC, ImagePayloads.Request::handle);
    }

    /** Yalnız değişen bilgi gönderilir. */
    public static void sendHud(GameService game) {
        for (ServerPlayer player : game.server().getPlayerList().getPlayers()) {
            if (!player.connection.hasChannel(HudPayload.TYPE)) {
                continue;
            }
            LinesPayload lines = new LinesPayload(Lines.of(game, player), player.getForcedPose() != null);
            if (!lines.equals(LAST_LINES.put(player, lines))) {
                PacketDistributor.sendToPlayer(player, lines);
            }
            HudPayload hud = hudFor(game, player);
            if (!hud.equals(LAST.put(player, hud))) {
                PacketDistributor.sendToPlayer(player, hud);
            }
            if (player.connection.hasChannel(BoundsPayload.TYPE)) {
                BoundsPayload bounds = boundsFor(game, player);
                if (!bounds.equals(LAST_BOUNDS.put(player, bounds))) {
                    PacketDistributor.sendToPlayer(player, bounds);
                }
            }
            if (player.connection.hasChannel(CapturePayload.TYPE)) {
                CapturePayload cap = NEXT_CAPTURE.remove(player);
                if (cap == null) {
                    cap = CapturePayload.OFF;
                }
                if (!cap.equals(LAST_CAPTURE.put(player, cap))) {
                    PacketDistributor.sendToPlayer(player, cap);
                }
            }
        }
    }

    public static void openMenu(GameService game, ServerPlayer player) {
        if (player.connection.hasChannel(OpenMenuPayload.TYPE)) {
            sendHud(game);
            PacketDistributor.sendToPlayer(player, OpenMenuPayload.INSTANCE);
        }
    }

    public static void sendTrapStatus(ServerPlayer player, TrapStatusPayload payload) {
        if (player.connection.hasChannel(TrapStatusPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, payload);
        }
    }

    /** Bu tick için oyuncunun grafiksel ele geçirme çubuğunu işaretler; çıkınca otomatik kapanır. */
    public static void markCapture(ServerPlayer player, CapturePayload payload) {
        if (player != null && payload != null) {
            NEXT_CAPTURE.put(player, payload);
        }
    }

    public static void sendTrapRename(ServerPlayer player, String current) {
        if (player.connection.hasChannel(TrapRenamePayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, new TrapRenamePayload(current));
        }
    }

    public static void sendPage(ServerPlayer player, PagePayload page) {
        if (player.connection.hasChannel(PagePayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, page);
        }
    }

    public static BoundsPayload boundsFor(GameService game, ServerPlayer player) {
        Match match = game.match();
        if (match == null || !com.cayadev.kulesavasi.rules.WorldGuard.isArena(player.level())) {
            return BoundsPayload.OFF;
        }
        com.cayadev.kulesavasi.core.ArenaLayout layout = match.layout();
        List<TeamColor> slots = new ArrayList<>(layout.slots());
        for (int i = 0; i < layout.slots(); i++) {
            slots.add(layout.owner(i));
        }
        PlayerState st = match.player(player.getUUID());
        return new BoundsPayload(true, match.phase(), match.round(), st == null ? null : st.team(), st != null && st.alive(),
                com.cayadev.kulesavasi.rules.WorldGuard.actorOf(player).editor(), !match.wallDown(),
                layout.originX(), layout.originZ(), layout.settings(), slots);
    }

    public static HudPayload hudFor(GameService game, ServerPlayer player) {
        Match match = game.match();
        UUID id = player.getUUID();
        boolean organizer = GameService.isOrganizer(player);
        List<HudPayload.TeamLine> teams = new ArrayList<>();
        List<UUID> mates = new ArrayList<>();
        if (match == null || match.phase() == Phase.LOBBY) {
            for (Team team : game.state().roster().teams()) {
                teams.add(new HudPayload.TeamLine(team.color(), team.name(), team.members().size(), 0, 0, false, false));
            }
            Team own = game.state().roster().teamOf(id);
            if (own != null) {
                mates.addAll(own.members().keySet());
            }
            return new HudPayload(match != null, match != null && match.arenaReady(), game.buildPercent(), Phase.LOBBY, 1, 0,
                    own == null ? null : own.color(), false, false, false, false, organizer, teams, mates);
        }
        for (TeamState team : match.teams()) {
            teams.add(new HudPayload.TeamLine(team.color(), team.name(), match.members(team.color()).size(), match.aliveCount(team.color()),
                    team.lives(), match.teamReady(team.color()), team.eliminated()));
        }
        PlayerState state = match.player(id);
        TeamColor own = state == null ? null : state.team();
        if (own != null) {
            for (PlayerState mate : match.members(own)) {
                mates.add(mate.id());
            }
            // Takımın kendi klonları "Klon" adıyla okunur.
            mates.addAll(game.clones().named(own));
        }
        return new HudPayload(true, true, game.buildPercent(), match.phase(), match.round(), (match.timer() + 19) / 20, own, state != null,
                state != null && state.alive(), state != null && state.ready(), match.canRespawn(id), organizer, teams, mates);
    }
}
