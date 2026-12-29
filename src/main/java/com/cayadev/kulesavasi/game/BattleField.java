package com.cayadev.kulesavasi.game;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.Box;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.PostKind;
import com.cayadev.kulesavasi.core.Relic;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.TeamState;
import com.cayadev.kulesavasi.core.Zone;
import com.cayadev.kulesavasi.item.ModItems;
import com.cayadev.kulesavasi.rules.WorldGuard;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.phys.Vec3;

/**
 * Savaş alanındaki işler: yerdekiler, esirler, taşınan künye ve sancaklar, Hedef Karakolu, son direniş ve
 * durdurmada donanlar. Süreleri ve sonuçları {@link Match} tutar; burası kimin nerede olduğunu bildirir.
 */
public final class BattleField {
    /** Görev eşyasının dünyadaki görüntüsü; kaydedilmez, her açılışta yeniden konur. */
    public static final String RELIC_TAG = "kule_relic";
    private static final Identifier LIMIT = KuleSavasi.id("limit");
    private static final double HELP = 2.5;
    private static final double LEASH = 3;
    private static final double PRISON_DOOR = 3.5;
    private static final double PICK_UP = 1.5;
    private static final double DELIVER = 4;
    private static final double IDLE_RADIUS = 3;
    private static final double STUCK_RADIUS = 4;

    /** Durdurma anındaki oyuncu. */
    private record Frozen(Vec3 pos, float yaw, float pitch, List<MobEffectInstance> effects, int food, float saturation, int air, int fire) {
    }

    private record Anchor(Vec3 pos, long since) {
    }

    private final GameService game;
    private final Map<UUID, Frozen> frozen = new HashMap<>();
    private final Map<UUID, Anchor> anchors = new HashMap<>();
    private final Map<UUID, Integer> taking = new HashMap<>();
    private final Map<Relic, ItemEntity> visuals = new IdentityHashMap<>();
    private boolean worldFrozen;

    BattleField(GameService game) {
        this.game = game;
    }

    /** Arenada bulunan maç oyuncusu; değilse null. */
    private ServerPlayer inArena(PlayerState state) {
        ServerPlayer player = game.server().getPlayerList().getPlayer(state.id());
        return player != null && WorldGuard.isArena(player.level()) ? player : null;
    }

    void tick(Match match) {
        freezeWorld(match != null && match.paused());
        if (match == null || match.phase() != Phase.BATTLE) {
            clear();
            if (match != null) {
                for (PlayerState state : match.players()) {
                    ServerPlayer player = inArena(state);
                    if (player != null) {
                        release(player);
                    }
                }
            }
            return;
        }
        List<PlayerState> here = new ArrayList<>();
        Map<UUID, ServerPlayer> players = new HashMap<>();
        for (PlayerState state : match.players()) {
            ServerPlayer player = inArena(state);
            if (player != null) {
                here.add(state);
                players.put(state.id(), player);
            }
        }
        if (match.paused()) {
            for (PlayerState state : here) {
                hold(players.get(state.id()));
            }
            return;
        }
        if (!frozen.isEmpty()) {
            for (PlayerState state : here) {
                thaw(players.get(state.id()));
            }
            frozen.clear();
        }
        for (PlayerState state : here) {
            ServerPlayer player = players.get(state.id());
            switch (state.status()) {
                case ALIVE -> standing(match, state, player);
                case DOWNED -> downed(match, state, player, here, players);
                case CARRIED -> carried(match, state, player);
                case CAPTIVE -> captive(match, state, player, here, players);
                case DEAD -> {
                }
            }
            limit(match, state, player);
            if (match.phase() != Phase.BATTLE) {
                return;
            }
        }
        generators(match, here, players);
        relics(match, here, players);
        idle(match, here, players);
        showRelics(match);
    }

    // --- Ayaktaki oyuncu

    private void standing(Match match, PlayerState state, ServerPlayer player) {
        pose(player, null);
        if (state.lastStand() > 0 && game.server().getTickCount() % 20 == 0) {
            effect(player, MobEffects.SPEED, 0);
            effect(player, MobEffects.RESISTANCE, 0);
        }
        // Hapis tuzağı: rakip alanda uzun süre aynı yerden çıkamayan oyuncu.
        BlockPos at = player.blockPosition();
        Zone zone = match.zoneAt(at.getX(), at.getY(), at.getZ());
        Anchor anchor = anchors.get(state.id());
        if (!WorldGuard.isEnemyGround(zone, state.team())) {
            anchors.remove(state.id());
        } else if (anchor == null || anchor.pos().distanceToSqr(player.position()) > STUCK_RADIUS * STUCK_RADIUS) {
            anchors.put(state.id(), new Anchor(player.position(), match.clock()));
        }
    }

    /** Oyuncu hapis tuzağından hak harcayıp çıkabilir mi. */
    public boolean stuck(Match match, PlayerState state) {
        Anchor anchor = anchors.get(state.id());
        return state.alive() && anchor != null && match.clock() - anchor.since() >= match.rules().stuckTime;
    }

    private static void effect(ServerPlayer player, net.minecraft.core.Holder<MobEffect> effect, int level) {
        player.addEffect(new MobEffectInstance(effect, 30, level, true, false, true));
    }

    // --- Yerdeki ve esir oyuncu

    private void downed(Match match, PlayerState state, ServerPlayer player, List<PlayerState> here, Map<UUID, ServerPlayer> players) {
        lie(player);
        PlayerState friend = nearest(state, player, here, players, true);
        PlayerState enemy = nearest(state, player, here, players, false);
        boolean capture = enemy != null && players.get(enemy.id()).isShiftKeyDown();
        match.attend(state.id(), friend == null ? null : friend.id(), match.helpTime(friend == null ? null : friend.id(), false), enemy == null ? null : enemy.id(), capture);
        if (game.server().getTickCount() % 10 == 0 && (friend != null || enemy != null)) {
            player.level().sendParticles(friend != null ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.SMOKE, player.getX(), player.getY() + 0.6, player.getZ(), 4, 0.4, 0.2, 0.4, 0);
        }
    }

    /** Hareketsiz ve yatar; yanmaz, boğulmaz. */
    private static void lie(ServerPlayer player) {
        pose(player, Pose.SWIMMING);
        player.clearFire();
        player.setAirSupply(player.getMaxAirSupply());
        player.resetFallDistance();
        if (player.isUsingItem()) {
            player.stopUsingItem();
        }
    }

    private static void pose(ServerPlayer player, Pose pose) {
        if (player.getForcedPose() != pose) {
            player.setForcedPose(pose);
        }
    }

    /** Menzildeki en yakın serbest oyuncu; korunan rakip sayılmaz. */
    private static PlayerState nearest(PlayerState state, ServerPlayer player, List<PlayerState> here, Map<UUID, ServerPlayer> players, boolean friend) {
        PlayerState best = null;
        double distance = HELP * HELP;
        for (PlayerState other : here) {
            if (other == state || !other.alive() || (other.team() == state.team()) != friend || !friend && other.protection() > 0) {
                continue;
            }
            double each = players.get(other.id()).distanceToSqr(player);
            if (each <= distance) {
                distance = each;
                best = other;
            }
        }
        return best;
    }

    private void carried(Match match, PlayerState state, ServerPlayer player) {
        ServerPlayer carrier = state.carrier() == null ? null : game.server().getPlayerList().getPlayer(state.carrier());
        if (carrier == null) {
            return;
        }
        lie(player);
        pose(player, null);
        // Oyun oyuncuya binmeye izin vermez; esir her tick taşıyanın sırtına alınır, bakışı serbest kalır.
        Vec3 back = Vec3.directionFromRotation(0, carrier.getYRot()).scale(-0.6);
        player.setNoGravity(true);
        player.teleportTo(game.arena(), carrier.getX() + back.x, carrier.getY() + 0.4, carrier.getZ() + back.z, Set.of(Relative.X_ROT, Relative.Y_ROT), 0, 0, false);
        player.setDeltaMovement(Vec3.ZERO);
        TeamState team = match.team(match.player(carrier.getUUID()).team());
        BlockPos dungeon = Posts.pos(team, PostKind.DUNGEON);
        if (dungeon != null && carrier.position().distanceToSqr(Vec3.atCenterOf(dungeon)) <= PRISON_DOOR * PRISON_DOOR) {
            match.imprison(state.id());
        }
    }

    /** Sırttan yere iner. */
    void unload(ServerPlayer player) {
        player.setNoGravity(false);
        player.resetFallDistance();
    }

    private void captive(Match match, PlayerState state, ServerPlayer player, List<PlayerState> here, Map<UUID, ServerPlayer> players) {
        pose(player, null);
        player.clearFire();
        player.setAirSupply(player.getMaxAirSupply());
        BlockPos dungeon = Posts.pos(match.team(state.captor()), PostKind.DUNGEON);
        if (dungeon != null) {
            Vec3 cell = Vec3.atBottomCenterOf(dungeon.above());
            if (player.position().distanceToSqr(cell) > LEASH * LEASH) {
                Vec3 spot = Players.safeSpot(game.arena(), dungeon.getX(), dungeon.getY() + 1, dungeon.getZ(), dungeon.getY() + 4);
                player.teleportTo(game.arena(), spot.x, spot.y, spot.z, Set.of(), player.getYRot(), player.getXRot(), true);
                player.setDeltaMovement(Vec3.ZERO);
            }
        }
        PlayerState friend = nearest(state, player, here, players, true);
        match.attend(state.id(), friend == null ? null : friend.id(), match.helpTime(friend == null ? null : friend.id(), true), null, false);
    }

    // --- Jeneratör

    private void generators(Match match, List<PlayerState> here, Map<UUID, ServerPlayer> players) {
        for (TeamState team : match.teams()) {
            BlockPos pos = Posts.pos(team, PostKind.GENERATOR);
            if (pos == null) {
                continue;
            }
            UUID friend = null;
            for (PlayerState state : here) {
                if (state.alive() && state.protection() == 0 && state.team() == team.color() && near(players.get(state.id()), pos, HELP)) {
                    friend = state.id();
                }
            }
            // Rakip sabotajı artık yanında durarak değil, jeneratöre sol/sağ tıklayınca açılan 3 aşamalı mini oyunla yapılır.
            match.tendGenerator(team.color(), null, friend, match.fixTime(friend));
        }
    }

    /** Rakip jeneratöre sol/sağ tıklayınca 3 aşamalı devre kesme sabotaj mini oyununu açar. */
    public boolean tryStartSabotage(ServerPlayer player, BlockPos pos) {
        Match match = game.match();
        if (match == null || match.phase() != Phase.BATTLE || match.paused()) {
            return false;
        }
        PlayerState attacker = match.player(player.getUUID());
        if (attacker == null || !attacker.alive() || attacker.protection() > 0 || !near(player, pos, 4.5)) {
            return false;
        }
        for (TeamState team : match.teams()) {
            BlockPos genPos = Posts.pos(team, PostKind.GENERATOR);
            if (genPos == null || !genPos.equals(pos)) {
                continue;
            }
            if (team.color() == attacker.team()) {
                return false;
            }
            if (match.truceBetween(team.color(), attacker.team())) {
                return false;
            }
            if (team.generatorDown() > 0) {
                player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("kulesavasi.sabotage.already_down").withStyle(net.minecraft.ChatFormatting.GRAY));
                return true;
            }
            if (team.generatorSafe() > 0) {
                player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("kulesavasi.sabotage.protected").withStyle(net.minecraft.ChatFormatting.YELLOW));
                return true;
            }
            if (player.connection.hasChannel(com.cayadev.kulesavasi.net.SabotagePayload.Open.TYPE)) {
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, new com.cayadev.kulesavasi.net.SabotagePayload.Open(pos, team.color()));
            }
            return true;
        }
        return false;
    }

    /** 3/3 devre kesme mini oyunu tamamlanınca jeneratörü elektrik kıvılcımlarıyla anında bozar. */
    public void completeSabotage(ServerPlayer player, BlockPos pos) {
        Match match = game.match();
        if (match == null || match.phase() != Phase.BATTLE || !near(player, pos, 5.2)) {
            return;
        }
        for (TeamState team : match.teams()) {
            BlockPos genPos = Posts.pos(team, PostKind.GENERATOR);
            if (genPos != null && genPos.equals(pos)) {
                if (match.sabotageGenerator(team.color(), player.getUUID())) {
                    game.arena().sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
                            pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 28, 0.5, 0.5, 0.5, 0.18);
                    game.arena().playSound(null, pos, net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE.value(),
                            net.minecraft.sounds.SoundSource.BLOCKS, 1.2F, 1.5F);
                    player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("kulesavasi.sabotage.done").withStyle(net.minecraft.ChatFormatting.GREEN));
                }
                return;
            }
        }
    }

    /** Mini oyunda yanlış zamanlama: elektrik çarpma sesi + savunan takıma uyarı! */
    public void missSabotage(ServerPlayer player, BlockPos pos) {
        Match match = game.match();
        if (match == null || match.phase() != Phase.BATTLE) {
            return;
        }
        game.arena().sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
                pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 10, 0.35, 0.35, 0.35, 0.12);
        game.arena().playSound(null, pos, net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BASS.value(),
                net.minecraft.sounds.SoundSource.BLOCKS, 1.2F, 0.55F);
        for (TeamState team : match.teams()) {
            BlockPos genPos = Posts.pos(team, PostKind.GENERATOR);
            if (genPos != null && genPos.equals(pos)) {
                net.minecraft.network.chat.Component alert = net.minecraft.network.chat.Component.translatable("kulesavasi.sabotage.alert")
                        .withStyle(net.minecraft.ChatFormatting.RED, net.minecraft.ChatFormatting.BOLD);
                for (PlayerState member : match.players()) {
                    if (member.team() == team.color()) {
                        ServerPlayer defender = game.server().getPlayerList().getPlayer(member.id());
                        if (defender != null) {
                            defender.sendOverlayMessage(alert);
                        }
                    }
                }
                return;
            }
        }
    }

    // --- Yavaşlama ve durma

    private void limit(Match match, PlayerState state, ServerPlayer player) {
        double speed = state.alive() ? Math.min(game.traps().effects().slow(state.id()), game.guns().slow(match, state.id())) : 0;
        double jump = state.alive() && game.traps().effects().grounded(state.id()) ? -1 : 0;
        if (state.status() == PlayerState.Status.DOWNED || state.status() == PlayerState.Status.CARRIED || game.clones().controlling(state.id())) {
            // Klonunu yöneten oyuncunun bedeni olduğu yerde savunmasız durur.
            speed = -1;
            jump = -1;
        } else if (state.alive()) {
            if (match.carriedBy(state.id()) != null) {
                speed = Math.min(speed, -0.4);
            } else if (match.relicsOf(state.id()).stream().anyMatch(relic -> relic.kind() == Relic.Kind.BANNER)) {
                speed = Math.min(speed, -0.2);
                if (game.server().getTickCount() % 10 == 0) {
                    player.addEffect(new MobEffectInstance(MobEffects.GLOWING, 20, 0, true, false, true));
                }
            }
        }
        modify(player, Attributes.MOVEMENT_SPEED, speed);
        modify(player, Attributes.JUMP_STRENGTH, jump);
    }

    private static void modify(ServerPlayer player, net.minecraft.core.Holder<Attribute> attribute, double amount) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        AttributeModifier current = instance.getModifier(LIMIT);
        if (current == null ? amount == 0 : current.amount() == amount) {
            return;
        }
        instance.removeModifier(LIMIT);
        if (amount != 0) {
            instance.addTransientModifier(new AttributeModifier(LIMIT, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    /** Savaş dışında veya maçtan ayrılınca üstünde kısıt kalmaz. */
    void release(ServerPlayer player) {
        modify(player, Attributes.MOVEMENT_SPEED, 0);
        modify(player, Attributes.JUMP_STRENGTH, 0);
        pose(player, null);
        frozen.remove(player.getUUID());
        if (player.isNoGravity()) {
            player.setNoGravity(false);
        }
    }

    // --- Durdurma

    void freezeWorld(boolean freeze) {
        if (worldFrozen != freeze) {
            worldFrozen = freeze;
            game.server().tickRateManager().setFrozen(freeze);
        }
    }

    /** Durmuş maçta oyuncu yerinde kalır; açlığı, etkileri ve nefesi ilerlemez. */
    private void hold(ServerPlayer player) {
        Frozen kept = frozen.computeIfAbsent(player.getUUID(), id -> {
            player.closeContainer();
            return new Frozen(player.position(), player.getYRot(), player.getXRot(),
                    player.getActiveEffects().stream().map(MobEffectInstance::new).toList(), player.getFoodData().getFoodLevel(),
                    player.getFoodData().getSaturationLevel(), player.getAirSupply(), player.getRemainingFireTicks());
        });
        modify(player, Attributes.MOVEMENT_SPEED, -1);
        modify(player, Attributes.JUMP_STRENGTH, -1);
        player.setNoGravity(true);
        player.setRemainingFireTicks(0);
        player.setAirSupply(kept.air());
        if (player.isUsingItem()) {
            player.stopUsingItem();
        }
        if (!player.isSpectator() && !player.isPassenger() && player.position().distanceToSqr(kept.pos()) > 0.04) {
            player.teleportTo(game.arena(), kept.pos().x, kept.pos().y, kept.pos().z, Set.of(), player.getYRot(), player.getXRot(), true);
            player.setDeltaMovement(Vec3.ZERO);
        }
    }

    private void thaw(ServerPlayer player) {
        Frozen kept = frozen.remove(player.getUUID());
        if (kept == null) {
            return;
        }
        player.setNoGravity(false);
        player.removeAllEffects();
        kept.effects().forEach(effect -> player.addEffect(new MobEffectInstance(effect)));
        player.getFoodData().setFoodLevel(kept.food());
        player.getFoodData().setSaturation(kept.saturation());
        player.setRemainingFireTicks(kept.fire());
        player.setAirSupply(kept.air());
        player.resetFallDistance();
    }

    // --- Künye ve sancak

    private void relics(Match match, List<PlayerState> here, Map<UUID, ServerPlayer> players) {
        for (PlayerState state : here) {
            if (!state.alive()) {
                taking.remove(state.id());
                continue;
            }
            ServerPlayer player = players.get(state.id());
            boolean atBanner = false;
            for (Relic relic : List.copyOf(match.relics())) {
                if (relic.state() == Relic.State.DROPPED && player.position().distanceToSqr(relic.x(), relic.y(), relic.z()) <= PICK_UP * PICK_UP) {
                    match.touch(state.id(), relic);
                } else if (relic.state() == Relic.State.HOME && relic.owner() != state.team() && near(player, Posts.pos(match.team(relic.owner()), PostKind.BANNER), HELP)) {
                    atBanner = true;
                    if (taking.merge(state.id(), 1, Integer::sum) >= match.rules().bannerTake) {
                        match.touch(state.id(), relic);
                        taking.remove(state.id());
                    }
                }
            }
            if (!atBanner) {
                taking.remove(state.id());
            }
            if (!match.relicsOf(state.id()).isEmpty() && home(match, state, player)) {
                match.deliver(state.id());
            }
        }
    }

    /** Sancağı alma ilerlemesi, yüzde; almıyorsa -1. */
    public int takingPercent(Match match, UUID id) {
        Integer ticks = taking.get(id);
        return ticks == null ? -1 : 100 * ticks / Math.max(1, match.rules().bannerTake);
    }

    private static boolean near(ServerPlayer player, BlockPos pos, double distance) {
        return pos != null && player.position().distanceToSqr(Vec3.atBottomCenterOf(pos)) <= distance * distance;
    }

    /** Kendi sancak yerinin veya doğma yerinin yanı. */
    private boolean home(Match match, PlayerState state, ServerPlayer player) {
        TeamState team = match.team(state.team());
        return near(player, Posts.pos(team, PostKind.BANNER), DELIVER)
                || player.position().distanceToSqr(game.players().basePoint(match, state)) <= DELIVER * DELIVER;
    }

    /** Düştüğü yerin altındaki ilk zemin. */
    static Vec3 ground(ServerLevel level, Vec3 from, int bottomY) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(from).mutable();
        while (pos.getY() > bottomY && level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty()) {
            pos.move(0, -1, 0);
        }
        return new Vec3(from.x, pos.getY(), from.z);
    }

    private void showRelics(Match match) {
        visuals.entrySet().removeIf(entry -> {
            boolean gone = entry.getKey().state() != Relic.State.DROPPED || !match.relics().contains(entry.getKey());
            if (gone) {
                entry.getValue().discard();
            }
            return gone;
        });
        for (Relic relic : match.relics()) {
            if (relic.state() != Relic.State.DROPPED) {
                continue;
            }
            ItemEntity shown = visuals.get(relic);
            if (shown == null || shown.isRemoved()) {
                shown = new ItemEntity(game.arena(), relic.x(), relic.y() + 0.1, relic.z(), stack(relic));
                shown.setDeltaMovement(Vec3.ZERO);
                shown.setNeverPickUp();
                shown.setUnlimitedLifetime();
                shown.setNoGravity(true);
                shown.setPermanentlyInvulnerable(true);
                shown.setGlowingTag(true);
                shown.addTag(RELIC_TAG);
                game.arena().addFreshEntity(shown);
                visuals.put(relic, shown);
            }
        }
    }

    private static ItemStack stack(Relic relic) {
        ItemStack stack = new ItemStack(relic.kind() == Relic.Kind.TAG ? ModItems.DOG_TAG.get() : ModItems.TEAM_BANNER.get());
        stack.set(DataComponents.DYED_COLOR, new DyedItemColor(relic.owner().rgb()));
        return stack;
    }

    // --- Hedef Karakolu

    /** Şeridin ortası. */
    static Vec3 center(Match match) {
        double x = 0;
        double z = 0;
        for (int slot = 0; slot < match.layout().slots(); slot++) {
            Box area = match.layout().area(slot);
            x += (area.minX() + area.maxX() + 1) / 2.0;
            z += (area.minZ() + area.maxZ() + 1) / 2.0;
        }
        return new Vec3(x / match.layout().slots(), match.layout().groundY() + 1, z / match.layout().slots());
    }

    private void idle(Match match, List<PlayerState> here, Map<UUID, ServerPlayer> players) {
        double[] oc = match.layout().objectiveExactCenter();
        Vec3 center = new Vec3(oc[0], oc[1], oc[2]);
        double radius = 5.2;
        Set<TeamColor> standing = EnumSet.noneOf(TeamColor.class);
        List<ServerPlayer> inside = new ArrayList<>();
        for (PlayerState state : here) {
            ServerPlayer player = players.get(state.id());
            double dx = player.getX() - center.x;
            double dz = player.getZ() - center.z;
            if (state.alive() && dx * dx + dz * dz <= radius * radius && player.getY() >= center.y - 1 && player.getY() <= center.y + 6) {
                standing.add(state.team());
                inside.add(player);
            }
        }
        if (!match.idleOpen()) {
            // Karakol ayardan kapatıldıysa içeri giren bunu çubukta görür.
            for (ServerPlayer p : inside) {
                com.cayadev.kulesavasi.net.ModPayloads.markCapture(p, new com.cayadev.kulesavasi.net.CapturePayload(
                        true, com.cayadev.kulesavasi.net.CapturePayload.OBJECTIVE, 0, null, "", false, true, 0, false));
            }
            return;
        }
        TeamColor prevOwner = match.objectiveOwner();
        int earned = match.holdIdle(standing);
        TeamColor newOwner = match.objectiveOwner();
        if (newOwner != null && newOwner != prevOwner) {
            // Hedef Karakolu ele geçirildi! Yapıyı kazanan takımın rengine boya ve kutla.
            ArenaBuilder.paintObjectiveBunker(game.arena(), match.layout(), newOwner);
            game.arena().playSound(null, BlockPos.containing(center), net.minecraft.sounds.SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,
                    net.minecraft.sounds.SoundSource.BLOCKS, 1.4F, 1.0F);
            DustParticleOptions burst = new DustParticleOptions(newOwner.rgb(), 1.8F);
            for (int i = 0; i < 28; i++) {
                double angle = Math.PI * 2 * i / 28;
                game.arena().sendParticles(burst, center.x + Math.cos(angle) * 3.5, center.y + 1.5, center.z + Math.sin(angle) * 3.5, 2, 0.2, 0.8, 0.2, 0.04);
            }
            game.broadcast(net.minecraft.network.chat.Component.translatable(earned > 0 ? "kulesavasi.objective.captured" : "kulesavasi.objective.captured.plain",
                    GameService.teamName(match.team(newOwner)), earned).withColor(newOwner.rgb()));
        }
        int now = game.server().getTickCount();
        int pct = match.rules().idleHold <= 0 ? 0 : Math.clamp((int) Math.round(match.idleTicks() * 100.0 / match.rules().idleHold), 0, 100);
        boolean owned = newOwner != null && (match.idleHolder() == null || match.idleHolder() == newOwner) && !match.idleContested();
        TeamColor holder = match.idleHolder() != null ? match.idleHolder() : newOwner;
        int barPct = owned ? 100 : pct;
        String holderName = holder == null ? "" : GameService.teamName(match.team(holder)).getString();
        for (ServerPlayer p : inside) {
            com.cayadev.kulesavasi.net.ModPayloads.markCapture(p, new com.cayadev.kulesavasi.net.CapturePayload(
                    true, com.cayadev.kulesavasi.net.CapturePayload.OBJECTIVE, barPct, holder, holderName, match.idleContested(), false, 0, owned));
        }
        if (now % 10 == 0) {
            int color = match.idleContested() ? 0xFF4040 : holder == null ? 0xFFFFFF : holder.rgb();
            DustParticleOptions dust = new DustParticleOptions(color, 1.5F);
            for (int i = 0; i < 20; i++) {
                double angle = Math.PI * 2 * i / 20;
                game.arena().sendParticles(dust, center.x + Math.cos(angle) * 3.2, center.y + 0.3, center.z + Math.sin(angle) * 3.2, 1, 0, 0, 0, 0);
            }
            for (int i = 0; i < 8; i++) {
                game.arena().sendParticles(dust, center.x, center.y + i, center.z, 1, 0, 0, 0, 0);
            }
        }
    }

    // --- Temizlik

    private void clear() {
        anchors.clear();
        taking.clear();
        visuals.values().forEach(Entity::discard);
        visuals.clear();
    }

    void forget(UUID player) {
        frozen.remove(player);
        anchors.remove(player);
        taking.remove(player);
    }
}
