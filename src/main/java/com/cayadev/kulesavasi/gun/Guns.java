package com.cayadev.kulesavasi.gun;

import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.Relic;
import com.cayadev.kulesavasi.core.Stat;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.gun.BulletShield;
import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.item.ModComponents;
import com.cayadev.kulesavasi.item.ModItems;
import com.cayadev.kulesavasi.war.RepairKits;
import com.cayadev.kulesavasi.item.ModSounds;
import com.cayadev.kulesavasi.net.GlowPayload;
import com.cayadev.kulesavasi.net.GunPayload;
import com.cayadev.kulesavasi.net.PagePayload;
import com.cayadev.kulesavasi.rules.Hands;
import com.cayadev.kulesavasi.rules.WorldGuard;
import com.cayadev.kulesavasi.trap.Traps;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** Silahlar ve mermi kalkanı. Atış, menzil, mermi ve isabet yalnız sunucuda hesaplanır. */
public final class Guns {
    public static final int SPECIAL_WAIT = 500;
    private static final int RAPID = 60;
    private static final int BREAK_GLOW = 80;
    private static final int SNIPER_MARK = 100;
    private static final int LONG_MARK = 200;
    /** Gecikmeyi karşılamak için saklanan geçmiş, tick. */
    private static final int HISTORY = 12;
    private static final int PELLETS = 7;
    private static final DustParticleOptions TRACER = new DustParticleOptions(0xFFE9B0, 0.5F);

    /** Bir oyuncunun elindeki işler; can değişse de sürer, sunucu kapanınca baştan başlar. */
    private static final class Hand {
        final BulletShield shield = new BulletShield();
        final Map<Gun, Long> special = new EnumMap<>(Gun.class);
        final ArrayDeque<AABB> past = new ArrayDeque<>();
        long nextShot;
        long rapidUntil;
        boolean longMark;
        Gun reloading;
        int slot;
        long reloadStart;
        long reloadEnd;
        int hits;
        int headshots;
        boolean ads;
        GunPayload sent;
        List<Integer> glow = List.of();
    }

    /** İsabet alabilecek başka hedefler: klonlar. */
    public interface Target {
        AABB box();

        TeamColor team();

        void shot(ServerPlayer shooter, double damage);
    }

    /** @param entity klonun varlık numarası; oyuncuda -1, numarası değişebilir */
    private record Mark(UUID who, int entity, long until) {
    }

    private final GameService game;
    private final Map<UUID, Hand> hands = new HashMap<>();
    private final Map<TeamColor, List<Mark>> marks = new EnumMap<>(TeamColor.class);
    private final List<java.util.function.Supplier<List<? extends Target>>> targets = new ArrayList<>();
    private String match = "";

    public Guns(GameService game) {
        this.game = game;
    }

    public void addTargets(java.util.function.Supplier<List<? extends Target>> source) {
        targets.add(source);
    }

    private Hand hand(UUID id) {
        return hands.computeIfAbsent(id, key -> new Hand());
    }

    private static boolean active(Match match) {
        return match != null && match.rules().guns && match.phase() == Phase.BATTLE;
    }

    public void setAds(ServerPlayer player, boolean ads) {
        hand(player.getUUID()).ads = ads;
    }

    public BulletShield shield(UUID id) {
        return hand(id).shield;
    }

    /** Kalkanı yeni kırılanın veya nişan (ADS) alanın yavaşlaması. */
    public double slow(Match match, UUID id) {
        if (stunned(match, id)) {
            return -0.3;
        }
        Hand hand = hands.get(id);
        return hand != null && active(match) && hand.ads ? -0.22 : 0;
    }

    public boolean stunned(Match match, UUID id) {
        Hand hand = hands.get(id);
        return hand != null && active(match) && hand.shield.stunned(match.clock());
    }

    // --- Dağıtım

    public static boolean isGear(ItemStack stack) {
        return ModItems.isWarGear(stack);
    }

    /** Yapım aşamasında özel TNT depolanması kapalıysa oyuncudaki özel TNT eşyalarını temizler. */
    public static void stripSpecialTnt(ServerPlayer player) {
        boolean removed = false;
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack st = inventory.getItem(i);
            if (st.getItem() instanceof net.minecraft.world.item.BlockItem bi && bi.getBlock() instanceof com.cayadev.kulesavasi.trap.BlastBlock) {
                inventory.setItem(i, ItemStack.EMPTY);
                removed = true;
            }
        }
        ItemStack carried = player.containerMenu.getCarried();
        if (carried.getItem() instanceof net.minecraft.world.item.BlockItem bi && bi.getBlock() instanceof com.cayadev.kulesavasi.trap.BlastBlock) {
            player.containerMenu.setCarried(ItemStack.EMPTY);
            removed = true;
        }
        if (removed) {
            player.sendOverlayMessage(Component.translatable("kulesavasi.rule.special_tnt_build_banned").withStyle(ChatFormatting.RED));
        }
    }

    public static void strip(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (isGear(inventory.getItem(i)) && stripKit(inventory.getItem(i))) {
                inventory.setItem(i, ItemStack.EMPTY);
            }
        }
        if (isGear(player.containerMenu.getCarried()) && stripKit(player.containerMenu.getCarried())) {
            player.containerMenu.setCarried(ItemStack.EMPTY);
        }
    }

    /** Savaşta atölyeden alınan onarım kiti rauntlar arasında oyuncunun üstünde kalır. */
    private static boolean stripKit(ItemStack stack) {
        return !RepairKits.isKit(stack) || com.cayadev.kulesavasi.core.RepairKitRules.stripAtBattleStart(RepairKits.isWarKit(stack));
    }

    /** Yapım/tamir aşamasında onarım kiti hariç savaş eşyalarını temizler. */
    public static void stripForBuild(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack st = inventory.getItem(i);
            if (isGear(st) && !st.is(ModItems.REPAIR_KIT.get())) {
                inventory.setItem(i, ItemStack.EMPTY);
            }
        }
        ItemStack carried = player.containerMenu.getCarried();
        if (isGear(carried) && !carried.is(ModItems.REPAIR_KIT.get())) {
            player.containerMenu.setCarried(ItemStack.EMPTY);
        }
    }

    private void deal(Match match, PlayerState state, ServerPlayer player) {
        if (state.dead() || !state.dealGuns(match.round())) {
            return;
        }
        strip(player);
        if (match.rules().clones) {
            // Raunt başına bir klon bedava.
            give(player, new ItemStack(ModItems.CLONE.get()));
        }
        if (!match.rules().guns) {
            return;
        }
        for (Gun gun : List.of(Gun.PISTOL, state.gun())) {
            give(player, loaded(gun));
        }
        give(player, new ItemStack(ModItems.CLIP.get(), match.rules().clipsStart));
        player.sendSystemMessage(Component.translatable("kulesavasi.gun.dealt", new ItemStack(ModItems.gun(state.gun())).getHoverName(), match.rules().clipsStart).withStyle(ChatFormatting.GOLD));
    }

    public static ItemStack loaded(Gun gun) {
        ItemStack stack = new ItemStack(ModItems.gun(gun));
        stack.set(ModComponents.LOADED.get(), gun.clip());
        return stack;
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        if (!stack.isEmpty()) {
            player.getInventory().placeItemBackInInventory(stack, net.minecraft.util.Prediction.SERVER_ONLY);
        }
    }

    /** Mermi rafından alma. */
    public void rack(ServerPlayer player) {
        Match match = game.match();
        PlayerState state = match == null ? null : match.player(player.getUUID());
        if (!active(match) || state == null || !state.alive() || !Hands.tied(player).allowed()) {
            return;
        }
        int taken = state.takeRack();
        give(player, new ItemStack(ModItems.CLIP.get(), taken));
        player.sendOverlayMessage(Component.translatable(taken > 0 ? "kulesavasi.gun.rack" : "kulesavasi.gun.rack_empty", taken));
        if (taken > 0) {
            sound(player.level(), player.position(), ModSounds.RELOAD.get(), 1, 1.2F);
        }
    }

    // --- Her tick

    public void tick(Match match) {
        if (!this.match.equals(match.id() + match.round())) {
            this.match = match.id() + match.round();
            hands.clear();
            marks.clear();
        }
        boolean on = active(match);
        for (PlayerState state : match.players()) {
            ServerPlayer player = game.server().getPlayerList().getPlayer(state.id());
            if (player == null) {
                continue;
            }
            boolean arena = WorldGuard.isArena(player.level());
            if (arena && match.phase() == Phase.BUILD && game.server().getTickCount() % 10 == 0) {
                stripForBuild(player);
                if (com.cayadev.kulesavasi.core.RuleEngine.isSpecialTntBlocked(match.phase(), match.rules().specialTntInBuild)) {
                    stripSpecialTnt(player);
                }
            } else if (arena && (match.phase() == Phase.OPENING || match.phase() == Phase.BATTLE)) {
                deal(match, state, player);
            }
            Hand hand = hand(state.id());
            if (on && arena) {
                if (!match.paused()) {
                    hand.shield.tick(match.clock());
                    reload(match, hand, player);
                    if (state.alive()) {
                        give(player, new ItemStack(ModItems.CLIP.get(), state.takeBonusClips()));
                    }
                }
                hand.past.addFirst(player.getBoundingBox());
                while (hand.past.size() > HISTORY) {
                    hand.past.removeLast();
                }
            } else {
                hand.past.clear();
            }
            send(match, state, player, hand, on && arena);
        }
        marks.values().forEach(list -> list.removeIf(mark -> mark.until() <= match.clock()));
    }

    private void send(Match match, PlayerState state, ServerPlayer player, Hand hand, boolean on) {
        if (!player.connection.hasChannel(GunPayload.TYPE)) {
            return;
        }
        GunPayload next = GunPayload.OFF;
        if (on && state.alive()) {
            ItemStack stack = player.getMainHandItem();
            Gun gun = GunItem.of(stack);
            long clock = match.clock();
            int progress = hand.reloading == null ? -1 : (int) (100 * (clock - hand.reloadStart) / Math.max(1, hand.reloadEnd - hand.reloadStart));
            int wait = gun == null ? 0 : (int) Math.max(0, (hand.special.getOrDefault(gun, 0L) - clock + 19) / 20);
            next = new GunPayload(true, (int) Math.ceil(hand.shield.points()), (hand.shield.downFor(clock) + 19) / 20, gun == null ? -1 : GunItem.loaded(stack),
                    gun == null ? 0 : gun.clip(), player.getInventory().countItem(ModItems.CLIP.get()), progress < 0 ? -1 : progress / 5 * 5, wait, hand.hits, hand.headshots);
        }
        if (!next.equals(hand.sent)) {
            hand.sent = next;
            PacketDistributor.sendToPlayer(player, next);
        }
        List<Integer> glow = new ArrayList<>();
        for (Mark mark : marks.getOrDefault(state.team(), List.of())) {
            ServerPlayer seen = game.server().getPlayerList().getPlayer(mark.who());
            int id = mark.entity() >= 0 ? mark.entity() : seen == null ? -1 : seen.getId();
            if (on && id >= 0 && !glow.contains(id)) {
                glow.add(id);
            }
        }
        if (!glow.equals(hand.glow)) {
            hand.glow = glow;
            PacketDistributor.sendToPlayer(player, new GlowPayload(glow));
        }
    }

    /** Takımın duvar arkasından gördüğü rakip; isim yazmaz. */
    public void mark(Match match, TeamColor seer, UUID who, int time) {
        marks.computeIfAbsent(seer, key -> new ArrayList<>()).add(new Mark(who, -1, match.clock() + time));
    }

    public void markEntity(Match match, TeamColor seer, UUID who, int entity, int time) {
        marks.computeIfAbsent(seer, key -> new ArrayList<>()).add(new Mark(who, entity, match.clock() + time));
    }

    public boolean marked(TeamColor seer, UUID who) {
        return marks.getOrDefault(seer, List.of()).stream().anyMatch(mark -> mark.who().equals(who));
    }

    // --- Doldurma

    public void reload(ServerPlayer player) {
        Match match = game.match();
        ItemStack stack = player.getMainHandItem();
        Gun gun = GunItem.of(stack);
        if (!active(match) || gun == null || !Hands.tied(player).allowed() || GunItem.loaded(stack) >= gun.clip()) {
            return;
        }
        Hand hand = hand(player.getUUID());
        if (hand.reloading != null) {
            return;
        }
        if (player.getInventory().countItem(ModItems.CLIP.get()) == 0) {
            player.sendOverlayMessage(Component.translatable("kulesavasi.gun.no_clips").withStyle(ChatFormatting.RED));
            return;
        }
        hand.reloading = gun;
        hand.slot = player.getInventory().getSelectedSlot();
        hand.reloadStart = match.clock();
        hand.reloadEnd = match.clock() + gun.reload(GunItem.loaded(stack));
        sound(player.level(), player.position(), ModSounds.RELOAD.get(), 0.7F, 1);
    }

    private void reload(Match match, Hand hand, ServerPlayer player) {
        if (hand.reloading == null) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (GunItem.of(stack) != hand.reloading || player.getInventory().getSelectedSlot() != hand.slot || !Hands.tied(player).allowed()) {
            hand.reloading = null;
            return;
        }
        if (match.clock() < hand.reloadEnd) {
            return;
        }
        hand.reloading = null;
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i).is(ModItems.CLIP.get())) {
                inventory.removeItem(i, 1);
                stack.set(ModComponents.LOADED.get(), GunItem.of(stack).clip());
                sound(player.level(), player.position(), ModSounds.RELOAD.get(), 0.7F, 1.4F);
                return;
            }
        }
    }

    // --- Özel atış

    public void special(ServerPlayer player) {
        Match match = game.match();
        Gun gun = GunItem.of(player.getMainHandItem());
        PlayerState state = match == null ? null : match.player(player.getUUID());
        if (!active(match) || gun == null || state == null || !Hands.tied(player).allowed()) {
            return;
        }
        Hand hand = hand(player.getUUID());
        if (match.clock() < hand.special.getOrDefault(gun, 0L)) {
            return;
        }
        if (gun == Gun.PISTOL || gun == Gun.SHOTGUN) {
            boolean loaded = match.carriedBy(player.getUUID()) != null || match.relicsOf(player.getUUID()).stream().anyMatch(relic -> relic.kind() == Relic.Kind.BANNER);
            if (loaded || game.traps().effects().grounded(player.getUUID()) || hand.shield.stunned(match.clock())) {
                player.sendOverlayMessage(Component.translatable("kulesavasi.gun.cannot_move"));
                return;
            }
            Vec3 look = Vec3.directionFromRotation(0, player.getYRot());
            Vec3 push = gun == Gun.PISTOL ? look.scale(1.15).add(0, 0.15, 0) : look.scale(-0.75).add(0, 0.35, 0);
            player.setDeltaMovement(push);
            player.syncVelocity = true;
            player.level().sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.2, player.getZ(), 8, 0.2, 0.1, 0.2, 0.02);
        } else if (gun == Gun.RIFLE) {
            hand.rapidUntil = match.clock() + RAPID;
        } else {
            hand.longMark = true;
        }
        hand.special.put(gun, match.clock() + SPECIAL_WAIT);
        player.sendOverlayMessage(Component.translatable("kulesavasi.gun." + gun.key() + ".used").withStyle(ChatFormatting.AQUA));
    }

    // --- Atış

    public void shoot(ServerPlayer player) {
        Match match = game.match();
        PlayerState state = match == null ? null : match.player(player.getUUID());
        ItemStack stack = player.getMainHandItem();
        Gun gun = GunItem.of(stack);
        if (!active(match) || state == null || gun == null || !WorldGuard.isArena(player.level()) || !Hands.tied(player).allowed()
                || game.war().grapples().climbing(player.getUUID())) {
            return;
        }
        Hand hand = hand(player.getUUID());
        long clock = match.clock();
        // Basılı tutulan tuş dört tickte bir gelir; seri silahta iki tick erken atış sonrakinden düşülür, ortalama hız aynı kalır.
        if (hand.reloading != null || clock < hand.nextShot - (gun.interval() < 20 ? 2 : 0)) {
            return;
        }
        int left = GunItem.loaded(stack);
        if (left <= 0) {
            sound(player.level(), player.position(), ModSounds.EMPTY.get(), 0.5F, 1);
            hand.nextShot = clock + 10;
            reload(player);
            return;
        }
        int interval = gun == Gun.RIFLE && clock < hand.rapidUntil ? gun.interval() / 2 : gun.interval();
        hand.nextShot = Math.max(clock, hand.nextShot) + interval;
        stack.set(ModComponents.LOADED.get(), left - 1);
        match.strike(player.getUUID());
        Traps.noise(player);
        fire(match, state, player, gun, hand);
    }

    private void fire(Match match, PlayerState state, ServerPlayer player, Gun gun, Hand hand) {
        ServerLevel level = player.level();
        Vec3 eye = player.getEyePosition();
        boolean aiming = hand.ads || player.isShiftKeyDown();
        double spread = aiming ? gun.adsSpread()
                : player.isSprinting() ? gun.spread() * 2.2
                : !player.onGround() ? gun.spread() * 1.4 : gun.spread();
        player.setSprinting(player.isSprinting() && gun == Gun.PISTOL);
        sound(level, eye, ModSounds.of(gun), gun == Gun.SNIPER ? 7 : 4, 0.96F + level.getRandom().nextFloat() * 0.08F);
        // Zengin namlu alevi patlaması ve pirinç kovan fırlatma efekti.
        Vec3 look = Vec3.directionFromRotation(player.getXRot(), player.getYRot());
        Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 muzzle = eye.add(look.scale(0.95)).add(right.scale(aiming ? 0.02 : 0.22)).add(0, -0.10, 0);
        level.sendParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, gun == Gun.SHOTGUN ? 6 : 3, 0.05, 0.05, 0.05, 0.03);
        level.sendParticles(new DustParticleOptions(0xFFAE34, 0.75F), muzzle.x, muzzle.y, muzzle.z, 2, 0.04, 0.04, 0.04, 0.02);
        level.sendParticles(new DustParticleOptions(0xE8C252, 0.55F), muzzle.x + right.x * 0.20, muzzle.y - 0.02, muzzle.z + right.z * 0.20, 2, 0.06, 0.08, 0.06, 0.09);
        int back = Math.clamp(player.connection.latency() / 50 + 1, 0, HISTORY - 1);
        List<UUID> struck = new ArrayList<>();
        List<Target> others = new ArrayList<>();
        for (int i = 0; i < (gun == Gun.SHOTGUN ? PELLETS : 1); i++) {
            double yaw = spread == 0 || gun == Gun.SHOTGUN && i == 0 ? 0 : (level.getRandom().nextDouble() * 2 - 1) * spread;
            double pitch = spread == 0 || gun == Gun.SHOTGUN && i == 0 ? 0 : (level.getRandom().nextDouble() * 2 - 1) * spread;
            Vec3 direction = Vec3.directionFromRotation((float) (player.getXRot() + pitch), (float) (player.getYRot() + yaw));
            Vec3 end = eye.add(direction.scale(gun.range()));
            BlockHitResult wall = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            end = wall.getType() == HitResult.Type.MISS ? end : wall.getLocation();
            double nearest = eye.distanceToSqr(end);
            UUID victim = null;
            boolean headshot = false;
            Target other = null;
            for (PlayerState enemy : match.players()) {
                Hand target = hands.get(enemy.id());
                if (enemy.team() == state.team() || !enemy.alive() || target == null || target.past.isEmpty()) {
                    continue;
                }
                AABB box = List.copyOf(target.past).get(Math.min(back, target.past.size() - 1)).inflate(0.1);
                var hitPos = box.contains(eye) ? java.util.Optional.of(eye) : box.clip(eye, end);
                if (hitPos.isPresent()) {
                    double distance = eye.distanceToSqr(hitPos.get());
                    if (distance < nearest) {
                        nearest = distance;
                        victim = enemy.id();
                        double headThreshold = box.minY + (box.maxY - box.minY) * 0.72;
                        headshot = hitPos.get().y >= headThreshold;
                    }
                }
            }
            for (var source : targets) {
                for (Target each : source.get()) {
                    double distance = each.team() == state.team() ? Double.MAX_VALUE : each.box().clip(eye, end).map(eye::distanceToSqr).orElse(Double.MAX_VALUE);
                    if (distance < nearest) {
                        nearest = distance;
                        victim = null;
                        other = each;
                    }
                }
            }
            Vec3 stop = eye.add(direction.scale(Math.sqrt(nearest)));
            trace(level, muzzle, stop, victim != null || other != null || wall.getType() == HitResult.Type.MISS);
            if (victim != null && !struck.contains(victim)) {
                struck.add(victim);
                hit(match, state, player, gun, hand, victim, eye.distanceTo(stop), direction, headshot);
            } else if (other != null && !others.contains(other)) {
                others.add(other);
                hand.hits++;
                other.shot(player, gun.damage(eye.distanceTo(stop)));
            }
        }
    }

    private static void trace(ServerLevel level, Vec3 start, Vec3 stop, boolean soft) {
        Vec3 path = stop.subtract(start);
        double length = path.length();
        if (length < 0.2) {
            return;
        }
        Vec3 step = path.normalize();
        level.sendParticles(ParticleTypes.SMOKE, start.x, start.y, start.z, 1, 0.02, 0.02, 0.02, 0.01);
        for (double at = 1.2; at < length; at += Math.max(1.3, length / 22)) {
            level.sendParticles(TRACER, start.x + step.x * at, start.y + step.y * at, start.z + step.z * at, 1, 0, 0, 0, 0);
        }
        if (!soft) {
            level.sendParticles(ParticleTypes.CRIT, stop.x, stop.y, stop.z, 6, 0.08, 0.08, 0.08, 0.15);
            level.sendParticles(new DustParticleOptions(0xD8D4CC, 0.7F), stop.x, stop.y, stop.z, 4, 0.08, 0.08, 0.08, 0.04);
            level.sendParticles(ParticleTypes.SMOKE, stop.x, stop.y, stop.z, 2, 0.05, 0.05, 0.05, 0.02);
        }
    }

    private void hit(Match match, PlayerState state, ServerPlayer shooter, Gun gun, Hand hand, UUID victimId, double distance, Vec3 direction, boolean headshot) {
        ServerPlayer victim = game.server().getPlayerList().getPlayer(victimId);
        if (victim == null || !match.damageAllowed(victimId, shooter.getUUID())) {
            return;
        }
        ServerLevel level = victim.level();
        long clock = match.clock();
        hand.hits++;
        if (headshot) {
            hand.headshots++;
        }
        game.struck(victimId, shooter.getUUID());
        game.clones().bodyHurt(victimId);
        BulletShield shield = hand(victimId).shield;
        double shieldDmg = gun.damage(distance) * (headshot ? BulletShield.HEADSHOT_MULTIPLIER : 1.0);
        BulletShield.Hit result = shield.hit(clock, shieldDmg);
        if (gun == Gun.SNIPER) {
            mark(match, state.team(), victimId, hand.longMark ? LONG_MARK : SNIPER_MARK);
            hand.longMark = false;
        }
        double push = gun == Gun.SHOTGUN && distance < Gun.NEAR ? 0.65 : result == BulletShield.Hit.HEALTH ? 0.12 : 0;
        if (push > 0) {
            victim.push(direction.x * push, 0.08, direction.z * push);
            victim.syncVelocity = true;
        }
        if (result == BulletShield.Hit.SHIELD) {
            // Iris uyumlu temiz taktik enerji kalkanı parıltı halkası.
            int shieldColor = shield.points() > 30 ? 0x38D4FF : 0xFF9C38;
            DustParticleOptions shimmer = new DustParticleOptions(shieldColor, 0.9F);
            for (int i = 0; i < 8; i++) {
                double ang = Math.PI * 2 * i / 8;
                level.sendParticles(shimmer, victim.getX() + Math.cos(ang) * 0.55, victim.getY() + 1.05, victim.getZ() + Math.sin(ang) * 0.55, 1, 0, 0.05, 0, 0);
            }
            sound(level, victim.position(), ModSounds.SHIELD_HIT.get(), 1.0F, headshot ? 1.35F : 1.05F);
            return;
        }
        if (result == BulletShield.Hit.HEALTH) {
            // Kalkan kırık: dengeli öldürücü can hasarı!
            float dmg = gun.healthDamage(distance, headshot);
            dealLethalDamage(level, victim, shooter, dmg);
            level.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY() + (headshot ? 1.6 : 1.0), victim.getZ(), headshot ? 10 : 5, 0.25, 0.25, 0.25, 0.12);
            sound(level, victim.position(), ModSounds.SHIELD_HIT.get(), 0.9F, headshot ? 1.6F : 0.85F);
            return;
        }
        // Kalkan kırıldı!
        sound(level, victim.position(), ModSounds.SHIELD_BREAK.get(), 2.8F, 1.0F);
        DustParticleOptions shatter = new DustParticleOptions(0x55E0FF, 1.2F);
        for (int i = 0; i < 16; i++) {
            double ang = Math.PI * 2 * i / 16;
            level.sendParticles(shatter, victim.getX() + Math.cos(ang) * 0.7, victim.getY() + 1.0, victim.getZ() + Math.sin(ang) * 0.7, 2, 0.1, 0.35, 0.1, 0.05);
        }
        dealLethalDamage(level, victim, shooter, BulletShield.breakDamage());
        mark(match, state.team(), victimId, BREAK_GLOW);
        state.count(Stat.SHIELDS, 1);
        ItemStack held = shooter.getMainHandItem();
        if (GunItem.of(held) == gun) {
            held.set(ModComponents.LOADED.get(), gun.clip());
        }
        shooter.sendOverlayMessage(Component.translatable("kulesavasi.gun.broke").withStyle(ChatFormatting.GREEN));
        victim.sendOverlayMessage(Component.translatable("kulesavasi.gun.broken").withStyle(ChatFormatting.RED));
    }

    /** Kalkan kırıldıktan sonra uygulanan dengeli ve öldürücü silah hasarı (3 kalp sınırı yok). */
    private static void dealLethalDamage(ServerLevel level, ServerPlayer victim, ServerPlayer shooter, float amount) {
        if (amount <= 0) {
            return;
        }
        if (Hands.goldenApple(victim.getUseItem())) {
            victim.stopUsingItem();
        }
        victim.hurtServer(level, level.damageSources().thrown(shooter, shooter), amount);
        for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
            ItemStack armor = victim.getItemBySlot(slot);
            if (armor.isDamageableItem()) {
                armor.setDamageValue(Math.min(armor.getMaxDamage() - 1, armor.getDamageValue() + Math.max(1, armor.getMaxDamage() / 120)));
            }
        }
    }

    private static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    // --- Menü

    public static PagePayload page(GameService game, ServerPlayer player, boolean open) {
        Match match = game.match();
        PlayerState state = match == null ? null : match.player(player.getUUID());
        if (state == null) {
            return null;
        }
        List<PagePayload.Entry> buttons = new ArrayList<>();
        boolean choosing = match.phase() == Phase.BUILD || match.phase() == Phase.COUNTDOWN;
        for (Gun gun : Gun.values()) {
            if (gun.primary()) {
                boolean taken = gun == Gun.SNIPER && match.members(state.team()).stream().anyMatch(mate -> mate != state && mate.gun() == Gun.SNIPER);
                Component label = new ItemStack(ModItems.gun(gun)).getHoverName().copy().withStyle(state.gun() == gun ? ChatFormatting.GREEN : taken ? ChatFormatting.DARK_GRAY : ChatFormatting.WHITE);
                buttons.add(new PagePayload.Entry(label, "silah " + gun.key(), "kulesavasi:gun_" + gun.key(), Component.translatable("kulesavasi.gun." + gun.key() + ".hint"),
                        choosing && !taken && state.gun() != gun, false));
            }
        }
        List<Component> text = List.of(Component.translatable("kulesavasi.gun.page.1", match.rules().clipsStart), Component.translatable("kulesavasi.gun.page.2"),
                Component.translatable("kulesavasi.gun.page.3"), Component.translatable("kulesavasi.gun.page.4"));
        return new PagePayload("silahlar", Component.translatable("kulesavasi.menu.page.silahlar"), text, buttons, 1, open);
    }

    public void forget(UUID id) {
        Hand hand = hands.get(id);
        if (hand != null) {
            hand.sent = null;
            hand.glow = List.of();
        }
    }

    /** Ölen veya yere düşenin işareti kalkar. */
    public void clearMarks(UUID who) {
        marks.values().forEach(list -> list.removeIf(mark -> mark.who().equals(who)));
    }
}
