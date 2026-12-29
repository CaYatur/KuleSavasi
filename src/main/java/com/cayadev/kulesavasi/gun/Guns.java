package com.cayadev.kulesavasi.gun;

import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.Relic;
import com.cayadev.kulesavasi.core.Stat;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.gun.Attachment.Mag;
import com.cayadev.kulesavasi.core.gun.Attachment.Muzzle;
import com.cayadev.kulesavasi.core.gun.Attachment.Optic;
import com.cayadev.kulesavasi.core.gun.Attachment.Underbarrel;
import com.cayadev.kulesavasi.core.gun.BallisticsMath.HitZone;
import com.cayadev.kulesavasi.core.gun.BulletShield;
import com.cayadev.kulesavasi.core.gun.FireClock;
import com.cayadev.kulesavasi.core.gun.FireMode;
import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.core.gun.AmmoRules;
import com.cayadev.kulesavasi.core.gun.GunState;
import com.cayadev.kulesavasi.core.gun.ReloadTimeline;
import com.cayadev.kulesavasi.core.gun.SpreadModel;
import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.item.ModItems;
import com.cayadev.kulesavasi.item.ModSounds;
import com.cayadev.kulesavasi.net.CombatEventPayload;
import com.cayadev.kulesavasi.net.GlowPayload;
import com.cayadev.kulesavasi.net.GunPayload;
import com.cayadev.kulesavasi.net.PagePayload;
import com.cayadev.kulesavasi.rules.Hands;
import com.cayadev.kulesavasi.rules.WorldGuard;
import com.cayadev.kulesavasi.trap.Traps;
import com.cayadev.kulesavasi.war.RepairKits;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Sunucudaki silah motoru: atış, sapma, isabet, doldurma, kalkan ve cephane.
 *
 * <p>0.10.0: Her silahın kendi atış saati var ({@link FireClock}), sapma istemcideki nişangâhla aynı hesaptan
 * ({@link SpreadModel}) çıkar, mermi hasarı darbe sonrası korumaya takılmaz, saçmalar ayrı ayrı sayılır. Atış sesi,
 * namlu alevi, mermi izi ve çarpma etkileri istemcide üretilir; sunucu yalnız olayı bildirir.
 */
public final class Guns {
    public static final int SPECIAL_WAIT = 500;
    private static final int RAPID = 60;
    private static final int BREAK_GLOW = 80;
    private static final int SNIPER_MARK = 100;
    private static final int LONG_MARK = 200;
    private static final int HISTORY = 12;

    private record LastWeaponHit(UUID attacker, String weaponKey, boolean headshot, long atTick) {
    }

    private static final class Hand {
        final BulletShield shield = new BulletShield();
        final Map<Gun, Long> special = new EnumMap<>(Gun.class);
        final ArrayDeque<AABB> past = new ArrayDeque<>();
        final Map<Gun, FireClock> clocks = new EnumMap<>(Gun.class);
        int burstRemaining;
        double burstNext;
        long toldAt = Long.MIN_VALUE;
        long rapidUntil;
        boolean longMark;
        Gun reloading;
        boolean tacticalReload;
        int slot;
        long reloadStart;
        long reloadEnd;
        long lastDryFire = Long.MIN_VALUE;
        long nextShellTick;
        int reloadStage;
        /** Açılmış fişek kutusunda kalan fişek. */
        int shellCredit;
        double bloom;
        double speed;
        Vec3 lastPos;
        long adsSince;
        int hits;
        int headshots;
        boolean ads;
        int multiKillCount;
        long lastKillTick;
        GunPayload sent;
        List<Integer> glow = List.of();

        FireClock clock(Gun gun) {
            return clocks.computeIfAbsent(gun, key -> FireClock.server());
        }
    }

    /** Bir atışın tek hedefe değen bütün mermileri. */
    private static final class Strike {
        double shield;
        double health;
        double distance;
        int hits;
        int heads;
        int limbs;
        Vec3 direction;

        void add(Gun gun, double distance, HitZone zone, double penetration, Vec3 direction) {
            shield += com.cayadev.kulesavasi.core.gun.DamageTable.shield(gun, distance, zone) * penetration;
            health += com.cayadev.kulesavasi.core.gun.DamageTable.health(gun, distance, zone) * penetration;
            this.distance = distance;
            this.direction = direction;
            hits++;
            if (zone == HitZone.HEAD) {
                heads++;
            } else if (zone == HitZone.LIMB) {
                limbs++;
            }
        }

        HitZone zone() {
            return heads * 2 >= hits ? HitZone.HEAD : limbs * 2 > hits ? HitZone.LIMB : HitZone.BODY;
        }
    }

    /** Mermi hasarı: darbe sonrası korumaya takılmaz, savurmaz. Etiketleri veri klasöründedir. */
    static final ResourceKey<DamageType> BULLET = ResourceKey.create(Registries.DAMAGE_TYPE, KuleSavasi.id("bullet"));

    private static DamageSource bullet(ServerLevel level, ServerPlayer shooter) {
        return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(BULLET), shooter, shooter);
    }

    public interface Target {
        AABB box();

        TeamColor team();

        void shot(ServerPlayer shooter, double damage);
    }

    private record Mark(UUID who, int entity, long until) {
    }

    private final GameService game;
    private final Map<UUID, Hand> hands = new HashMap<>();
    private final Map<UUID, LastWeaponHit> lastWeapons = new HashMap<>();
    private final Map<TeamColor, List<Mark>> marks = new EnumMap<>(TeamColor.class);
    private final List<java.util.function.Supplier<List<? extends Target>>> targets = new ArrayList<>();
    private String match = "";
    /** Atış saatleri, tick. Sunucu yavaşlayınca gerçek zamana yetişir; yoksa hızlı silahların mermileri yutulurdu. */
    private double now;
    private long lastNanos = System.nanoTime();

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

    /** Maçta savaşta veya Yaratıcı / serbest test ortamında silah kullanılabilir mi. */
    private boolean canUseGuns(Match match, ServerPlayer player) {
        if (active(match) && WorldGuard.isArena(player.level())) {
            return true;
        }
        return player.getAbilities().instabuild || match == null || !match.phase().running();
    }

    /** Sunucu bu oyuncunun atışını şu an kabul eder mi. İstemci aynı cevaba bakar, boşuna alev ve ses üretmez. */
    private boolean ready(Match match, ServerPlayer player) {
        return !player.isSpectator() && canUseGuns(match, player) && Hands.tied(player).allowed() && !game.war().grapples().climbing(player.getUUID());
    }

    /** Silah neden çalışmıyor: sessizce yok saymak yerine oyuncuya yazılır, en çok iki saniyede bir. */
    private void refuse(Match match, ServerPlayer player) {
        Hand hand = hand(player.getUUID());
        long time = game.server().getTickCount();
        if (hand.toldAt != Long.MIN_VALUE && time - hand.toldAt < 40) {
            return;
        }
        hand.toldAt = time;
        var reason = Hands.tied(player);
        player.sendOverlayMessage(Component.translatable(!reason.allowed() ? reason.key()
                : canUseGuns(match, player) ? "kulesavasi.gun.climbing" : "kulesavasi.gun.only_battle").withStyle(ChatFormatting.RED));
    }

    /** Yarım kalmış doldurma silahı kilitleyemez: silah değiştiyse, saat geri gittiyse veya süresi çoktan dolduysa düşer. */
    private static void dropStale(ServerPlayer player, Hand hand) {
        if (hand.reloading == null) {
            return;
        }
        long clock = reloadClock(player);
        if (GunItem.of(player.getMainHandItem()) != hand.reloading || player.getInventory().getSelectedSlot() != hand.slot
                || clock < hand.reloadStart || clock > hand.reloadEnd + 40) {
            hand.reloading = null;
        }
    }

    private long nowTick(Match match, ServerPlayer player) {
        return active(match) ? match.clock() : player.level().getGameTime();
    }

    /**
     * Doldurma ve boş tetik zamanlayıcıları her zaman dünya saatiyle ölçülür. Maç saati ile dünya saati
     * arasında geçiş olursa (aşama değişimi) doldurma asla bitmeyebilirdi.
     */
    private static long reloadClock(ServerPlayer player) {
        return player.level().getGameTime();
    }

    /** Envanterde Sınırsız Cephane var mı. */
    /** Sınırsız Cephane yalnız maç dışında çalışır; maçtaki oyuncuda bulunsa bile etkisizdir. */
    public static boolean hasInfiniteAmmo(ServerPlayer player) {
        Match match = GameService.get() == null ? null : GameService.get().match();
        if (match != null && match.phase().running() && match.player(player.getUUID()) != null) {
            return false;
        }
        return player.getInventory().countItem(ModItems.INFINITE_AMMO.get()) > 0;
    }

    private static int reserveOf(ServerPlayer player, Gun gun) {
        return player.getInventory().countItem(gun.isLauncher() ? ModItems.RPG_ROCKET.get() : ModItems.CLIP.get());
    }

    public void setAds(ServerPlayer player, boolean ads) {
        Hand hand = hand(player.getUUID());
        if (hand.ads != ads) {
            hand.ads = ads;
            hand.adsSince = game.server().getTickCount();
        }
    }

    /** Nişana geçiş, 0 kalça .. 1 tam nişan. Eğilmek nişan yerine geçmez. */
    private double aiming(Hand hand, Gun gun, GunState state) {
        if (!hand.ads) {
            return 0;
        }
        double ticks = gun.adsTicks() / state.optic().adsSpeedMult();
        return Math.clamp((game.server().getTickCount() - hand.adsSince + 1) / ticks, 0, 1);
    }

    public BulletShield shield(UUID id) {
        return hand(id).shield;
    }

    public void noteLastWeapon(UUID victimId, UUID attackerId, String weaponKey, boolean headshot) {
        long tick = game.server().getTickCount();
        lastWeapons.put(victimId, new LastWeaponHit(attackerId, weaponKey, headshot, tick));
    }

    /** Bir oyuncu öldüğünde tüm oyunculara sağ üst Killfeed + çoklu öldürme paketi yollar. */
    public void broadcastKillfeed(ServerPlayer victim, UUID killerId) {
        long now = game.server().getTickCount();
        LastWeaponHit last = lastWeapons.remove(victim.getUUID());
        UUID effectiveKiller = killerId != null ? killerId : (last != null && now - last.atTick() <= 100 ? last.attacker() : null);
        if (effectiveKiller == null) {
            return;
        }
        ServerPlayer killer = game.server().getPlayerList().getPlayer(effectiveKiller);
        if (killer == null) {
            return;
        }
        String weaponKey = last != null && effectiveKiller.equals(last.attacker()) && now - last.atTick() <= 100 ? last.weaponKey() : "rifle";
        boolean hs = last != null && effectiveKiller.equals(last.attacker()) && now - last.atTick() <= 100 && last.headshot();
        Hand killerHand = hand(effectiveKiller);
        if (now - killerHand.lastKillTick <= 140) {
            killerHand.multiKillCount++;
        } else {
            killerHand.multiKillCount = 1;
        }
        killerHand.lastKillTick = now;

        Match m = game.match();
        PlayerState ks = m == null ? null : m.player(effectiveKiller);
        PlayerState vs = m == null ? null : m.player(victim.getUUID());
        int kRgb = ks != null ? ks.team().rgb() : 0x55FF55;
        int vRgb = vs != null ? vs.team().rgb() : 0xFF5555;

        CombatEventPayload kf = CombatEventPayload.killfeed(
                killer.getScoreboardName(), victim.getScoreboardName(), weaponKey, hs, kRgb, vRgb, killerHand.multiKillCount);
        for (ServerPlayer sp : game.server().getPlayerList().getPlayers()) {
            if (sp.connection.hasChannel(CombatEventPayload.TYPE)) {
                PacketDistributor.sendToPlayer(sp, kf);
            }
        }
        if (killer.connection.hasChannel(CombatEventPayload.TYPE)) {
            PacketDistributor.sendToPlayer(killer, CombatEventPayload.hitmarker(CombatEventPayload.HIT_KILL));
            sound(killer.level(), killer.position(), ModSounds.HIT_KILL.get(), 0.9F, 1.0F);
        }
    }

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

    private static boolean stripKit(ItemStack stack) {
        return !RepairKits.isKit(stack) || com.cayadev.kulesavasi.core.RepairKitRules.stripAtBattleStart(RepairKits.isWarKit(stack));
    }

    public static void stripForBuild(ServerPlayer player) {
        if (player.getAbilities().instabuild) {
            return;
        }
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
        // Önceki savaştan kalan her şey sahibinde durur; yalnız eksik olan verilir, aynısından ikinci verilmez.
        if (match.rules().clones && holding(player, ModItems.CLONE.get()) == 0) {
            give(player, new ItemStack(ModItems.CLONE.get()));
        }
        if (!match.rules().guns) {
            return;
        }
        boolean missing = false;
        for (Gun gun : java.util.EnumSet.of(Gun.PISTOL, state.gun())) {
            if (holding(player, ModItems.gun(gun)) == 0) {
                give(player, loaded(gun));
                missing = true;
            }
        }
        int clips = match.rules().clipsStart - holding(player, ModItems.CLIP.get());
        if (clips > 0) {
            give(player, new ItemStack(ModItems.CLIP.get(), clips));
        }
        if (!missing) {
            return;
        }
        player.sendSystemMessage(Component.translatable("kulesavasi.gun.dealt", new ItemStack(ModItems.gun(state.gun())).getHoverName(), match.rules().clipsStart).withStyle(ChatFormatting.GOLD));
    }

    /** Oyuncunun üstünde, kutularının ve keselerinin içi dahil, bu eşyadan kaç tane var. */
    private static int holding(ServerPlayer player, net.minecraft.world.item.Item item) {
        int found = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            found += com.cayadev.kulesavasi.rules.Bans.count(player.registryAccess(), player.getInventory().getItem(i), item);
        }
        return found;
    }

    public static ItemStack loaded(Gun gun) {
        ItemStack stack = new ItemStack(ModItems.gun(gun));
        GunItem.setState(stack, GunState.defaultFor(gun));
        return stack;
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        // Envantere sığmayan yere tek parça düşer; yığın sınırını aşan parça kaydedilemez, bu yüzden bölünür.
        while (!stack.isEmpty()) {
            player.getInventory().placeItemBackInInventory(stack.split(stack.getMaxStackSize()), net.minecraft.util.Prediction.SERVER_ONLY);
        }
    }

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
            sound(player.level(), player.position(), ModSounds.MAG_IN.get(), 1, 1.1F);
        }
    }

    // --- Her tick

    /**
     * Maç yokken de her tick çağrılır: serbest denemede doldurma, seri atış ve sapma da ilerler.
     *
     * @param frozen maç yok veya geri yükleme yüzünden duruyor; kimseye silah dağıtılmaz, kalkan ilerlemez
     */
    public void tick(Match match, boolean frozen) {
        long nanos = System.nanoTime();
        now += Math.clamp((nanos - lastNanos) / 5e7, 1, 40);
        lastNanos = nanos;
        if (match != null && !this.match.equals(match.id() + match.round())) {
            this.match = match.id() + match.round();
            hands.clear();
            marks.clear();
            lastWeapons.clear();
        }
        boolean on = active(match);
        // Maç dışındaki Yaratıcı/test oyuncularının doldurma ve seri atışları da işlensin
        for (ServerPlayer player : game.server().getPlayerList().getPlayers()) {
            PlayerState state = match == null ? null : match.player(player.getUUID());
            boolean arena = WorldGuard.isArena(player.level());
            if (match != null && state != null && !frozen) {
                if (arena && match.phase() == Phase.BUILD && game.server().getTickCount() % 10 == 0) {
                    stripForBuild(player);
                    if (com.cayadev.kulesavasi.core.RuleEngine.isSpecialTntBlocked(match.phase(), match.rules().specialTntInBuild)) {
                        stripSpecialTnt(player);
                    }
                } else if (arena && (match.phase() == Phase.OPENING || match.phase() == Phase.BATTLE)) {
                    deal(match, state, player);
                }
            }
            Hand hand = hand(player.getUUID());
            long clock = nowTick(match, player);
            long rclock = reloadClock(player);
            Vec3 at = player.position();
            tickHeld(player, hand);
            hand.speed = hand.lastPos == null ? 0 : Math.min(1, at.subtract(hand.lastPos).horizontalDistance());
            hand.lastPos = at;
            hand.bloom = SpreadModel.decay(hand.bloom);
            if (on && arena && state != null && !frozen) {
                if (!match.paused()) {
                    hand.shield.tick(clock);
                    tickReload(match, hand, player, rclock);
                    tickBurst(match, state, hand, player);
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
                if (canUseGuns(match, player)) {
                    tickReload(match, hand, player, rclock);
                    tickBurst(match, state, hand, player);
                } else {
                    hand.reloading = null;
                    hand.burstRemaining = 0;
                }
            }
            send(match, state, player, hand, (on && arena) || canUseGuns(match, player));
        }
        if (match != null) {
            marks.values().forEach(list -> list.removeIf(mark -> mark.until() <= match.clock()));
        }
    }

    /** Ağ takılınca birlikte gelen atışlar silahın kendi hızında çıkar. Silah değişti veya doldurma başladıysa düşer. */
    private void tickHeld(ServerPlayer player, Hand hand) {
        Gun held = GunItem.of(player.getMainHandItem());
        for (Map.Entry<Gun, FireClock> entry : hand.clocks.entrySet()) {
            FireClock timer = entry.getValue();
            if (entry.getKey() != held || hand.reloading != null) {
                timer.drop();
                continue;
            }
            while (timer.release(now)) {
                double before = timer.wait(now);
                shoot(player);
                if (timer.wait(now) <= before) {
                    timer.drop();
                }
            }
        }
    }

    private void tickBurst(Match match, PlayerState state, Hand hand, ServerPlayer player) {
        if (hand.burstRemaining <= 0 || now < hand.burstNext) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        Gun gun = GunItem.of(stack);
        if (gun == null || hand.reloading != null) {
            hand.burstRemaining = 0;
            return;
        }
        GunState st = GunItem.state(stack);
        if (st.totalRounds() <= 0) {
            hand.burstRemaining = 0;
            return;
        }
        hand.burstRemaining--;
        hand.burstNext = now + Math.max(1, Math.round(gun.ticksPerShot()));
        GunItem.setState(stack, st.consumeRound(gun));
        fireSingle(match, state, player, gun, GunItem.state(stack), hand);
    }

    private void send(Match match, PlayerState state, ServerPlayer player, Hand hand, boolean on) {
        if (!player.connection.hasChannel(GunPayload.TYPE)) {
            return;
        }
        boolean ready = ready(match, player);
        GunPayload next = ready ? GunPayload.IDLE : GunPayload.OFF;
        boolean alive = state == null || state.alive();
        if (on && alive) {
            ItemStack stack = player.getMainHandItem();
            Gun gun = GunItem.of(stack);
            long clock = nowTick(match, player);
            int wait = gun == null ? 0 : (int) Math.max(0, (hand.special.getOrDefault(gun, 0L) - clock + 19) / 20);
            GunState st = gun == null ? null : GunItem.state(stack);
            int reserve = gun != null && gun.isLauncher()
                    ? player.getInventory().countItem(ModItems.RPG_ROCKET.get())
                    : player.getInventory().countItem(ModItems.CLIP.get());
            if (gun != null && hasInfiniteAmmo(player)) {
                reserve = -1; // HUD sonsuz (∞) gösterir
            }
            next = new GunPayload(
                    active(match) && WorldGuard.isArena(player.level()),
                    (int) Math.ceil(hand.shield.points()),
                    (hand.shield.downFor(clock) + 19) / 20,
                    st == null ? -1 : st.totalRounds(),
                    st == null ? 0 : st.effectiveClip(gun),
                    reserve,
                    hand.reloading == null ? -1 : hand.tacticalReload ? 1 : 0,
                    wait,
                    hand.hits,
                    hand.headshots,
                    clock < hand.rapidUntil,
                    ready
            );
        }
        if (!next.equals(hand.sent)) {
            hand.sent = next;
            PacketDistributor.sendToPlayer(player, next);
        }
        if (state != null) {
            List<Integer> glow = new ArrayList<>();
            for (Mark mark : marks.getOrDefault(state.team(), List.of())) {
                ServerPlayer seen = game.server().getPlayerList().getPlayer(mark.who());
                int id = mark.entity() >= 0 ? mark.entity() : seen == null ? -1 : seen.getId();
                if (active(match) && id >= 0 && !glow.contains(id)) {
                    glow.add(id);
                }
            }
            if (!glow.equals(hand.glow)) {
                hand.glow = glow;
                PacketDistributor.sendToPlayer(player, new GlowPayload(glow));
            }
        }
    }

    public void mark(Match match, TeamColor seer, UUID who, int time) {
        marks.computeIfAbsent(seer, key -> new ArrayList<>()).add(new Mark(who, -1, match.clock() + time));
    }

    public void markEntity(Match match, TeamColor seer, UUID who, int entity, int time) {
        marks.computeIfAbsent(seer, key -> new ArrayList<>()).add(new Mark(who, entity, match.clock() + time));
    }

    public boolean marked(TeamColor seer, UUID who) {
        return marks.getOrDefault(seer, List.of()).stream().anyMatch(mark -> mark.who().equals(who));
    }

    // --- [B] Ateş Modu Değiştirme

    public void cycleFireMode(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        Gun gun = GunItem.of(stack);
        if (gun == null || gun.fireModes().size() <= 1) {
            return;
        }
        GunState st = GunItem.state(stack);
        FireMode next = st.fireMode().next(gun.fireModes());
        GunItem.setState(stack, st.withFireMode(next));
        sound(player.level(), player.position(), ModSounds.FIRE_MODE_CLICK.get(), 0.7F, 1.0F);
        player.sendOverlayMessage(Component.translatable("kulesavasi.gun.firemode_set",
                Component.translatable("kulesavasi.firemode." + next.key())).withStyle(ChatFormatting.AQUA));
    }

    // --- [Z] Eklenti Takma (Refit)

    public void refit(ServerPlayer player, int slotOrdinal, int valueOrdinal) {
        ItemStack stack = player.getMainHandItem();
        Gun gun = GunItem.of(stack);
        if (gun == null) {
            return;
        }
        GunState st = GunItem.state(stack);
        GunState next = st;
        switch (slotOrdinal) {
            case 0 -> {
                Optic[] opts = Optic.values();
                if (valueOrdinal >= 0 && valueOrdinal < opts.length && gun.supportsOptic(opts[valueOrdinal])) {
                    next = st.withOptic(opts[valueOrdinal]);
                }
            }
            case 1 -> {
                Muzzle[] mzs = Muzzle.values();
                if (valueOrdinal >= 0 && valueOrdinal < mzs.length) {
                    Muzzle m = mzs[valueOrdinal];
                    if (m != Muzzle.SUPPRESSOR || gun.supportsSuppressor()) {
                        next = st.withMuzzle(m);
                    }
                }
            }
            case 2 -> {
                Mag[] mags = Mag.values();
                if (valueOrdinal >= 0 && valueOrdinal < mags.length && !gun.isLauncher()) {
                    next = st.withMag(gun, mags[valueOrdinal]);
                }
            }
            case 3 -> {
                Underbarrel[] ubs = Underbarrel.values();
                if (valueOrdinal >= 0 && valueOrdinal < ubs.length && (ubs[valueOrdinal] == Underbarrel.NONE || gun.supportsUnderbarrel())) {
                    next = st.withUnderbarrel(ubs[valueOrdinal]);
                }
            }
            default -> {
                return;
            }
        }
        if (!next.equals(st)) {
            GunItem.setState(stack, next);
            sound(player.level(), player.position(), ModSounds.ATTACH_SNAP.get(), 0.85F, 1.0F);
        }
    }

    // --- Doldurma (Taktik +1 / Boş / Kesilebilir Pompalı)

    public void reload(ServerPlayer player) {
        Match match = game.match();
        ItemStack stack = player.getMainHandItem();
        Gun gun = GunItem.of(stack);
        if (gun == null) {
            return;
        }
        if (!ready(match, player)) {
            refuse(match, player);
            return;
        }
        GunState st = GunItem.state(stack);
        Hand hand = hand(player.getUUID());
        dropStale(player, hand);
        if (hand.reloading != null) {
            return;
        }
        boolean creative = player.getAbilities().instabuild;
        boolean infinite = hasInfiniteAmmo(player);
        int reserve = reserveOf(player, gun) + (gun.shellByShell() ? hand.shellCredit : 0);
        int cap = st.effectiveClip(gun);
        int maxAllowed = gun.chamberable() ? cap + 1 : cap;
        if (st.totalRounds() >= maxAllowed) {
            return;
        }
        if (!AmmoRules.canReload(gun, st, creative, infinite, reserve)) {
            player.sendOverlayMessage(Component.translatable(gun.isLauncher() ? "kulesavasi.gun.no_rockets" : "kulesavasi.gun.no_clips").withStyle(ChatFormatting.RED));
            dryFire(player, hand);
            return;
        }
        long clock = reloadClock(player);
        boolean tactical = st.totalRounds() > 0;
        hand.reloading = gun;
        hand.tacticalReload = tactical;
        hand.slot = player.getInventory().getSelectedSlot();
        hand.reloadStart = clock;
        hand.reloadStage = 0;
        if (gun.shellByShell()) {
            int missing = Math.max(1, cap - st.loaded());
            int perShell = st.effectiveShellTicks(gun);
            hand.reloadEnd = clock + (long) missing * perShell;
            hand.nextShellTick = clock + perShell;
        } else {
            hand.reloadEnd = clock + st.effectiveReloadTicks(gun, tactical);
        }
    }

    /** Boş tetik sesi: en fazla 10 tickte bir (basılı tutulan sol tık OpenAL kanallarını doldurmasın). */
    private void dryFire(ServerPlayer player, Hand hand) {
        long clock = reloadClock(player);
        if (AmmoRules.dryFireDue(clock, hand.lastDryFire)) {
            hand.lastDryFire = clock;
            sound(player.level(), player.position(), ModSounds.EMPTY.get(), 0.6F, 1.0F);
        }
    }

    private void tickReload(Match match, Hand hand, ServerPlayer player, long clock) {
        if (hand.reloading == null) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (GunItem.of(stack) != hand.reloading || player.getInventory().getSelectedSlot() != hand.slot || !Hands.tied(player).allowed()) {
            hand.reloading = null;
            return;
        }
        Gun gun = hand.reloading;
        GunState st = GunItem.state(stack);
        boolean creative = player.getAbilities().instabuild || hasInfiniteAmmo(player);

        // Pompalı fişek fişek doldurma (ateş edilerek kesilebilir!)
        if (gun.shellByShell()) {
            if (clock >= hand.nextShellTick) {
                if (!creative && hand.shellCredit == 0 && !consumeItem(player, ModItems.CLIP.get())) {
                    hand.reloading = null;
                    return;
                }
                if (!creative) {
                    hand.shellCredit = AmmoRules.spendShell(gun, hand.shellCredit);
                }
                GunState next = st.addOneShell(gun);
                GunItem.setState(stack, next);
                sound(player.level(), player.position(), ModSounds.SHOTGUN_SHELL.get(), 0.8F, 0.97F + player.getRandom().nextFloat() * 0.08F);
                boolean dry = !creative && hand.shellCredit == 0 && reserveOf(player, gun) == 0;
                if (next.loaded() >= next.effectiveClip(gun) || dry) {
                    hand.reloading = null;
                    if (!hand.tacticalReload) {
                        sound(player.level(), player.position(), ModSounds.SHOTGUN_PUMP.get(), 0.85F, 1.0F);
                    }
                } else {
                    hand.nextShellTick = clock + st.effectiveShellTicks(gun);
                }
            }
            return;
        }

        // Sesler, istemcideki el hareketiyle aynı anlarda çalar.
        ReloadTimeline line = ReloadTimeline.of(gun, hand.tacticalReload);
        double done = (clock - hand.reloadStart) / (double) Math.max(1, hand.reloadEnd - hand.reloadStart);
        if (hand.reloadStage == 0 && done >= Math.min(line.out(), line.in())) {
            hand.reloadStage = 1;
            if (line.out() <= 1) {
                sound(player.level(), player.position(), ModSounds.MAG_OUT.get(), 0.8F, 1.0F);
            }
        }
        if (hand.reloadStage == 1 && done >= line.in()) {
            hand.reloadStage = 2;
            sound(player.level(), player.position(), gun.isLauncher() ? ModSounds.RELOAD.get() : ModSounds.MAG_IN.get(), 0.9F, 1.0F);
        }
        if (hand.reloadStage == 2 && line.chambers() && done >= line.chamber()) {
            hand.reloadStage = 3;
            sound(player.level(), player.position(), ModSounds.BOLT_RELEASE.get(), 0.9F, 1.0F);
        }

        if (clock < hand.reloadEnd) {
            return;
        }
        hand.reloading = null;
        var ammoItem = gun.isLauncher() ? ModItems.RPG_ROCKET.get() : ModItems.CLIP.get();
        if (AmmoRules.consumesReserve(player.getAbilities().instabuild, hasInfiniteAmmo(player)) && !consumeItem(player, ammoItem)) {
            return;
        }
        GunItem.setState(stack, st.reloaded(gun, hand.tacticalReload));
    }

    private static boolean consumeItem(ServerPlayer player, net.minecraft.world.item.Item item) {
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).is(item)) {
                inv.removeItem(i, 1);
                return true;
            }
        }
        return false;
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
        } else if (gun.rapidSpecial()) {
            hand.rapidUntil = match.clock() + RAPID;
        } else if (gun == Gun.SNIPER || gun == Gun.MK14) {
            hand.longMark = true;
        } else {
            return;
        }
        hand.special.put(gun, match.clock() + SPECIAL_WAIT);
        String usedKey = switch (gun) {
            case SHOTGUN -> "kulesavasi.gun.shotgun.used";
            case SNIPER, MK14 -> "kulesavasi.gun.sniper.used";
            default -> "kulesavasi.gun.rifle.used";
        };
        player.sendOverlayMessage(Component.translatable(usedKey).withStyle(ChatFormatting.AQUA));
    }

    // --- Atış

    public void shoot(ServerPlayer player) {
        Match match = game.match();
        PlayerState state = match == null ? null : match.player(player.getUUID());
        ItemStack stack = player.getMainHandItem();
        Gun gun = GunItem.of(stack);
        if (gun == null) {
            return;
        }
        if (!ready(match, player)) {
            refuse(match, player);
            return;
        }
        Hand hand = hand(player.getUUID());
        dropStale(player, hand);
        long clock = nowTick(match, player);
        GunState st = GunItem.state(stack);

        // Pompalı doldururken sol tıkla kesip hemen ateş edebilme!
        if (hand.reloading != null) {
            if (gun.shellByShell() && st.loaded() > 0) {
                hand.reloading = null;
            } else {
                return;
            }
        }

        // Atış saati maçtan bağımsızdır: maç saati duraklayınca veya değişince silah takılmaz.
        FireClock timer = hand.clock(gun);
        if (!timer.ready(now)) {
            timer.hold(now, gun.ticksPerShot(clock < hand.rapidUntil));
            return;
        }
        if (st.totalRounds() <= 0) {
            timer.delay(now, AmmoRules.DRY_FIRE_INTERVAL);
            dryFire(player, hand);
            reload(player);
            return;
        }

        double rate = gun.ticksPerShot(clock < hand.rapidUntil);
        boolean burst = st.fireMode() == FireMode.BURST;
        timer.fired(now, burst ? gun.burstTicks(rate) : rate);
        GunState after = st.consumeRound(gun);
        GunItem.setState(stack, after);

        if (match != null && state != null && active(match)) {
            match.strike(player.getUUID());
            Traps.noise(player);
        }

        if (burst && after.totalRounds() > 0) {
            hand.burstRemaining = gun.burstSize() - 1;
            hand.burstNext = now + Math.max(1, Math.round(rate));
        }

        fireSingle(match, state, player, gun, after, hand);
    }

    private void fireSingle(Match match, PlayerState state, ServerPlayer player, Gun gun, GunState gunState, Hand hand) {
        ServerLevel level = player.level();
        Vec3 eye = player.getEyePosition();
        Vec3 look = Vec3.directionFromRotation(player.getXRot(), player.getYRot());
        Vec3 right = look.cross(new Vec3(0, 1, 0));
        right = right.lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0, player.getYRot() + 90) : right.normalize();
        Vec3 up = right.cross(look);
        double ads = aiming(hand, gun, gunState);
        Vec3 muzzle = eye.add(look.scale(gun.sidearm() ? 0.75 : 1.05)).add(right.scale(0.24 * (1 - ads))).add(0, -0.12, 0);

        if (gun.isLauncher()) {
            RpgRocketEntity.spawn(level, player);
            Vec3 back = eye.subtract(look.scale(0.8));
            level.sendParticles(ParticleTypes.LARGE_SMOKE, back.x, back.y, back.z, 12, 0.25, 0.25, 0.25, 0.08);
            level.sendParticles(ParticleTypes.FLAME, back.x, back.y, back.z, 8, 0.15, 0.15, 0.15, 0.05);
            shotFx(level, player, gun, gunState, muzzle, muzzle);
            return;
        }

        double spread = SpreadModel.degrees(gun, gunState, ads, hand.speed, player.onGround(), player.isShiftKeyDown(), player.isSprinting(), hand.bloom);
        hand.bloom = SpreadModel.afterShot(gun, hand.bloom);
        player.setSprinting(player.isSprinting() && gun.sidearm());

        int back = Math.clamp(player.connection.latency() / 50 + 1, 0, HISTORY - 1);
        Map<UUID, List<AABB>> historySnap = new HashMap<>();
        if (match != null) {
            for (PlayerState ps : match.players()) {
                Hand h = hands.get(ps.id());
                if (h != null && !h.past.isEmpty()) {
                    historySnap.put(ps.id(), List.copyOf(h.past));
                }
            }
        }
        List<Target> allTargets = new ArrayList<>();
        for (var src : targets) {
            allTargets.addAll(src.get());
        }

        Map<UUID, Strike> players = new java.util.LinkedHashMap<>();
        Map<Object, Strike> others = new java.util.LinkedHashMap<>();
        Vec3 primaryEnd = muzzle.add(look.scale(24));
        for (int i = 0; i < gun.pellets(); i++) {
            // Sapma dairenin içine eşit dağılır; pompalının ilk saçması ortadan gider.
            double angle = level.getRandom().nextDouble() * Math.PI * 2;
            double radius = gun.pellets() > 1 && i == 0 ? 0 : Math.tan(Math.toRadians(spread)) * Math.sqrt(level.getRandom().nextDouble());
            Vec3 dir = look.add(right.scale(Math.cos(angle) * radius)).add(up.scale(Math.sin(angle) * radius)).normalize();

            List<net.minecraft.world.phys.BlockHitResult> marks = new ArrayList<>(2);
            Ballistics.ShotHit hit = Ballistics.traceShot(level, player, match, state, gun, gunState, eye, dir, back, historySnap, allTargets, marks);
            if (i == 0) {
                primaryEnd = hit.endPos();
            }
            for (net.minecraft.world.phys.BlockHitResult mark : marks) {
                Vec3 at = mark.getLocation();
                BlockPos block = mark.getBlockPos();
                CombatEventPayload hole = CombatEventPayload.bulletHole(at.x, at.y, at.z, mark.getDirection().ordinal(), markSize(gun), block.getX(), block.getY(), block.getZ());
                for (ServerPlayer viewer : level.players()) {
                    if ((viewer == player || viewer.distanceToSqr(at) <= 128 * 128) && viewer.connection.hasChannel(CombatEventPayload.TYPE)) {
                        PacketDistributor.sendToPlayer(viewer, hole);
                    }
                }
            }
            Object other = hit.dummy() != null ? hit.dummy() : hit.otherTarget() != null ? hit.otherTarget() : hit.testEntity();
            if (hit.victimPlayer() != null) {
                players.computeIfAbsent(hit.victimPlayer(), key -> new Strike()).add(gun, hit.distance(), hit.zone(), hit.penetrationMult(), dir);
            } else if (other != null) {
                others.computeIfAbsent(other, key -> new Strike()).add(gun, hit.distance(), hit.zone(), hit.penetrationMult(), dir);
            }
        }

        players.forEach((id, strike) -> applyPlayerHit(match, state, player, gun, hand, id, strike));
        others.forEach((other, strike) -> {
            int tier = strike.zone() == HitZone.HEAD ? CombatEventPayload.HIT_HEADSHOT : CombatEventPayload.HIT_BODY;
            if (other instanceof TargetDummyEntity dummy) {
                dummy.recordGunDamage(player, (float) strike.health, strike.zone(), gun.key());
            } else if (other instanceof Target target) {
                hand.hits++;
                target.shot(player, strike.shield);
                tier = CombatEventPayload.HIT_BODY;
            } else if (other instanceof net.minecraft.world.entity.LivingEntity living) {
                living.damageCooldownTime = 0;
                living.hurtServer(level, bullet(level, player), (float) strike.health);
            }
            sendHitmarker(player, tier);
        });
        shotFx(level, player, gun, gunState, muzzle, primaryEnd);
    }

    private static int markSize(Gun gun) {
        return switch (gun.weaponClass()) {
            case SHOTGUN -> CombatEventPayload.MARK_PELLET;
            case PISTOL, SMG -> CombatEventPayload.MARK_LIGHT;
            case SNIPER -> CombatEventPayload.MARK_HEAVY;
            default -> CombatEventPayload.MARK_RIFLE;
        };
    }

    /** Atışı duyabilecek ve görebilecek herkese bildirir. Ateş eden kendi sesini ve alevini beklemeden üretir. */
    private static void shotFx(ServerLevel level, ServerPlayer player, Gun gun, GunState gunState, Vec3 muzzle, Vec3 end) {
        CombatEventPayload shot = CombatEventPayload.shotFx(player.getId(), gun.key(), gunState.suppressed(),
                muzzle.x, muzzle.y, muzzle.z, end.x, end.y, end.z);
        double reach = gunState.heardFrom();
        for (ServerPlayer viewer : level.players()) {
            if (viewer.distanceToSqr(player) <= reach * reach && viewer.connection.hasChannel(CombatEventPayload.TYPE)) {
                PacketDistributor.sendToPlayer(viewer, shot);
            }
        }
    }

    private void sendHitmarker(ServerPlayer shooter, int tier) {
        if (shooter.connection.hasChannel(CombatEventPayload.TYPE)) {
            PacketDistributor.sendToPlayer(shooter, CombatEventPayload.hitmarker(tier));
        }
        SoundEvent s = switch (tier) {
            case CombatEventPayload.HIT_SHIELD_BREAK -> ModSounds.HIT_SHIELD_BREAK.get();
            case CombatEventPayload.HIT_HEADSHOT -> ModSounds.HIT_HEADSHOT.get();
            case CombatEventPayload.HIT_KILL -> ModSounds.HIT_KILL.get();
            default -> ModSounds.HIT_BODY.get();
        };
        playLocal(shooter, s, 0.85F, 1.0F);
    }

    private void applyPlayerHit(Match match, PlayerState state, ServerPlayer shooter, Gun gun, Hand hand,
                                UUID victimId, Strike strike) {
        ServerPlayer victim = game.server().getPlayerList().getPlayer(victimId);
        if (victim == null || match == null || !match.damageAllowed(victimId, shooter.getUUID())) {
            return;
        }
        double distance = strike.distance;
        Vec3 direction = strike.direction;
        boolean headshot = strike.zone() == HitZone.HEAD;
        ServerLevel level = victim.level();
        long clock = match.clock();
        hand.hits++;
        if (headshot) {
            hand.headshots++;
        }
        noteLastWeapon(victimId, shooter.getUUID(), gun.key(), headshot);
        game.struck(victimId, shooter.getUUID());
        game.clones().bodyHurt(victimId);

        if (victim.connection.hasChannel(CombatEventPayload.TYPE)) {
            PacketDistributor.sendToPlayer(victim, CombatEventPayload.damageDir(shooter.getX(), shooter.getZ(), 1.0F));
        }

        BulletShield shield = hand(victimId).shield;
        BulletShield.Hit result = shield.hit(clock, strike.shield);

        if (gun == Gun.SNIPER || gun == Gun.MK14) {
            mark(match, state.team(), victimId, hand.longMark ? LONG_MARK : SNIPER_MARK);
            hand.longMark = false;
        }
        // Tarama hedefi yerine çivilemesin diye yalnız yakındaki pompalı iter; saçma payı kadar.
        double push = gun == Gun.SHOTGUN && distance < Gun.NEAR ? 0.65 * strike.hits / gun.pellets() : 0;
        if (push > 0) {
            victim.push(direction.x * push, 0.08, direction.z * push);
            victim.syncVelocity = true;
        }

        if (result == BulletShield.Hit.SHIELD) {
            int shieldColor = shield.points() > 30 ? 0x38D4FF : 0xFF9C38;
            DustParticleOptions shimmer = new DustParticleOptions(shieldColor, 0.9F);
            for (int i = 0; i < 8; i++) {
                double ang = Math.PI * 2 * i / 8;
                level.sendParticles(shimmer, victim.getX() + Math.cos(ang) * 0.55, victim.getY() + 1.05, victim.getZ() + Math.sin(ang) * 0.55, 1, 0, 0.05, 0, 0);
            }
            sound(level, victim.position(), ModSounds.SHIELD_HIT.get(), 1.0F, headshot ? 1.35F : 1.05F);
            sendHitmarker(shooter, headshot ? CombatEventPayload.HIT_HEADSHOT : CombatEventPayload.HIT_BODY);
            return;
        }

        if (result == BulletShield.Hit.HEALTH) {
            dealLethalDamage(level, victim, shooter, (float) strike.health);
            level.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY() + (headshot ? 1.6 : 1.0), victim.getZ(), headshot ? 10 : 5, 0.25, 0.25, 0.25, 0.12);
            sound(level, victim.position(), ModSounds.SHIELD_HIT.get(), 0.9F, headshot ? 1.6F : 0.85F);
            sendHitmarker(shooter, headshot ? CombatEventPayload.HIT_HEADSHOT : CombatEventPayload.HIT_BODY);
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
        GunWear.shieldBroken(victim);
        mark(match, state.team(), victimId, BREAK_GLOW);
        state.count(Stat.SHIELDS, 1);
        ItemStack held = shooter.getMainHandItem();
        if (GunItem.of(held) == gun) {
            GunState cur = GunItem.state(held);
            GunItem.setState(held, cur.reloaded(gun, true));
        }
        sendHitmarker(shooter, CombatEventPayload.HIT_SHIELD_BREAK);
        shooter.sendOverlayMessage(Component.translatable("kulesavasi.gun.broke").withStyle(ChatFormatting.GREEN));
        victim.sendOverlayMessage(Component.translatable("kulesavasi.gun.broken").withStyle(ChatFormatting.RED));
    }

    private static void dealLethalDamage(ServerLevel level, ServerPlayer victim, ServerPlayer shooter, float amount) {
        if (amount <= 0) {
            return;
        }
        if (Hands.goldenApple(victim.getUseItem())) {
            victim.stopUsingItem();
        }
        // Her mermi işler; merminin kendisi de kılıca karşı koruma vermez.
        var cooldown = victim.damageCooldownTime;
        victim.damageCooldownTime = 0;
        victim.hurtServer(level, bullet(level, shooter), amount);
        victim.damageCooldownTime = cooldown;
    }

    private static void playLocal(ServerPlayer target, SoundEvent sound, float volume, float pitch) {
        if (!Float.isFinite(volume) || !Float.isFinite(pitch) || volume <= 0F || pitch <= 0F) {
            return;
        }
        volume = Math.min(volume, 4.0F);
        pitch = Math.clamp(pitch, 0.5F, 2.0F);
        target.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound),
                SoundSource.PLAYERS, target.getX(), target.getY(), target.getZ(), volume, pitch, target.getRandom().nextLong()));
    }

    private static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        if (!Float.isFinite(volume) || !Float.isFinite(pitch) || volume <= 0F || pitch <= 0F
                || !Double.isFinite(at.x) || !Double.isFinite(at.y) || !Double.isFinite(at.z)) {
            return;
        }
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, Math.min(volume, 4.0F), Math.clamp(pitch, 0.5F, 2.0F));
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
                buttons.add(new PagePayload.Entry(label, "silah " + gun.key(), "kulesavasi:gun_" + gun.key(), GunText.hint(gun),
                        choosing && !taken && state.gun() != gun, false));
            }
        }
        List<Component> text = List.of(Component.translatable("kulesavasi.gun.page.1", match.rules().clipsStart), Component.translatable("kulesavasi.gun.page.2"),
                Component.translatable("kulesavasi.gun.page.3"), Component.translatable("kulesavasi.gun.page.4"));
        return new PagePayload("silahlar", Component.translatable("kulesavasi.menu.page.silahlar"), text, buttons, 1, open);
    }

    /** Oyuncu çıktı, yeniden doğdu veya dünya değiştirdi: silahın yarım kalan bütün durumu silinir, ekranı baştan gönderilir. */
    public void forget(UUID id) {
        Hand hand = hands.get(id);
        if (hand != null) {
            hand.sent = null;
            hand.glow = List.of();
            hand.reloading = null;
            hand.burstRemaining = 0;
            hand.ads = false;
            hand.lastPos = null;
            hand.clocks.clear();
            hand.bloom = 0;
            hand.toldAt = Long.MIN_VALUE;
        }
        lastWeapons.remove(id);
    }

    public void clearMarks(UUID who) {
        marks.values().forEach(list -> list.removeIf(mark -> mark.who().equals(who)));
    }
}
