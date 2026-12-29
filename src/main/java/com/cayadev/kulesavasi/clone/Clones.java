package com.cayadev.kulesavasi.clone;

import com.cayadev.kulesavasi.core.CloneDeviceLogic;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.gun.Guns;
import com.cayadev.kulesavasi.item.ModItems;
import com.cayadev.kulesavasi.net.ControlPayload;
import com.cayadev.kulesavasi.net.PagePayload;
import com.cayadev.kulesavasi.net.SteerPayload;
import com.cayadev.kulesavasi.rules.WorldGuard;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSetCameraPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

/** Sahadaki klonlar: çıkarma, görevler, kontrol ve yok olma. */
public final class Clones {
    private static final double REACH = 32;

    enum Task {
        /** Gösterilen yere git ve bekle. */
        GO,
        /** Çevrede dolaş. */
        WANDER,
        /** En yakın rakibe saldırır gibi yap. */
        FEINT,
        /** Sahibine dön ve yok ol. */
        BACK
    }

    /** Sahadaki bir klon. */
    public static final class Clone implements Guns.Target {
        final CloneEntity entity;
        final Clones clones;
        Task task = Task.GO;
        Vec3 goal;
        /** Toplam, otomatik ve kontrollü sürelerden kalan. */
        int left;
        int autoLeft;
        int controlLeft;
        /** Rakibin göreceği kayıt ile takımın göreceği "Klon" kaydı. */
        FakePlayer enemyFace;
        FakePlayer teamFace;
        double shield;
        int attackCooldown;

        Clone(Clones clones, CloneEntity entity) {
            this.clones = clones;
            this.entity = entity;
        }

        public CloneEntity entity() {
            return entity;
        }

        @Override
        public AABB box() {
            return entity.getBoundingBox().inflate(0.1);
        }

        @Override
        public TeamColor team() {
            return entity.team;
        }

        /** Oyuncunun kalkanını kıracak kadar isabet klonu bitirir; ödül yoktur. */
        @Override
        public void shot(ServerPlayer shooter, double damage) {
            if (entity.body) {
                return;
            }
            shield += damage;
            ServerLevel level = clones.game.arena();
            level.broadcastDamageEvent(entity, level.damageSources().thrown(shooter, shooter));
            if (shield >= com.cayadev.kulesavasi.core.gun.BulletShield.FULL) {
                clones.remove(this, true);
            }
        }
    }

    private final GameService game;
    private final Map<UUID, List<Clone>> clones = new HashMap<>();
    private final Map<UUID, Clone> controlled = new HashMap<>();
    /** Çıkan oyuncuların geride kalan bedenleri; ayardan açılır. */
    private final Map<UUID, Clone> bodies = new HashMap<>();
    private final ScoutMap map;

    public Clones(GameService game) {
        this.game = game;
        this.map = new ScoutMap(game);
        game.guns().addTargets(this::all);
    }

    public ScoutMap map() {
        return map;
    }

    public List<Clone> all() {
        List<Clone> list = new ArrayList<>();
        clones.values().forEach(list::addAll);
        list.addAll(bodies.values());
        return list;
    }

    public List<Clone> of(UUID owner) {
        return clones.getOrDefault(owner, List.of());
    }

    private Clone find(CloneEntity entity) {
        return all().stream().filter(clone -> clone.entity == entity).findFirst().orElse(null);
    }

    /** Savaş alanındaki klon veya beden; değilse null. Tuzaklar buradan bulur. */
    public @Nullable CloneEntity byId(UUID id) {
        for (Clone clone : all()) {
            if (clone.entity.getUUID().equals(id)) {
                return clone.entity;
            }
        }
        return null;
    }

    // --- Çıkarma

    private static boolean say(ServerPlayer player, String key, Object... args) {
        player.sendOverlayMessage(Component.translatable("kulesavasi.clone." + key, args).withStyle(ChatFormatting.AQUA));
        return false;
    }

    private @Nullable PlayerState ready(ServerPlayer player) {
        Match match = game.match();
        PlayerState state = match == null || match.phase() != Phase.BATTLE || match.paused() || !match.rules().clones ? null : match.player(player.getUUID());
        return state != null && state.alive() && WorldGuard.isArena(player.level()) ? state : null;
    }

    private static Vec3 aim(ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        BlockHitResult hit = player.level().clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(REACH)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 at = hit.getType() == HitResult.Type.MISS ? hit.getLocation() : hit.getLocation().add(hit.getDirection().getUnitVec3().scale(0.5));
        return com.cayadev.kulesavasi.game.GameService.floor(player.level(), at);
    }

    private @Nullable Clone looked(ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(REACH));
        return of(player.getUUID()).stream().filter(clone -> clone.box().inflate(0.2).clip(eye, end).isPresent()).findFirst().orElse(null);
    }

    /** Kısa sağ tık: bakılan klonu kaldırır; aktif klon varsa oraya yönlendirir; yoksa yeni klon çıkarır (cihaz aktif kalır). */
    void click(ServerPlayer player, ItemStack stack) {
        if (ready(player) == null) {
            say(player, "not_now");
            return;
        }
        Clone looked = looked(player);
        List<Clone> own = of(player.getUUID());
        switch (CloneDeviceLogic.decideClick(looked != null, own.size(), player.isShiftKeyDown())) {
            case CONTROL -> {
                if (controlling(player.getUUID())) {
                    release(player.getUUID(), controlled.get(player.getUUID()));
                } else {
                    control(player, own.getLast());
                }
            }
            case DISMISS -> remove(looked, false);
            case DIRECT -> {
                order(own.getLast(), Task.GO, aim(player));
                say(player, "sent");
            }
            case SPAWN -> spawn(player, stack, aim(player));
        }
    }

    public @Nullable Clone spawn(ServerPlayer player, ItemStack stack, Vec3 goal) {
        PlayerState state = ready(player);
        Match match = game.match();
        if (state == null || match.atPeace(state.team())) {
            say(player, "not_now");
            return null;
        }
        if (of(state.id()).size() >= match.rules().cloneMax) {
            return null;
        }
        if (state.cloneWait() > 0) {
            say(player, "wait", (state.cloneWait() + 19) / 20);
            return null;
        }
        CloneEntity entity = ModEntities.CLONE.get().create(game.arena(), EntitySpawnReason.TRIGGERED);
        if (entity == null) {
            return null;
        }
        entity.owner = state.id();
        entity.team = state.team();
        entity.snapTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0);
        entity.copy(player);
        // Cihaz elde görünürse klon kendini ele verir.
        if (entity.getMainHandItem().is(ModItems.CLONE.get())) {
            entity.setItemInHand(InteractionHand.MAIN_HAND, weapon(player));
        }
        Clone clone = new Clone(this, entity);
        clone.left = match.rules().cloneAuto;
        clone.autoLeft = match.rules().cloneAuto;
        clone.controlLeft = match.rules().cloneControl;
        clone.goal = goal;
        clone.enemyFace = new FakePlayer(game.arena(), new GameProfile(entity.getUUID(), player.getGameProfile().name(), player.getGameProfile().properties()));
        clone.teamFace = new FakePlayer(game.arena(), new GameProfile(entity.getUUID(), "Klon", player.getGameProfile().properties()));
        clones.computeIfAbsent(state.id(), id -> new ArrayList<>()).add(clone);
        for (ServerPlayer viewer : game.server().getPlayerList().getPlayers()) {
            introduce(match, clone, viewer);
        }
        game.arena().addFreshEntity(entity);
        state.cloned(match.rules().cloneWait);
        if (CloneDeviceLogic.consumeOnSpawn()) {
            stack.shrink(1);
        } else {
            markDevice(player, true);
        }
        game.arena().playSound(null, player.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.5F, 1.2F);
        return clone;
    }

    private static ItemStack weapon(ServerPlayer player) {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(net.minecraft.tags.ItemTags.SWORDS)) {
                return stack.copy();
            }
        }
        return new ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD);
    }

    /** Oyuncu türü ancak oyuncu kaydı varsa çizilir. Liste izni verilmediği için oyuncu listesinde çıkmaz. */
    private void introduce(Match match, Clone clone, ServerPlayer viewer) {
        PlayerState state = match.player(viewer.getUUID());
        FakePlayer face = state != null && state.team() == clone.entity.team ? clone.teamFace : clone.enemyFace;
        viewer.connection.send(new ClientboundPlayerInfoUpdatePacket(EnumSet.of(ClientboundPlayerInfoUpdatePacket.Action.ADD_PLAYER), List.of(face)));
    }

    /** Sonradan giren oyuncu da sahadaki klonları tanır. */
    public void joined(ServerPlayer viewer) {
        for (Clone clone : all()) {
            introduce(game.match(), clone, viewer);
        }
    }

    static void dress(CloneEntity entity, ServerPlayer viewer) {
        GameService game = GameService.get();
        ServerPlayer owner = game == null || entity.owner == null ? null : game.server().getPlayerList().getPlayer(entity.owner);
        if (owner == null) {
            return;
        }
        List<SynchedEntityData.DataValue<?>> looks = owner.getEntityData().getNonDefaultValues();
        if (looks != null) {
            // 15 ve sonrası oyuncuya özgüdür: hangi eli kullandığı ve dış görünüş katmanları.
            List<SynchedEntityData.DataValue<?>> own = looks.stream().filter(value -> value.id() >= 15).toList();
            if (!own.isEmpty()) {
                viewer.connection.send(new ClientboundSetEntityDataPacket(entity.getId(), own));
            }
        }
    }

    // --- Kaldırma

    private void remove(Clone clone, boolean smoke) {
        release(clone.entity.owner, clone);
        List<Clone> own = clones.get(clone.entity.owner);
        if (own == null || !own.remove(clone)) {
            return;
        }
        CloneEntity entity = clone.entity;
        ServerLevel level = game.arena();
        level.sendParticles(ParticleTypes.POOF, entity.getX(), entity.getY() + 0.9, entity.getZ(), 25, 0.3, 0.6, 0.3, 0.03);
        if (smoke) {
            level.playSound(null, entity.blockPosition(), SoundEvents.GENERIC_EXTINGUISH_FIRE, SoundSource.PLAYERS, 0.7F, 1.4F);
        }
        map.ended(entity);
        entity.discard();
        game.server().getPlayerList().broadcastAll(new ClientboundPlayerInfoRemovePacket(List.of(entity.getUUID())));
        ServerPlayer owner = game.server().getPlayerList().getPlayer(entity.owner);
        if (owner != null) {
            consumeDevice(owner);
            markDevice(owner, !of(owner.getUUID()).isEmpty());
            // Nedenini söylemez.
            say(owner, "gone", entity.blockPosition().toShortString());
        }
    }

    /** Klon sona erdiğinde sahibinin envanterinden 1 klon cihazı tüketir. */
    private static void consumeDevice(ServerPlayer owner) {
        for (int i = 0; i < owner.getInventory().getContainerSize(); i++) {
            ItemStack item = owner.getInventory().getItem(i);
            if (item.is(ModItems.CLONE.get())) {
                item.shrink(1);
                return;
            }
        }
    }

    /** Aktif klon varken cihazda parıltı gösterir; yoksa parıltıyı kaldırır. */
    private static void markDevice(ServerPlayer owner, boolean active) {
        for (int i = 0; i < owner.getInventory().getContainerSize(); i++) {
            ItemStack item = owner.getInventory().getItem(i);
            if (item.is(ModItems.CLONE.get())) {
                if (active) {
                    item.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
                } else {
                    item.remove(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
                }
            }
        }
    }

    /** Çıkan oyuncunun bedenini bırakır. */
    public void leaveBody(ServerPlayer player) {
        Match match = game.match();
        PlayerState state = match == null || match.phase() != Phase.BATTLE || match.paused() || match.rules().leaveBody <= 0 ? null : match.player(player.getUUID());
        if (state == null || !state.alive() || state.protection() > 0 || !WorldGuard.isArena(player.level()) || match.atPeace(state.team())) {
            return;
        }
        CloneEntity entity = ModEntities.CLONE.get().create(game.arena(), EntitySpawnReason.TRIGGERED);
        if (entity == null) {
            return;
        }
        entity.owner = state.id();
        entity.team = state.team();
        entity.body = true;
        entity.snapTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
        entity.copy(player);
        entity.setHealth(player.getHealth());
        Clone clone = new Clone(this, entity);
        clone.left = match.rules().leaveBody;
        clone.enemyFace = new FakePlayer(game.arena(), new GameProfile(entity.getUUID(), player.getGameProfile().name(), player.getGameProfile().properties()));
        clone.teamFace = clone.enemyFace;
        bodies.put(state.id(), clone);
        for (ServerPlayer viewer : game.server().getPlayerList().getPlayers()) {
            if (viewer != player) {
                introduce(match, clone, viewer);
            }
        }
        game.arena().addFreshEntity(entity);
    }

    /** Dönen oyuncunun bedeni kalkar. */
    public void returned(UUID id) {
        Clone clone = bodies.remove(id);
        if (clone != null) {
            clone.entity.discard();
            game.server().getPlayerList().broadcastAll(new ClientboundPlayerInfoRemovePacket(List.of(clone.entity.getUUID())));
        }
    }

    static void died(CloneEntity entity) {
        GameService game = GameService.get();
        Clone clone = game == null ? null : game.clones().find(entity);
        if (clone != null && entity.body) {
            Match match = game.match();
            PlayerState killer = entity.getLastHurtByMob() instanceof ServerPlayer player ? match.player(player.getUUID()) : null;
            game.clones().returned(entity.owner);
            match.fall(entity.owner, killer == null ? null : killer.id(), killer == null ? null : killer.team(), false);
            game.handleEvents(match);
        } else if (clone != null) {
            game.clones().remove(clone, true);
        } else {
            entity.discard();
        }
    }

    public void removeAll(UUID owner) {
        List.copyOf(of(owner)).forEach(clone -> remove(clone, false));
    }

    public void vanish(Match match, List<TeamColor> teams) {
        all().stream().filter(clone -> teams.contains(clone.entity.team)).toList().forEach(clone -> remove(clone, false));
    }

    public void clear() {
        all().forEach(clone -> remove(clone, false));
        List.copyOf(bodies.keySet()).forEach(this::returned);
        clones.clear();
        controlled.clear();
    }

    /** Klona yalnız rakip, tuzak ve ortam zarar verir. */
    static boolean mayHurt(CloneEntity entity, DamageSource source) {
        GameService game = GameService.get();
        Match match = game == null ? null : game.match();
        if (match == null || match.phase() != Phase.BATTLE || match.paused() || entity.isRemoved()) {
            return false;
        }
        PlayerState attacker = source.getEntity() instanceof ServerPlayer player ? match.player(player.getUUID()) : null;
        return attacker == null || attacker.team() != entity.team && attacker.alive() && !match.truceBetween(attacker.team(), entity.team);
    }

    // --- Görevler

    private void order(Clone clone, Task task, Vec3 goal) {
        release(clone.entity.owner, clone);
        clone.task = task;
        clone.goal = goal;
        clone.entity.getNavigation().stop();
    }

    /** Menüden gelen emir. */
    public boolean order(ServerPlayer player, int number, String what) {
        List<Clone> own = of(player.getUUID());
        if (ready(player) == null || number < 1 || number > own.size()) {
            return false;
        }
        Clone clone = own.get(number - 1);
        switch (what) {
            case "git" -> order(clone, Task.GO, aim(player));
            case "dolas" -> order(clone, Task.WANDER, clone.entity.position());
            case "saldir" -> order(clone, Task.FEINT, clone.entity.position());
            case "don" -> order(clone, Task.BACK, player.position());
            case "kaldir" -> remove(clone, false);
            case "kontrol" -> {
                return control(player, clone);
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    public void tick(Match match) {
        if (match.phase() != Phase.BATTLE) {
            if (!clones.isEmpty() || !bodies.isEmpty()) {
                clear();
            }
            return;
        }
        if (match.paused()) {
            return;
        }
        for (UUID id : List.copyOf(bodies.keySet())) {
            if (--bodies.get(id).left <= 0) {
                returned(id);
            }
        }
        for (Clone clone : all()) {
            if (clone.entity.body) {
                continue;
            }
            PlayerState owner = match.player(clone.entity.owner);
            ServerPlayer player = game.server().getPlayerList().getPlayer(clone.entity.owner);
            if (owner == null || player == null || !owner.alive() || clone.entity.isRemoved()) {
                remove(clone, false);
                continue;
            }
            boolean steering = controlled.get(owner.id()) == clone;
            clone.left--;
            if (clone.attackCooldown > 0) {
                clone.attackCooldown--;
            }
            if (steering) {
                clone.controlLeft--;
                if (game.server().getTickCount() % 5 == 0 && player.connection.hasChannel(ControlPayload.TYPE)) {
                    PacketDistributor.sendToPlayer(player, new ControlPayload(clone.entity.getId(), player.getYRot(), player.getXRot(),
                            Math.min(clone.left, clone.controlLeft), match.rules().cloneControl, clone.entity.getHealth(), clone.entity.getMaxHealth()));
                }
            } else {
                clone.autoLeft--;
            }
            if (clone.left <= 0 || (steering ? clone.controlLeft : clone.autoLeft) <= 0 || clone.entity.getY() < match.layout().bottomY() - 4) {
                remove(clone, false);
                continue;
            }
            if (!steering) {
                think(match, clone, player);
            }
            if (game.server().getTickCount() % 4 == 0) {
                map.look(match, clone.entity);
            }
        }
    }

    /** Yolunu saniyede en çok bir kez arar; bulamazsa durup çevresine bakar. */
    private void think(Match match, Clone clone, ServerPlayer owner) {
        CloneEntity entity = clone.entity;
        int now = entity.tickCount;
        if (clone.task == Task.FEINT) {
            ServerPlayer enemy = nearest(match, entity);
            if (enemy != null) {
                entity.getLookControl().setLookAt(enemy, 30, 30);
                double distance = entity.distanceTo(enemy);
                entity.setSprinting(distance > 4);
                if (now % 10 == 0) {
                    entity.getNavigation().moveTo(enemy, distance > 4 ? 1.2 : 1);
                }
                if (distance < 3.2 && now % 12 == 0) {
                    // Sallar ama vurmaz.
                    entity.swing(InteractionHand.MAIN_HAND, entity.getMainHandItem().getAttackAnimation(), false);
                }
                return;
            }
        }
        entity.setSprinting(false);
        if (now % 20 != 0) {
            return;
        }
        switch (clone.task) {
            case GO -> {
                if (entity.position().distanceTo(clone.goal) > 1.5 && entity.getNavigation().isDone()) {
                    boolean found = entity.getNavigation().moveTo(clone.goal.x, clone.goal.y, clone.goal.z, 1);
                    if (!found) {
                        glance(entity);
                    }
                } else if (entity.getNavigation().isDone()) {
                    glance(entity);
                }
            }
            case WANDER, FEINT -> {
                if (entity.getNavigation().isDone() && entity.getRandom().nextInt(3) > 0) {
                    Vec3 next = DefaultRandomPos.getPos(entity, 8, 4);
                    if (next != null && next.distanceTo(clone.goal) < 14) {
                        entity.getNavigation().moveTo(next.x, next.y, next.z, 1);
                    } else {
                        glance(entity);
                    }
                }
            }
            case BACK -> {
                if (entity.distanceTo(owner) < 2.5) {
                    remove(clone, false);
                } else {
                    entity.getNavigation().moveTo(owner, 1.1);
                }
            }
        }
    }

    private static void glance(CloneEntity entity) {
        double angle = entity.getRandom().nextDouble() * Math.PI * 2;
        entity.getLookControl().setLookAt(entity.getX() + Math.cos(angle) * 6, entity.getEyeY(), entity.getZ() + Math.sin(angle) * 6);
    }

    private @Nullable ServerPlayer nearest(Match match, CloneEntity entity) {
        ServerPlayer best = null;
        for (PlayerState state : match.players()) {
            ServerPlayer player = game.server().getPlayerList().getPlayer(state.id());
            if (player != null && state.team() != entity.team && state.alive() && player.level() == entity.level() && entity.distanceTo(player) < 24
                    && (best == null || entity.distanceTo(player) < entity.distanceTo(best)) && entity.hasLineOfSight(player)) {
                best = player;
            }
        }
        return best;
    }

    // --- Kontrol

    private boolean control(ServerPlayer player, Clone clone) {
        if (clone.controlLeft <= 0 || !player.connection.hasChannel(ControlPayload.TYPE)) {
            return say(player, "no_control");
        }
        clone.entity.getNavigation().stop();
        clone.entity.steer = new CloneEntity.Steer(0, 0, false, false, false, clone.entity.getYRot(), 0);
        controlled.put(player.getUUID(), clone);
        // Sunucudaki kamera değişmez, yoksa oyun bedeni klonun yanına taşır.
        player.connection.send(new ClientboundSetCameraPacket(clone.entity));
        Match m = game.match();
        int maxCtrl = m == null ? 600 : m.rules().cloneControl;
        PacketDistributor.sendToPlayer(player, new ControlPayload(clone.entity.getId(), player.getYRot(), player.getXRot(),
                Math.min(clone.left, clone.controlLeft), maxCtrl, clone.entity.getHealth(), clone.entity.getMaxHealth()));
        return true;
    }

    public boolean controlling(UUID player) {
        return controlled.containsKey(player);
    }

    /** Kontrol edilen klonun kendisi; edilmiyorsa null. */
    public @Nullable CloneEntity steered(UUID player) {
        Clone clone = controlled.get(player);
        return clone == null ? null : clone.entity;
    }

    private void release(UUID owner, Clone clone) {
        if (controlled.get(owner) != clone) {
            return;
        }
        controlled.remove(owner);
        clone.entity.steer = null;
        ServerPlayer player = game.server().getPlayerList().getPlayer(owner);
        if (player != null) {
            player.connection.send(new ClientboundSetCameraPacket(player));
            if (player.connection.hasChannel(ControlPayload.TYPE)) {
                PacketDistributor.sendToPlayer(player, new ControlPayload(-1, player.getYRot(), player.getXRot(), 0, 0, 0, 0));
            }
        }
    }

    /** Bedene gelen hasar kontrolü anında bitirir ve klonu yok eder. */
    public void bodyHurt(UUID owner) {
        Clone clone = controlled.get(owner);
        if (clone != null) {
            remove(clone, true);
        }
    }

    public void steer(ServerPlayer player, SteerPayload keys) {
        Clone clone = controlled.get(player.getUUID());
        if (clone == null) {
            return;
        }
        if (keys.leave()) {
            release(player.getUUID(), clone);
            return;
        }
        CloneEntity entity = clone.entity;
        entity.steer = new CloneEntity.Steer(Math.clamp(keys.forward(), -1, 1), Math.clamp(keys.strafe(), -1, 1), keys.jump(), keys.sneak(), keys.sprint(),
                net.minecraft.util.Mth.wrapDegrees(keys.yaw()), Math.clamp(keys.pitch(), -90, 90));
        if (keys.swing() && clone.attackCooldown <= 0) {
            clone.attackCooldown = 8;
            entity.swing(InteractionHand.MAIN_HAND, entity.getMainHandItem().getAttackAnimation(), false);
            strikeFromClone(player, clone);
        }
        if (keys.use()) {
            BlockPos pos = entity.lookedAt(4);
            BlockState state = pos == null ? null : entity.level().getBlockState(pos);
            // Yalnız tahta kapı açabilir; sandık açamaz, blok koyamaz.
            if (state != null && state.getBlock() instanceof DoorBlock door && door.type().canOpenByHand()) {
                boolean open = !state.getValue(DoorBlock.OPEN);
                com.cayadev.kulesavasi.rules.Context.asSystem(() -> door.setOpen(entity, entity.level(), state, pos, open));
                game.traps().touched(entity, pos);
            }
        }
    }


    /** Klon gözünden 3.6 blokluk yakın dövüş saldırısı (#35). */
    private void strikeFromClone(ServerPlayer owner, Clone clone) {
        Match match = game.match();
        if (match == null || match.phase() != Phase.BATTLE || match.paused()) {
            return;
        }
        CloneEntity entity = clone.entity;
        ServerLevel level = game.arena();
        Vec3 eye = entity.getEyePosition();
        Vec3 look = entity.getLookAngle();
        Vec3 end = eye.add(look.scale(3.6));
        level.playSound(null, entity.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.7F, 1.15F);
        net.minecraft.world.entity.LivingEntity best = null;
        double bestDist = 3.7;
        for (net.minecraft.world.entity.LivingEntity candidate : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, entity.getBoundingBox().expandTowards(look.scale(3.8)).inflate(0.8))) {
            if (candidate == entity || candidate == owner || !candidate.isAlive()) {
                continue;
            }
            if (candidate instanceof ServerPlayer targetPlayer) {
                PlayerState ts = match.player(targetPlayer.getUUID());
                if (ts == null || !ts.alive() || ts.team() == entity.team || match.truceBetween(entity.team, ts.team())) {
                    continue;
                }
            } else if (candidate instanceof CloneEntity targetClone) {
                if (targetClone.team == entity.team || match.truceBetween(entity.team, targetClone.team)) {
                    continue;
                }
            }
            var hit = candidate.getBoundingBox().inflate(0.35).clip(eye, end);
            if (hit.isPresent()) {
                double d = eye.distanceTo(hit.get());
                if (d < bestDist) {
                    bestDist = d;
                    best = candidate;
                }
            }
        }
        if (best != null) {
            boolean hurt = best.hurtServer(level, level.damageSources().playerAttack(owner), 3.0F);
            if (hurt) {
                Vec3 push = new Vec3(look.x, 0.25, look.z).normalize().scale(0.38);
                best.push(push.x, push.y, push.z);
                level.playSound(null, best.blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 0.9F, 1.05F);
                level.sendParticles(ParticleTypes.CRIT, best.getX(), best.getEyeY() - 0.3, best.getZ(), 10, 0.3, 0.3, 0.3, 0.12);
                level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, best.getX(), best.getEyeY() - 0.2, best.getZ(), 3, 0.25, 0.25, 0.25, 0.05);
            }
        }
    }

    /** Rakiplerini görme etkisi klonu da oyuncu gibi gösterir. */
    public void reveal(Match match, TeamColor seer, int ticks) {
        for (Clone clone : all()) {
            if (clone.entity.team != seer) {
                game.guns().markEntity(match, seer, clone.entity.getUUID(), clone.entity.getId(), ticks);
            }
        }
    }

    // --- Menü

    public static PagePayload page(GameService game, ServerPlayer player, boolean open) {
        Match match = game.match();
        PlayerState state = match == null || !match.rules().clones ? null : match.player(player.getUUID());
        if (state == null) {
            return null;
        }
        List<Clone> own = game.clones().of(state.id());
        List<Component> text = new ArrayList<>();
        text.add(Component.translatable("kulesavasi.clone.count", own.size(), match.rules().cloneMax));
        if (state.cloneWait() > 0) {
            text.add(Component.translatable("kulesavasi.clone.wait", (state.cloneWait() + 19) / 20).withStyle(ChatFormatting.GRAY));
        }
        List<PagePayload.Entry> buttons = new ArrayList<>();
        for (int i = 0; i < own.size(); i++) {
            int number = i + 1;
            MutableComponent where = Component.literal(own.get(i).entity.blockPosition().toShortString());
            text.add(Component.translatable("kulesavasi.clone.line", number, where, clock(own.get(i).left)));
            for (String task : List.of("git", "dolas", "saldir", "don", "kontrol", "kaldir")) {
                buttons.add(new PagePayload.Entry(Component.translatable("kulesavasi.clone.task." + task, number), "klon " + number + " " + task, "", Component.translatable("kulesavasi.clone.task." + task + ".hint"),
                        true, true));
            }
        }
        buttons.add(new PagePayload.Entry(Component.translatable("kulesavasi.menu.page.harita"), "harita", "minecraft:filled_map", Component.empty(), true, false));
        return new PagePayload("klon", Component.translatable("item.kulesavasi.clone_device"), text, buttons, 3, open);
    }

    static String clock(int ticks) {
        int seconds = (ticks + 19) / 20;
        return seconds / 60 + ":" + String.format(java.util.Locale.ROOT, "%02d", seconds % 60);
    }

    /** Sahibinin panosundaki satırlar. */
    public List<Component> lines(UUID owner) {
        List<Component> lines = new ArrayList<>();
        int number = 1;
        for (Clone clone : of(owner)) {
            lines.add(Component.translatable("kulesavasi.clone.line", number++, clone.entity.blockPosition().toShortString(), clock(clone.left)).withStyle(ChatFormatting.AQUA));
        }
        return lines;
    }

    /** Arkadaşlarının ve kendinin klonları: isimlikte "Klon" yazar. */
    public List<UUID> named(TeamColor team) {
        return all().stream().filter(clone -> clone.entity.team == team && !clone.entity.body).map(clone -> clone.entity.getUUID()).toList();
    }

}
