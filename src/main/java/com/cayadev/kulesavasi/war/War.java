package com.cayadev.kulesavasi.war;

import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.Role;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.Zone;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.game.ModAttachments;
import com.cayadev.kulesavasi.rules.WorldGuard;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Savaşın yan mekaniklerini yürütür: ikmal, onarım, roller, ateşkes, siper, top ve kanca. */
public final class War {
    private final GameService game;
    private final Supplies supplies;
    private final Repairs repairs;
    private final Cannons cannons;
    private final Grapples grapples;

    public War(GameService game) {
        this.game = game;
        this.supplies = new Supplies(game);
        this.repairs = new Repairs(game);
        this.cannons = new Cannons(game);
        this.grapples = new Grapples(game);
    }

    public Supplies supplies() {
        return supplies;
    }

    public Repairs repairs() {
        return repairs;
    }

    public Cannons cannons() {
        return cannons;
    }

    public Grapples grapples() {
        return grapples;
    }

    public void tick(Match match) {
        if (match.phase() != Phase.BATTLE || match.paused()) {
            return;
        }
        supplies.tick(match);
        repairs.tick(match);
        cannons.tick(match);
        grapples.tick(match);
        roles(match);
        if (!match.truces().isEmpty() && game.server().getTickCount() % 5 == 0) {
            peace(match);
        }
    }

    /** Raunt bitince veya maç kapanınca yarım işler kalkar. */
    public void clear(Match match) {
        supplies.clear(match);
        repairs.clear();
        cannons.clear();
        grapples.clear();
        if (game.arena() != null) {
            for (var e : game.arena().getEntities(com.cayadev.kulesavasi.clone.ModEntities.THROWN_GRENADE.get(), x -> true)) {
                e.discard();
            }
            for (var e : game.arena().getEntities(com.cayadev.kulesavasi.clone.ModEntities.RPG_ROCKET.get(), x -> true)) {
                e.discard();
            }
        }
    }

    // --- Roller

    private void roles(Match match) {
        if (!match.rules().roles) {
            return;
        }
        for (PlayerState state : match.players()) {
            ServerPlayer player = game.server().getPlayerList().getPlayer(state.id());
            if (player == null || !state.alive() || state.roleWait() > 0) {
                continue;
            }
            if (state.role() == Role.ARCHER) {
                state.roleDone(match.rules().archerEvery);
                player.getInventory().placeItemBackInInventory(new ItemStack(Items.ARROW, 16), Prediction.SERVER_ONLY);
                player.sendOverlayMessage(Component.translatable("kulesavasi.role.archer.work"));
            } else if (state.role() == Role.ENGINEER) {
                state.roleDone(match.rules().engineerEvery);
                if (game.traps().recharge(match, state.team())) {
                    player.sendOverlayMessage(Component.translatable("kulesavasi.role.engineer.work"));
                }
            }
        }
    }

    // --- Görme ve şaşırtma

    /** Takım, ayaktaki bütün rakiplerini bu süre duvar arkasından görür. */
    public void reveal(Match match, TeamColor team, int ticks) {
        for (PlayerState enemy : match.players()) {
            if (enemy.team() != team && enemy.alive()) {
                game.guns().mark(match, team, enemy.id(), ticks);
            }
        }
        game.clones().reveal(match, team, ticks);
    }

    /** On saniye boyunca her rakip arkasından gelen ayak sesi duyar. */
    void fakeSteps(Match match, TeamColor team) {
        for (PlayerState enemy : match.players()) {
            if (enemy.team() == team || !enemy.alive()) {
                continue;
            }
            game.traps().effects().run(200, age -> {
                ServerPlayer player = game.server().getPlayerList().getPlayer(enemy.id());
                if (player != null && age % 6 == 0) {
                    double away = 6 - age / 50.0;
                    Vec3 at = player.position().subtract(Vec3.directionFromRotation(0, player.getYRot()).scale(away));
                    Holder<net.minecraft.sounds.SoundEvent> step = BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.STONE_STEP);
                    player.connection.send(new ClientboundSoundPacket(step, SoundSource.PLAYERS, at.x, at.y, at.z, 0.6F, 1, age));
                }
                return player != null;
            });
        }
    }

    // --- Ateşkes

    /** Başlarken yanan TNT ve havadaki mermi söner. */
    public void truceStarted(Match match, List<TeamColor> teams) {
        for (Entity entity : game.arena().getAllEntities()) {
            if (entity instanceof PrimedTnt || entity instanceof Projectile) {
                TeamColor owner = entity.hasData(ModAttachments.ORIGIN) ? entity.getData(ModAttachments.ORIGIN).teamOrNull() : null;
                if (owner != null && teams.contains(owner)) {
                    entity.discard();
                }
            }
        }
        game.clones().vanish(match, teams);
        peace(match);
    }

    /** Karşı alandaki oyuncu kendi üssüne döner; yerdeki de taşınır, orada kaldırılabilir. */
    private void peace(Match match) {
        for (PlayerState state : match.players()) {
            ServerPlayer player = game.server().getPlayerList().getPlayer(state.id());
            if (player == null || !WorldGuard.isArena(player.level()) || state.status() != PlayerState.Status.ALIVE && state.status() != PlayerState.Status.DOWNED) {
                continue;
            }
            BlockPos at = player.blockPosition();
            Zone zone = match.zoneAt(at.getX(), at.getY(), at.getZ());
            if (zone.owner() != null && match.truceBetween(zone.owner(), state.team())) {
                match.dropCarried(state.id());
                game.players().sendHome(player, match, state);
                player.sendOverlayMessage(Component.translatable("kulesavasi.truce.home").withStyle(ChatFormatting.YELLOW));
            }
        }
    }
}
