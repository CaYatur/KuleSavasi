package com.cayadev.kulesavasi.war;

import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.Relic;
import com.cayadev.kulesavasi.core.ZoneType;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.rules.WorldGuard;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Kanca ipi: çeker, görünür, kılıçla kesilir. */
public final class Grapples {
    private static final double RANGE = 12;
    private static final int CLIMB = 60;
    private static final DustParticleOptions ROPE = new DustParticleOptions(0x6B5A44, 0.7F);

    private static final class Pull {
        Vec3 anchor;
        int left = CLIMB;
    }

    private final GameService game;
    private final Map<UUID, Pull> pulls = new HashMap<>();

    Grapples(GameService game) {
        this.game = game;
    }

    /** Tırmanan vurulamaz ve ateş edemez. */
    public boolean climbing(UUID id) {
        return pulls.containsKey(id);
    }

    private static boolean say(ServerPlayer player, String key) {
        player.sendOverlayMessage(Component.translatable("kulesavasi.grapple." + key).withStyle(ChatFormatting.YELLOW));
        return false;
    }

    boolean start(ServerPlayer player) {
        Match match = game.match();
        PlayerState state = match == null || match.phase() != Phase.BATTLE || match.paused() ? null : match.player(player.getUUID());
        if (state == null || !state.alive() || !WorldGuard.isArena(player.level()) || climbing(state.id())) {
            return false;
        }
        if (match.members(state.team()).stream().anyMatch(mate -> climbing(mate.id()))) {
            return say(player, "busy");
        }
        if (game.traps().effects().grounded(state.id()) || match.carriedBy(state.id()) != null
                || match.relicsOf(state.id()).stream().anyMatch(relic -> relic.kind() == Relic.Kind.BANNER)) {
            return say(player, "held");
        }
        Vec3 eye = player.getEyePosition();
        BlockHitResult hit = player.level().clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK) {
            return say(player, "miss");
        }
        BlockPos at = hit.getBlockPos();
        ZoneType zone = match.zoneAt(at.getX(), at.getY(), at.getZ()).type();
        if (zone == ZoneType.OUTER_WALL || zone == ZoneType.MIDDLE_WALL || zone == ZoneType.OUTSIDE || zone == ZoneType.ABOVE) {
            return say(player, "wall");
        }
        Pull pull = new Pull();
        // Kenara tutunduysa üstüne çıkacak kadar yukarı çeker.
        pull.anchor = hit.getLocation().add(hit.getDirection().getUnitVec3().scale(0.4)).add(0, 0.4, 0);
        pulls.put(state.id(), pull);
        match.strike(state.id());
        player.level().playSound(null, player.blockPosition(), SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 1, 0.7F);
        return true;
    }

    void tick(Match match) {
        for (UUID id : List.copyOf(pulls.keySet())) {
            Pull pull = pulls.get(id);
            ServerPlayer player = game.server().getPlayerList().getPlayer(id);
            PlayerState state = match.player(id);
            if (player == null || state == null || !state.alive()) {
                pulls.remove(id);
                continue;
            }
            Vec3 body = player.position().add(0, 1, 0);
            Vec3 path = pull.anchor.subtract(body);
            if (cut(match, state, body, pull.anchor)) {
                pulls.remove(id);
                say(player, "cut");
                player.level().playSound(null, player.blockPosition(), SoundEvents.SHEARS_SNIP, SoundSource.PLAYERS, 1, 1);
                continue;
            }
            if (--pull.left <= 0 || path.length() < 0.9) {
                pulls.remove(id);
                // Kenarda biten tırmanış üste çıkarır.
                player.setDeltaMovement(player.getLookAngle().multiply(0.25, 0, 0.25).add(0, 0.45, 0));
                player.syncVelocity = true;
                player.resetFallDistance();
                continue;
            }
            double speed = Math.clamp(path.length() / Math.max(1, pull.left - 8), 0.18, 0.6);
            player.setDeltaMovement(path.normalize().scale(speed));
            player.syncVelocity = true;
            player.resetFallDistance();
            if (pull.left % 2 == 0) {
                for (double at = 0; at < path.length(); at += 0.5) {
                    Vec3 point = body.add(path.normalize().scale(at));
                    player.level().sendParticles(ROPE, point.x, point.y, point.z, 1, 0, 0, 0, 0);
                }
            }
        }
    }

    /** İpin yanında kılıç sallayan rakip ipi keser. */
    private boolean cut(Match match, PlayerState climber, Vec3 from, Vec3 to) {
        for (PlayerState enemy : match.players()) {
            ServerPlayer player = game.server().getPlayerList().getPlayer(enemy.id());
            if (player != null && enemy.team() != climber.team() && enemy.alive() && player.isSwinging() && player.getMainHandItem().is(ItemTags.SWORDS)) {
                AABB reach = player.getBoundingBox().inflate(2.2);
                if (reach.contains(from) || reach.contains(to) || reach.clip(from, to).isPresent()) {
                    return true;
                }
            }
        }
        return false;
    }

    void clear() {
        pulls.clear();
    }
}
