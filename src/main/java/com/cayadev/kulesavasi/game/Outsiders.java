package com.cayadev.kulesavasi.game;

import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.Vote;
import com.cayadev.kulesavasi.core.ZoneType;
import com.cayadev.kulesavasi.rules.WorldGuard;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Maçta olmayanlar. Bütün takımlar isterse savaşı izlerler, ama yalnız şeritte dururlar ve takım alanları onlara hiç gönderilmez. */
public final class Outsiders {
    private static final int HEIGHT = 14;

    private final GameService game;
    /** İzleyen: şeritteki son geçerli yeri. */
    private final Map<UUID, Vec3> watching = new HashMap<>();

    Outsiders(GameService game) {
        this.game = game;
    }

    /** @return sorun varsa mesaj anahtarı, yoksa boş */
    public String ask(ServerPlayer player) {
        Match match = game.match();
        if (match == null || match.phase() != Phase.BATTLE || match.player(player.getUUID()) != null) {
            return "kulesavasi.error.watch.phase";
        }
        if (match.outsiders()) {
            enter(player);
            return "";
        }
        return game.openVote(Vote.Kind.OUTSIDERS, null, player.getScoreboardName()) == null ? "kulesavasi.error.vote_open" : "";
    }

    void allowed(Match match, String asker) {
        match.setOutsiders(true);
        ServerPlayer player = game.server().getPlayerList().getPlayerByName(asker);
        if (player != null && match.phase() == Phase.BATTLE && match.player(player.getUUID()) == null) {
            enter(player);
        }
    }

    private Vec3 view(Match match) {
        return BattleField.center(match).add(0, HEIGHT, 0);
    }

    private void enter(ServerPlayer player) {
        Vec3 view = view(game.match());
        watching.put(player.getUUID(), view);
        game.players().spectate(player, view);
    }

    public boolean watching(ServerPlayer player) {
        Match match = game.match();
        return watching.containsKey(player.getUUID()) && match != null && match.outsiders() && match.phase() == Phase.BATTLE && match.player(player.getUUID()) == null;
    }

    /** Savaş biterken hâlâ izliyordu; aşama değiştiği için {@link #watching} artık doğru söylemez. */
    boolean present(ServerPlayer player) {
        return watching.containsKey(player.getUUID());
    }

    /** @return izlemiyorsa false */
    public boolean leave(ServerPlayer player) {
        if (watching.remove(player.getUUID()) == null) {
            return false;
        }
        game.players().sync(player);
        return true;
    }

    void forget(UUID id) {
        watching.remove(id);
    }

    void tick() {
        for (UUID id : Set.copyOf(watching.keySet())) {
            ServerPlayer player = game.server().getPlayerList().getPlayer(id);
            if (player == null) {
                watching.remove(id);
                continue;
            }
            if (!watching(player) || !WorldGuard.isArena(player.level())) {
                leave(player);
                continue;
            }
            if (player.getCamera() != player) {
                player.setCamera(player);
            }
            Match match = game.match();
            if (match.zoneAt(player.getBlockX(), player.getBlockY(), player.getBlockZ()).type() == ZoneType.STRIP) {
                watching.put(id, player.position());
            } else {
                Vec3 back = watching.get(id);
                player.teleportTo(back.x, back.y, back.z);
            }
        }
    }
}
