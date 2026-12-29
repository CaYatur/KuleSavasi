package com.cayadev.kulesavasi.game;

import com.cayadev.kulesavasi.KuleConfig;
import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.ArenaLayout;
import com.cayadev.kulesavasi.core.Box;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.RuleEngine;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.TeamState;
import com.cayadev.kulesavasi.core.Vote;
import com.cayadev.kulesavasi.core.Zone;
import com.cayadev.kulesavasi.item.ModItems;
import com.cayadev.kulesavasi.war.RepairKits;
import com.cayadev.kulesavasi.rules.Bans;
import com.cayadev.kulesavasi.rules.Context;
import com.cayadev.kulesavasi.rules.WorldGuard;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.Team;

/** Maçtaki oyuncuların yeri, eşyası, modu, ölümü ve izlemesi. */
public final class Players {
    private static final Identifier HIDE_LOCATOR = KuleSavasi.id("hide_locator");
    private static final Identifier REVIVE_HEARTS = KuleSavasi.id("revive_hearts");
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    /** Son vuranın ölümü üstüne yazıldığı süre. */
    private static final int CREDIT_TICKS = 300;
    private static final double RETURN_DANGER = 16;

    private record Hit(UUID attacker, long clock) {
    }

    private static final ThreadLocal<Boolean> INTERNAL_MODE = ThreadLocal.withInitial(() -> Boolean.FALSE);
    private final GameService game;
    private final Map<UUID, Vec3> lastGood = new HashMap<>();
    private final Map<UUID, Integer> outsideSafeUntil = new HashMap<>();
    private final Map<UUID, UUID> watching = new HashMap<>();
    private final Map<UUID, Hit> lastHits = new HashMap<>();

    Players(GameService game) {
        this.game = game;
    }

    private PlayerState stateOf(ServerPlayer player) {
        Match match = game.match();
        return match == null ? null : match.player(player.getUUID());
    }

    // --- Oyuncuyu maçın aşamasına uydurma

    /**
     * Oyuncuyu maçın şu anki aşamasına getirir. Kaç kez çağrılırsa çağrılsın sonuç aynıdır; bu yüzden
     * hem aşama değişince hem de oyuncu dönünce kullanılır.
     */
    public void sync(ServerPlayer player) {
        if (game.show().holds(player)) {
            // Gösteri bitince oyuncu bıraktığı yere döner, sonra yeniden uydurulur.
            return;
        }
        Match match = game.match();
        PlayerState state = stateOf(player);
        if (state == null) {
            leaveMatch(player);
            return;
        }
        switch (match.phase()) {
            case LOBBY -> {
            }
            case BUILD, COUNTDOWN -> {
                if (state.enterBuild(match.round())) {
                    rememberOutside(player);
                    stopWatching(player);
                    if (state.foughtBefore(match.round())) {
                        // Fare ucundaki ve üretim gözündeki eşya envantere döner, kaybolmaz.
                        player.closeContainer();
                        player.setData(ModAttachments.BATTLE_GEAR, SavedPlayer.of(player));
                    }
                    player.getInventory().clearContent();
                    refresh(player);
                    toBase(player, match, state);
                }
                setMode(player, GameType.CREATIVE);
            }
            case OPENING, BATTLE -> {
                boolean fought = state.foughtBefore(match.round());
                if (state.enterBattle(match.round())) {
                    rememberOutside(player);
                    boolean missedRepair = state.enterBuild(match.round());
                    if (player.hasData(ModAttachments.BATTLE_GEAR)) {
                        player.getData(ModAttachments.BATTLE_GEAR).giveItems(player);
                        player.removeData(ModAttachments.BATTLE_GEAR);
                    } else if (!missedRepair || !fought) {
                        // Tamiri kaçıran oyuncunun üstündeki, önceki savaştan kalan kendi eşyasıdır; silinmez.
                        player.getInventory().clearContent();
                    }
                    setMode(player, GameType.SURVIVAL);
                    refresh(player);
                    toBase(player, match, state);
                }
                if (!state.dead()) {
                    boolean wasWatching = player.isSpectator();
                    stopWatching(player);
                    setMode(player, GameType.SURVIVAL);
                    if (wasWatching) {
                        bringBack(player, match, state);
                    }
                } else {
                    setMode(player, GameType.SPECTATOR);
                }
            }
            case ENDED -> {
                boolean wasWatching = player.isSpectator();
                stopWatching(player);
                setMode(player, GameType.SURVIVAL);
                refresh(player);
                if (wasWatching) {
                    toBase(player, match, state);
                }
            }
        }
        hideLocator(player, true);
    }

    /** Yapım sürerken maça oyuncu katar. */
    public boolean add(ServerPlayer player, TeamColor color) {
        Match match = game.match();
        if (match.player(player.getUUID()) != null || match.addPlayer(player.getUUID(), player.getScoreboardName(), color, true) == null) {
            return false;
        }
        placeKitChests(match);
        syncTeams(match);
        sync(player);
        Veil.refresh(player);
        return true;
    }

    private void rememberOutside(ServerPlayer player) {
        if (!player.hasData(ModAttachments.OUTSIDE)) {
            player.setData(ModAttachments.OUTSIDE, SavedPlayer.of(player));
        }
    }

    /** Maçta olmayan oyuncu: maçtan geldiyse eski hâline döner, arena dünyasında kaldıysa dışarı alınır. */
    private void leaveMatch(ServerPlayer player) {
        hideLocator(player, false);
        game.field().release(player);
        lastGood.remove(player.getUUID());
        watching.remove(player.getUUID());
        if (game.museum().touring(player) || game.outsiders().watching(player) && WorldGuard.isArena(player.level())) {
            return;
        }
        backOutside(player);
    }

    /** Maça, arşive veya izlemeye girerken saklanan hâline döner. */
    private void backOutside(ServerPlayer player) {
        if (player.hasData(ModAttachments.OUTSIDE)) {
            SavedPlayer saved = player.getData(ModAttachments.OUTSIDE);
            player.removeData(ModAttachments.OUTSIDE);
            player.removeData(ModAttachments.BATTLE_GEAR);
            player.closeContainer();
            player.setCamera(player);
            player.stopRiding();
            player.removeAllEffects();
            ServerLevel level = game.server().getLevel(saved.world());
            boolean known = level != null && !WorldGuard.isArena(level);
            ServerLevel target = known ? level : game.server().overworld();
            Vec3 position = known ? saved.position() : Vec3.atBottomCenterOf(target.getRespawnData().pos());
            player.teleportTo(target, position.x, position.y, position.z, Set.of(), saved.yaw(), saved.pitch(), true);
            setMode(player, saved.mode());
            saved.mode().updatePlayerAbilities(player.getAbilities());
            player.onUpdateAbilities();
            saved.giveItems(player);
            player.setHealth(Math.max(1, saved.health()));
            goldHearts(player, 0);
            player.getFoodData().setFoodLevel(saved.food());
            player.setExperienceLevels(saved.level());
            player.experienceProgress = saved.progress();
            calm(player);
            return;
        }
        Match match = game.match();
        if (WorldGuard.isArena(player.level()) && match != null && match.phase().running()) {
            // Dışarıdan izleyici yoktur.
            toOverworld(player);
        }
    }

    /** Arşivdeki arenaya eşyasız, uçabilen bir gezgin olarak girer. */
    void tour(ServerPlayer player, ServerLevel museum, Vec3 spot) {
        rememberOutside(player);
        refresh(player);
        player.getInventory().clearContent();
        player.teleportTo(museum, spot.x, spot.y, spot.z, Set.of(), 90, 0, true);
        setMode(player, GameType.ADVENTURE);
        player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.NIGHT_VISION, -1, 0, false, false));
        calm(player);
    }

    /** @return arşivde değilse false */
    public boolean endTour(ServerPlayer player) {
        if (!game.museum().touring(player)) {
            return false;
        }
        backOutside(player);
        return true;
    }

    /** Dışarıdan izleyen: eşyası saklanır, şeridin üstünde hayalet olur. */
    void spectate(ServerPlayer player, Vec3 spot) {
        rememberOutside(player);
        refresh(player);
        player.getInventory().clearContent();
        setMode(player, GameType.SPECTATOR);
        player.teleportTo(game.arena(), spot.x, spot.y, spot.z, Set.of(), 90, 40, true);
        calm(player);
    }

    public void toOverworld(ServerPlayer player) {
        ServerLevel overworld = game.server().overworld();
        Vec3 spawn = Vec3.atBottomCenterOf(overworld.getRespawnData().pos());
        player.teleportTo(overworld, spawn.x, spawn.y, spawn.z, Set.of(), player.getYRot(), player.getXRot(), true);
        calm(player);
    }

    public static boolean isInternalModeChange() {
        return Boolean.TRUE.equals(INTERNAL_MODE.get());
    }

    static void setMode(ServerPlayer player, GameType mode) {
        if (player.gameMode.getGameModeForPlayer() != mode) {
            INTERNAL_MODE.set(Boolean.TRUE);
            try {
                player.setGameMode(mode);
            } finally {
                INTERNAL_MODE.set(Boolean.FALSE);
            }
        }
    }

    private static void refresh(ServerPlayer player) {
        player.closeContainer();
        player.stopRiding();
        player.removeAllEffects();
        player.setHealth(player.getMaxHealth());
        goldHearts(player, 0);
        player.getFoodData().setFoodLevel(20);
        player.getFoodData().setSaturation(5);
        calm(player);
    }

    static void calm(ServerPlayer player) {
        player.clearFire();
        player.setAirSupply(player.getMaxAirSupply());
        player.resetFallDistance();
        player.setDeltaMovement(Vec3.ZERO);
    }

    // --- Yerler

    /** Canlanan oyuncu: dolu can, kendi üssü, zırhı yoksa demir set. */
    void bringBack(ServerPlayer player, Match match, PlayerState state) {
        stopWatching(player);
        setMode(player, GameType.SURVIVAL);
        refresh(player);
        toBase(player, match, state);
        giveIronIfBare(player);
    }

    /** Kaldırılan veya zindandan kurtulan oyuncu ayardaki kalple ayağa kalkar; can çubuğuna sığmayan kısmı altın kalptir. */
    void standUp(ServerPlayer player, int hearts) {
        player.setHealth(Math.min(player.getMaxHealth(), hearts * 2));
        goldHearts(player, hearts * 2 - player.getMaxHealth());
        calm(player);
    }

    /** Altın kalbin üst sınırı oyunda sıfırdır, verilen kadar açılır. Sıfır veya altı hepsini kaldırır. */
    private static void goldHearts(ServerPlayer player, float amount) {
        AttributeInstance limit = player.getAttribute(Attributes.MAX_ABSORPTION);
        if (limit == null) {
            return;
        }
        limit.removeModifier(REVIVE_HEARTS);
        if (amount > 0) {
            limit.addTransientModifier(new AttributeModifier(REVIVE_HEARTS, amount, AttributeModifier.Operation.ADD_VALUE));
        }
        player.setAbsorptionAmount(Math.max(0, amount));
    }

    Vec3 basePoint(Match match, PlayerState state) {
        TeamState team = match.team(state.team());
        ArenaLayout layout = match.layout();
        Box area = layout.area(team.slot());
        int[] chosen = team.spawn();
        int x = chosen == null ? area.centerX() : chosen[0];
        int y = chosen == null ? layout.groundY() + 1 : chosen[1];
        int z = chosen == null ? area.centerZ() : chosen[2];
        return safeSpot(game.arena(), x, y, z, layout.buildTopY() + 1);
    }

    /** Verilen yerden yukarı doğru, oyuncunun sığdığı ilk boşluk. */
    static Vec3 safeSpot(ServerLevel level, int x, int fromY, int z, int topY) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, fromY, z);
        for (int y = fromY; y <= topY; y++) {
            if (open(level, pos.setY(y)) && open(level, pos.setY(y + 1))) {
                return new Vec3(x + 0.5, y, z + 0.5);
            }
        }
        return new Vec3(x + 0.5, topY, z + 0.5);
    }

    private static boolean open(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getFluidState(pos).isEmpty();
    }

    /** Ateşkeste karşı alandakini üssüne yollar. */
    public void sendHome(ServerPlayer player, Match match, PlayerState state) {
        toBase(player, match, state);
    }

    private void toBase(ServerPlayer player, Match match, PlayerState state) {
        Vec3 base = basePoint(match, state);
        Box area = match.layout().area(match.team(state.team()).slot());
        int middle = match.layout().centerX();
        float yaw = Math.abs(area.centerX() - middle) < 2 ? area.centerZ() > match.layout().inner().centerZ() ? 180 : 0 : area.centerX() > middle ? 90 : -90;
        player.stopRiding();
        player.teleportTo(game.arena(), base.x, base.y, base.z, Set.of(), yaw, 0, true);
        calm(player);
        lastGood.put(player.getUUID(), base);
    }

    // --- Her tick

    void tick(ServerPlayer player) {
        if (game.show().holds(player)) {
            return;
        }
        PlayerState state = stateOf(player);
        Match match = game.match();
        if (state == null || match.phase() == Phase.LOBBY || !WorldGuard.isArena(player.level())) {
            return;
        }
        if (state.dead() && match.phase() == Phase.BATTLE) {
            watch(player, match, state);
            return;
        }
        for (EquipmentSlot slot : ARMOR) {
            ModItems.paint(player.getItemBySlot(slot), state.team());
        }
        if (match.phase() == Phase.BUILD || match.phase() == Phase.COUNTDOWN) {
            blockRepairKitInOpenContainer(player);
        }
        if (game.server().getTickCount() % 5 == 0) {
            Bans.clean(player, state);
        }
        if (match.paused() || state.status() == PlayerState.Status.CARRIED) {
            return;
        }
        keepInside(player, match, state);
    }

    private record OpenContainer(net.minecraft.world.inventory.AbstractContainerMenu menu, List<ItemStack> slots) {
    }

    private final Map<UUID, OpenContainer> openContainers = new HashMap<>();

    /**
     * Yapım ve tamirde yaratıcıdan/yapımdan alınan (işaretsiz) onarım kiti sandığa yeni konamaz.
     * Sandıkta zaten duran kitler, savaşta alınıp saklanmış sayılır ve silinmez; işaretlenir.
     */
    private void blockRepairKitInOpenContainer(ServerPlayer player) {
        var menu = player.containerMenu;
        if (menu == player.inventoryMenu) {
            openContainers.remove(player.getUUID());
            return;
        }
        List<net.minecraft.world.inventory.Slot> slots = new ArrayList<>();
        for (var slot : menu.slots) {
            if (slot.container != player.getInventory()) {
                slots.add(slot);
            }
        }
        OpenContainer before = openContainers.get(player.getUUID());
        boolean removed = false;
        if (before == null || before.menu() != menu) {
            // Sandık yeni açıldı: içinde duran kitler önceki rauntlardan saklanmıştır.
            for (var slot : slots) {
                if (RepairKits.isKit(slot.getItem()) && !RepairKits.isWarKit(slot.getItem())) {
                    RepairKits.markWarKit(slot.getItem());
                    slot.setChanged();
                }
            }
        } else {
            for (int i = 0; i < slots.size(); i++) {
                var slot = slots.get(i);
                ItemStack now = slot.getItem();
                if (!RepairKits.isKit(now) || !com.cayadev.kulesavasi.core.RepairKitRules.blocksContainerInsert(
                        game.match().phase(), RepairKits.isWarKit(now))) {
                    continue;
                }
                ItemStack was = i < before.slots().size() ? before.slots().get(i) : ItemStack.EMPTY;
                int kept = RepairKits.isKit(was) && !RepairKits.isWarKit(was) ? was.getCount() : 0;
                if (now.getCount() <= kept) {
                    continue;
                }
                int extra = now.getCount() - kept;
                ItemStack back = now.copyWithCount(extra);
                if (kept == 0) {
                    slot.set(was.isEmpty() || RepairKits.isKit(was) ? ItemStack.EMPTY : was.copy());
                } else {
                    now.setCount(kept);
                    slot.setChanged();
                }
                if (!player.isCreative()) {
                    player.getInventory().placeItemBackInInventory(back, net.minecraft.util.Prediction.SERVER_ONLY);
                }
                removed = true;
            }
        }
        List<ItemStack> snapshot = new ArrayList<>();
        for (var slot : slots) {
            snapshot.add(slot.getItem().copy());
        }
        openContainers.put(player.getUUID(), new OpenContainer(menu, snapshot));
        if (removed) {
            player.containerMenu.broadcastFullState();
            player.sendOverlayMessage(Component.translatable("kulesavasi.repair.no_stockpile").withStyle(ChatFormatting.RED));
        }
    }

    /** Raunt bitip tamire geçilirken oyuncuların üstündeki kitler savaşta alınmıştır; işaretlenir. */
    public void markWarKits(ServerPlayer player) {
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (RepairKits.isKit(stack) && !RepairKits.isWarKit(stack)) {
                RepairKits.markWarKit(stack);
            }
        }
        ItemStack carried = player.containerMenu.getCarried();
        if (RepairKits.isKit(carried) && !RepairKits.isWarKit(carried)) {
            RepairKits.markWarKit(carried);
        }
    }

    public boolean isOutsideFallProtected(ServerPlayer player) {
        Match match = game.match();
        if (outsideSafeUntil.getOrDefault(player.getUUID(), 0) >= game.server().getTickCount()) {
            return true;
        }
        return match != null && match.phase().running()
                && RuleEngine.isOutsideMap(match.layout(), player.getBlockX(), player.getBlockY(), player.getBlockZ());
    }

    private void keepInside(ServerPlayer player, Match match, PlayerState state) {
        BlockPos at = player.blockPosition();
        if (match.phase().running() && RuleEngine.isOutsideMap(match.layout(), at.getX(), at.getY(), at.getZ())) {
            player.resetFallDistance();
            outsideSafeUntil.put(player.getUUID(), game.server().getTickCount() + 10);
            if (RuleEngine.shouldReturnOutsidePlayer(match.phase(), match.layout(), at.getX(), player.getY(), at.getZ(), player.onGround())) {
                toBase(player, match, state);
                player.sendOverlayMessage(Component.translatable("kulesavasi.outside.returned").withStyle(ChatFormatting.YELLOW));
            }
            return;
        }
        if (RuleEngine.mayStand(match.phase(), match.layout(), state.team(), at.getX(), at.getY(), at.getZ())) {
            lastGood.put(player.getUUID(), player.position());
            return;
        }
        player.sendOverlayMessage(Component.translatable("kulesavasi.border").withStyle(ChatFormatting.RED));
        Vec3 good = lastGood.get(player.getUUID());
        BlockPos check = good == null ? null : BlockPos.containing(good);
        player.stopRiding();
        if (check != null && RuleEngine.mayStand(match.phase(), match.layout(), state.team(), check.getX(), check.getY(), check.getZ())) {
            player.teleportTo(game.arena(), good.x, good.y, good.z, Set.of(), player.getYRot(), player.getXRot(), true);
            calm(player);
        } else {
            toBase(player, match, state);
        }
    }

    // --- Ölüm ve izleme

    /** Hasarı veren oyuncu; TNT ve okta sahibi, çıkmış olsa bile bulunur. */
    static UUID attackerOf(DamageSource source) {
        if (source.getEntity() instanceof ServerPlayer player) {
            return player.getUUID();
        }
        Entity direct = source.getDirectEntity();
        return direct != null && direct.hasData(ModAttachments.ORIGIN) ? direct.getData(ModAttachments.ORIGIN).playerOrNull() : null;
    }

    void rememberHit(UUID victim, UUID attacker) {
        lastHits.put(victim, new Hit(attacker, game.match().clock()));
    }

    /**
     * Maçta canı biten oyuncuyu oyunun ölüm ekranı yerine kendisi işler: eşya düşmez, oyuncu yere düşer
     * veya izlemeye geçer.
     */
    boolean fall(ServerPlayer player, DamageSource source) {
        Match match = game.match();
        PlayerState state = stateOf(player);
        if (state == null || !WorldGuard.isArena(player.level())) {
            return false;
        }
        if (match.phase() != Phase.BATTLE || !state.alive()) {
            refresh(player);
            if (match.phase() != Phase.BATTLE) {
                toBase(player, match, state);
            }
            return true;
        }
        UUID killer = attackerOf(source);
        Hit hit = lastHits.remove(player.getUUID());
        TeamColor credit = null;
        boolean trap = false;
        if (killer == null || killer.equals(player.getUUID())) {
            // Vuran belli değilse: düzeneğin takımı, yoksa rakip alanda ölmüşse o alanın sahibi.
            Entity direct = source.getDirectEntity();
            TeamColor origin = direct != null && direct.hasData(ModAttachments.ORIGIN) ? direct.getData(ModAttachments.ORIGIN).teamOrNull() : null;
            BlockPos at = player.blockPosition();
            Zone zone = match.zoneAt(at.getX(), at.getY(), at.getZ());
            credit = origin != null && origin != state.team() ? origin : WorldGuard.isEnemyGround(zone, state.team()) ? zone.owner() : null;
            trap = credit != null;
            killer = null;
            PlayerState hitter = hit == null || match.clock() - hit.clock() > CREDIT_TICKS ? null : match.player(hit.attacker());
            if (hitter != null && (credit == null || hitter.team() == credit)) {
                killer = hitter.id();
            }
        }
        if (trap) {
            game.traps().fell(match, player.getUUID(), credit);
        }
        dropRelics(match, player);
        player.closeContainer();
        player.stopRiding();
        player.removeAllEffects();
        player.setHealth(Math.max(1, Math.min(player.getMaxHealth(), match.rules().reviveHearts * 2)));
        goldHearts(player, 0);
        calm(player);
        match.fall(player.getUUID(), killer, credit, trap);
        game.handleEvents(match);
        return true;
    }

    /** Taşıdığı künye ve sancak, bulunduğu yerin zeminine düşer. */
    private void dropRelics(Match match, ServerPlayer player) {
        if (WorldGuard.isArena(player.level()) && !match.relicsOf(player.getUUID()).isEmpty()) {
            Vec3 at = BattleField.ground(game.arena(), player.position(), match.layout().bottomY());
            match.dropRelics(player.getUUID(), at.x, at.y, at.z);
        }
    }

    /** Elindekini isteyerek bırakır: sırtındaki esiri, künyeyi ve sancağı. */
    public void letGo(ServerPlayer player) {
        Match match = game.match();
        dropRelics(match, player);
        match.dropCarried(player.getUUID());
        game.handleEvents(match);
    }

    /** Kamerayı her tick yaşayan bir arkadaşa kilitler. Eğilme tuşu sıradaki arkadaşa geçirir. */
    private void watch(ServerPlayer player, Match match, PlayerState state) {
        setMode(player, GameType.SPECTATOR);
        List<ServerPlayer> friends = new ArrayList<>();
        for (PlayerState other : match.members(state.team())) {
            ServerPlayer friend = game.server().getPlayerList().getPlayer(other.id());
            boolean watchable = other.alive() || other.status() == PlayerState.Status.DOWNED;
            if (watchable && friend != null && friend != player && WorldGuard.isArena(friend.level())) {
                friends.add(friend);
            }
        }
        if (friends.isEmpty()) {
            watching.remove(player.getUUID());
            if (player.getCamera() != player) {
                player.setCamera(player);
            }
            Vec3 base = basePoint(match, state);
            if (player.position().distanceToSqr(base) > 0.25) {
                player.teleportTo(game.arena(), base.x, base.y, base.z, Set.of(), player.getYRot(), player.getXRot(), true);
                player.setDeltaMovement(Vec3.ZERO);
            }
            return;
        }
        UUID current = watching.get(player.getUUID());
        int index = -1;
        for (int i = 0; i < friends.size(); i++) {
            if (friends.get(i).getUUID().equals(current)) {
                index = i;
            }
        }
        boolean lookedAway = index >= 0 && player.getCamera() == player;
        if (index < 0 || lookedAway) {
            index = (index + 1) % friends.size();
        }
        ServerPlayer target = friends.get(index);
        watching.put(player.getUUID(), target.getUUID());
        if (player.getCamera() != target) {
            player.setCamera(target);
        }
        if (!target.getUUID().equals(current)) {
            player.sendOverlayMessage(Component.translatable("kulesavasi.watching", target.getDisplayName()));
        }
    }

    private void stopWatching(ServerPlayer player) {
        watching.remove(player.getUUID());
        if (player.getCamera() != player) {
            player.setCamera(player);
        }
    }

    private static void giveIronIfBare(ServerPlayer player) {
        if (!KuleConfig.IRON_SET.get()) {
            return;
        }
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.has(DataComponents.EQUIPPABLE) && !stack.is(Items.SHIELD)) {
                return;
            }
        }
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
    }

    // --- Çıkma ve dönme

    void login(ServerPlayer player) {
        Match match = game.match();
        // Parçalı yapım: yapım başladıktan sonra gelen, takımı maçta olan kayıtlı üye doğrudan yapıma katılır.
        if (match != null && match.phase() == Phase.BUILD && match.player(player.getUUID()) == null) {
            com.cayadev.kulesavasi.core.Team team = game.state().roster().teamOf(player.getUUID());
            if (team != null && match.team(team.color()) != null) {
                add(player, team.color());
            }
        }
        PlayerState state = stateOf(player);
        if (state != null) {
            match.setOnline(player.getUUID(), true);
            game.backups().applyWaiting(player);
            if (match.phase() == Phase.BATTLE) {
                game.broadcast(Component.translatable("kulesavasi.returned").withStyle(ChatFormatting.GRAY));
                if (state.alive() && WorldGuard.isArena(player.level())) {
                    if (!player.level().noCollision(player)) {
                        toBase(player, match, state);
                    }
                    if (enemyNear(player, match, state)) {
                        match.protectReturning(player.getUUID());
                    }
                }
            }
            game.handleEvents(match);
        }
        sync(player);
        if (match != null) {
            syncTeams(match);
        }
        if (state == null) {
            player.sendSystemMessage(Component.translatable("kulesavasi.welcome"));
        }
    }

    private boolean enemyNear(ServerPlayer player, Match match, PlayerState state) {
        for (PlayerState other : match.players()) {
            ServerPlayer enemy = other.team() == state.team() || !other.alive() ? null : game.server().getPlayerList().getPlayer(other.id());
            if (enemy != null && enemy.level() == player.level() && enemy.distanceToSqr(player) < RETURN_DANGER * RETURN_DANGER) {
                return true;
            }
        }
        return false;
    }

    void logout(ServerPlayer player) {
        Match match = game.match();
        PlayerState state = stateOf(player);
        if (state != null) {
            dropRelics(match, player);
            game.field().unload(player);
            match.setOnline(player.getUUID(), false);
            game.field().release(player);
            game.field().forget(player.getUUID());
            if (match.phase() == Phase.BATTLE && !match.paused() && KuleConfig.ASK_PAUSE.get()) {
                game.openVote(Vote.Kind.PAUSE, null, "");
            }
            game.handleEvents(match);
            game.markDirty();
        }
        lastGood.remove(player.getUUID());
        watching.remove(player.getUUID());
    }

    // --- Başlangıç sandığı

    /** Yapım başında her oyuncuya boş, kırılamayan bir sandık konur. Savaş başında dolar. */
    void placeKitChests(Match match) {
        for (TeamState team : match.teams()) {
            Box area = match.layout().area(team.slot());
            int back = area.centerX() > match.layout().centerX() ? 4 : -4;
            List<PlayerState> members = match.members(team.color());
            for (int i = 0; i < members.size(); i++) {
                PlayerState member = members.get(i);
                if (member.kitChest() != null) {
                    continue;
                }
                int z = area.centerZ() + (i % 2 == 0 ? i : -i - 1);
                int x = area.centerX() + back;
                BlockPos pos = new BlockPos(x, match.layout().groundY() + 1, Math.clamp(z, area.minZ(), area.maxZ()));
                if (!game.arena().getBlockState(pos).isAir()) {
                    pos = BlockPos.containing(safeSpot(game.arena(), pos.getX(), pos.getY(), pos.getZ(), match.layout().buildTopY()));
                }
                putChest(member, pos, back > 0 ? Direction.WEST : Direction.EAST);
            }
        }
    }

    /** Oyuncunun boş sandığını kendi alanında başka yere taşır. */
    public boolean moveKitChest(PlayerState state, BlockPos pos, Direction facing) {
        Match match = game.match();
        if (match.phase() != Phase.BUILD || !match.zoneAt(pos.getX(), pos.getY(), pos.getZ()).equals(com.cayadev.kulesavasi.core.Zone.area(state.team()))
                || !game.arena().getBlockState(pos).canBeReplaced() || state.kitGiven()) {
            return false;
        }
        int[] old = state.kitChest();
        if (old != null) {
            Context.asSystem(() -> game.arena().setBlockAndUpdate(new BlockPos(old[0], old[1], old[2]), Blocks.AIR.defaultBlockState()));
        }
        putChest(state, pos, facing);
        return true;
    }

    private void putChest(PlayerState state, BlockPos pos, Direction facing) {
        BlockState chest = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing);
        Context.asSystem(() -> {
            game.arena().setBlockAndUpdate(pos, chest);
            if (game.arena().getBlockEntity(pos) instanceof ChestBlockEntity entity) {
                entity.applyComponents(DataComponentMap.EMPTY, net.minecraft.core.component.DataComponentPatch.builder()
                        .set(DataComponents.CUSTOM_NAME, Component.translatable("kulesavasi.kit.chest", state.name())).build());
                entity.setChanged();
            }
        });
        state.setKitChest(pos.getX(), pos.getY(), pos.getZ());
    }

    void fillKitChests(Match match) {
        for (PlayerState state : match.players()) {
            if (state.kitGiven() || state.kitChest() == null) {
                continue;
            }
            BlockPos pos = new BlockPos(state.kitChest()[0], state.kitChest()[1], state.kitChest()[2]);
            if (!(game.arena().getBlockEntity(pos) instanceof ChestBlockEntity)) {
                putChest(state, pos, Direction.NORTH);
            }
            if (game.arena().getBlockEntity(pos) instanceof ChestBlockEntity chest) {
                List<ItemStack> kit = kit(state.team());
                for (int i = 0; i < chest.getContainerSize(); i++) {
                    chest.setItem(i, i < kit.size() ? kit.get(i) : ItemStack.EMPTY);
                }
                chest.setChanged();
                state.markKitGiven();
            }
        }
    }

    /** Ayardaki listeyi yığınlara böler; bilinmeyen eşyayı günlüğe yazıp atlar. */
    static List<ItemStack> kit(TeamColor team) {
        List<ItemStack> result = new ArrayList<>();
        for (String line : KuleConfig.KIT.get()) {
            String[] parts = line.split(" ");
            Identifier id = Identifier.tryParse(parts[0]);
            Item item = id == null ? Items.AIR : BuiltInRegistries.ITEM.getValue(id);
            if (item == Items.AIR) {
                KuleSavasi.LOGGER.warn("Başlangıç sandığında bilinmeyen eşya: {}", line);
                continue;
            }
            int left = Integer.parseInt(parts[1]);
            while (left > 0) {
                ItemStack stack = new ItemStack(item);
                int count = Math.min(left, stack.getMaxStackSize());
                stack.setCount(count);
                ModItems.paint(stack, team);
                result.add(stack);
                left -= count;
            }
        }
        return result;
    }

    // --- İsimler

    /**
     * Oyunun kendi takımlarını maça göre kurar. İsimler yalnız takım arkadaşına görünür; istemcideki mod
     * bunu duvar arkası ve eğilme için tamamlar.
     */
    public void syncTeams(Match match) {
        Scoreboard board = game.server().getScoreboard();
        boolean hide = match.phase().running();
        for (TeamState team : match.teams()) {
            String id = scoreboardName(team.color());
            PlayerTeam target = board.getPlayerTeam(id);
            if (target == null) {
                target = board.addPlayerTeam(id);
            }
            target.setDisplayName(Component.literal(team.name()));
            target.setColor(java.util.Optional.of(vanillaColor(team.color())));
            target.setNameTagVisibility(hide ? Team.Visibility.HIDE_FOR_OTHER_TEAMS : Team.Visibility.ALWAYS);
            target.setAllowFriendlyFire(match.options().friendlyFire());
            target.setSeeFriendlyInvisibles(true);
            target.setCollisionRule(Team.CollisionRule.ALWAYS);
            for (PlayerState player : match.members(team.color())) {
                ServerPlayer online = game.server().getPlayerList().getPlayer(player.id());
                String name = online == null ? player.name() : online.getScoreboardName();
                if (board.getPlayersTeam(name) != target) {
                    board.addPlayerToTeam(name, target);
                }
            }
        }
    }

    public void clearTeams() {
        Scoreboard board = game.server().getScoreboard();
        for (TeamColor color : TeamColor.values()) {
            PlayerTeam team = board.getPlayerTeam(scoreboardName(color));
            if (team != null) {
                board.removePlayerTeam(team);
            }
        }
    }

    private static String scoreboardName(TeamColor color) {
        return "kule_" + color.key();
    }

    private static net.minecraft.world.scores.TeamColor vanillaColor(TeamColor color) {
        return switch (color) {
            case RED -> net.minecraft.world.scores.TeamColor.RED;
            case BLUE -> net.minecraft.world.scores.TeamColor.BLUE;
            case GREEN -> net.minecraft.world.scores.TeamColor.GREEN;
            case YELLOW -> net.minecraft.world.scores.TeamColor.YELLOW;
            case PURPLE -> net.minecraft.world.scores.TeamColor.DARK_PURPLE;
            case AQUA -> net.minecraft.world.scores.TeamColor.AQUA;
            case GOLD -> net.minecraft.world.scores.TeamColor.GOLD;
            case GRAY -> net.minecraft.world.scores.TeamColor.GRAY;
        };
    }

    /** Oyunun yer gösteren çubuğu rakibin yerini ele verirdi. */
    private static void hideLocator(ServerPlayer player, boolean hide) {
        AttributeInstance range = player.getAttribute(Attributes.WAYPOINT_TRANSMIT_RANGE);
        if (range == null) {
            return;
        }
        range.removeModifier(HIDE_LOCATOR);
        if (hide) {
            range.addTransientModifier(new AttributeModifier(HIDE_LOCATOR, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }
}
