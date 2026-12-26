package com.cayadev.kulesavasi.war;

import com.cayadev.kulesavasi.block.ModBlocks;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.shop.Path;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.item.ModItems;
import com.cayadev.kulesavasi.trap.BlastBlock;
import com.cayadev.kulesavasi.trap.Blasts;
import com.cayadev.kulesavasi.trap.Traps;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Kuşatma toplarının dolumu ve atışı. */
public final class Cannons {
    private static final int LOAD = 400;
    private static final double SPEED = 5;

    private static final class Cannon {
        ItemStack ammo;
        UUID loader;
        int left;
    }

    private record Shell(PrimedTnt tnt, boolean heavy) {
    }

    private final GameService game;
    private final Map<BlockPos, Cannon> cannons = new HashMap<>();
    private final List<Shell> flying = new ArrayList<>();

    Cannons(GameService game) {
        this.game = game;
    }

    static boolean isAmmo(ItemStack stack) {
        return stack.is(ModItems.SHELL.get()) || stack.is(Items.TNT) || stack.is(ModBlocks.SMOKE_TNT.get().asItem()) || stack.is(ModBlocks.FIRE_TNT.get().asItem());
    }

    private static void say(ServerPlayer player, String key, Object... args) {
        player.sendOverlayMessage(Component.translatable("kulesavasi.cannon." + key, args).withStyle(ChatFormatting.GOLD));
    }

    private PlayerState owner(ServerPlayer player, BlockPos pos) {
        Match match = game.match();
        PlayerState state = match == null || match.phase() != Phase.BATTLE || match.paused() ? null : match.player(player.getUUID());
        return state != null && state.alive() && match.zoneAt(pos.getX(), pos.getY(), pos.getZ()).owner() == state.team() ? state : null;
    }

    void load(ServerPlayer player, BlockPos pos, ItemStack stack) {
        PlayerState state = owner(player, pos);
        if (state == null) {
            return;
        }
        if (cannons.containsKey(pos)) {
            say(player, "full");
            return;
        }
        Cannon cannon = new Cannon();
        cannon.ammo = stack.copyWithCount(1);
        stack.shrink(1);
        cannon.loader = state.id();
        boolean alone = game.match().aliveCount(state.team()) < 2;
        cannon.left = LOAD * (alone ? 2 : 1) / (game.match().team(state.team()).has(Path.ATTACK, 2) ? 2 : 1);
        cannons.put(pos.immutable(), cannon);
        say(player, "loading", cannon.left / 20);
        player.level().playSound(null, pos, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 1, 0.6F);
    }

    void fire(ServerPlayer player, BlockPos pos) {
        PlayerState state = owner(player, pos);
        if (state == null) {
            return;
        }
        Match match = game.match();
        Cannon cannon = cannons.get(pos);
        if (cannon == null) {
            say(player, "empty");
        } else if (cannon.left > 0) {
            say(player, "loading", (cannon.left + 19) / 20);
        } else if (cannon.loader.equals(state.id()) && match.aliveCount(state.team()) > 1) {
            // Biri doldurur, biri nişan alır.
            say(player, "other");
        } else {
            cannons.remove(pos);
            ServerLevel level = player.level();
            Vec3 look = player.getLookAngle();
            Vec3 muzzle = Vec3.atCenterOf(pos).add(0, 0.9, 0).add(look.scale(1.2));
            PrimedTnt tnt = new PrimedTnt(level, muzzle.x, muzzle.y, muzzle.z, player);
            tnt.setFuse(400);
            if (cannon.ammo.getItem() instanceof BlockItem item && item.getBlock() instanceof BlastBlock blast) {
                Blasts.dress(tnt, blast);
            }
            tnt.setDeltaMovement(look.scale(SPEED));
            tnt.syncVelocity = true;
            level.addFreshEntity(tnt);
            flying.add(new Shell(tnt, cannon.ammo.is(ModItems.SHELL.get())));
            match.strike(state.id());
            Traps.noise(player);
            level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 6, 0.6F);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, muzzle.x, muzzle.y, muzzle.z, 20, 0.2, 0.2, 0.2, 0.05);
        }
    }

    void tick(Match match) {
        ServerLevel level = game.arena();
        cannons.entrySet().removeIf(entry -> {
            Cannon cannon = entry.getValue();
            if (!level.getBlockState(entry.getKey()).is(ModBlocks.CANNON.get())) {
                return true;
            }
            if (cannon.left > 0 && --cannon.left == 0) {
                level.playSound(null, entry.getKey(), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1.5F, 0.8F);
            }
            return false;
        });
        flying.removeIf(shell -> {
            PrimedTnt tnt = shell.tnt();
            if (tnt.isRemoved()) {
                return true;
            }
            level.sendParticles(ParticleTypes.SMOKE, tnt.getX(), tnt.getY() + 0.5, tnt.getZ(), 2, 0.1, 0.1, 0.1, 0);
            if (!tnt.horizontalCollision && !tnt.verticalCollision && !tnt.onGround()) {
                return false;
            }
            if (shell.heavy()) {
                // Obsidyeni kıramaz, TNT'den biraz güçlüdür.
                tnt.discard();
                level.explode(tnt, tnt.getX(), tnt.getY() + 0.5, tnt.getZ(), 5, false, Level.ExplosionInteraction.TNT);
            } else {
                tnt.setFuse(1);
            }
            return true;
        });
    }

    void clear() {
        cannons.clear();
        flying.clear();
    }
}
