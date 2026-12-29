package com.cayadev.kulesavasi.game;

import com.cayadev.kulesavasi.KuleConfig;
import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.Box;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.Stat;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.show.Awards;
import com.cayadev.kulesavasi.core.show.Dance;
import com.cayadev.kulesavasi.core.show.ShowClock;
import com.cayadev.kulesavasi.rules.WorldGuard;
import com.cayadev.kulesavasi.show.MusicStore;
import com.cayadev.kulesavasi.show.ShowPayloads;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Raunt sonu gösterisinin sunucu tarafı. Bomba ve sahne yalnız istemcilerin ekranında vardır; burada hiçbir blok, varlık
 * veya eşya değişmez. Sunucunun işi saati tutmak, izleyenleri arenanın üstünde hayalet olarak bekletmek ve bitince her
 * birini tam bıraktığı yere, bıraktığı oyun kipiyle geri koymaktır.
 */
public final class Show {
    /** İzleyenin beklediği yerin zeminden yüksekliği; kameranın yeriyle ilgisi yoktur. */
    private static final int WAIT_HEIGHT = 110;
    private static final int SYNC_EVERY = 20;
    private static final int MOST_STARS = 24;
    private static final int GOLD = 0xFFC83A;

    /** İzleyenin bıraktığı yer ve oyun kipi. Oyuncuyla birlikte kaydedilir; sunucu kapansa da kaybolmaz. */
    public record Seat(ResourceKey<Level> world, Vec3 position, float yaw, float pitch, GameType mode) {
        static final Seat EMPTY = new Seat(Level.OVERWORLD, Vec3.ZERO, 0, 0, GameType.SURVIVAL);
        static final Codec<Seat> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Level.RESOURCE_KEY_CODEC.fieldOf("world").forGetter(Seat::world),
                Vec3.CODEC.fieldOf("position").forGetter(Seat::position),
                Codec.FLOAT.fieldOf("yaw").forGetter(Seat::yaw),
                Codec.FLOAT.fieldOf("pitch").forGetter(Seat::pitch),
                GameType.CODEC.fieldOf("mode").forGetter(Seat::mode)
        ).apply(instance, Seat::new));
    }

    private static final DeferredRegister<AttachmentType<?>> TYPES = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, KuleSavasi.ID);
    private static final Supplier<AttachmentType<Seat>> SEAT = TYPES.register("show_seat",
            () -> AttachmentType.builder(() -> Seat.EMPTY).serialize(Seat.CODEC.fieldOf("value")).copyOnDeath().build());

    private final GameService game;
    private final MusicStore music;
    private final Set<UUID> viewers = new HashSet<>();
    private final Set<UUID> votes = new HashSet<>();
    /** Savaşı dışarıdan izleyenler; gösteriyi de görürler. */
    private final Set<UUID> guests = new HashSet<>();
    private final Map<UUID, Integer> lastDance = new HashMap<>();
    private final Map<UUID, ShowPayloads.Star> stars = new LinkedHashMap<>();
    private ShowClock clock;
    private ShowPayloads.Start script;
    private Match match;
    private Phase phase;
    /** Tek kişinin kendine açtığı deneme; maçı bekletmez. */
    private boolean trial;

    Show(GameService game, Path folder) {
        this.game = game;
        this.music = new MusicStore(game.server(), folder);
    }

    /** Modun kurucusundan bir kez çağrılır. */
    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
        modBus.addListener(ShowPayloads::register);
        NeoForge.EVENT_BUS.register(Show.class);
    }

    public MusicStore music() {
        return music;
    }

    public boolean running() {
        return clock != null;
    }

    /** Raunt arası sayacı gösteri bitene kadar durur. */
    public boolean holdsClock() {
        return clock != null && !trial && phase == Phase.ENDED;
    }

    /** Oyuncu şu an gösteriyi izliyor; onu yerinden oynatan hiçbir iş çalışmaz. */
    public boolean holds(ServerPlayer player) {
        return clock != null && viewers.contains(player.getUUID());
    }

    /** Testler için: gösterinin saati, yoksa -1. */
    public int elapsed() {
        return clock == null ? -1 : clock.elapsed();
    }

    // --- Başlangıç ve bitiş

    void phase(Match changed, Phase from, Phase to) {
        cancel();
        guests.clear();
        if (to == Phase.ENDED && from == Phase.BATTLE) {
            for (ServerPlayer player : game.server().getPlayerList().getPlayers()) {
                if (game.outsiders().present(player)) {
                    guests.add(player.getUUID());
                }
            }
        }
    }

    /** @return gösteri oynanmayacaksa false; sonuç hemen duyurulur */
    boolean start(Match ended) {
        if (!KuleConfig.SHOW_ENABLED.get() || ended.stoppedByHand() || game.arena() == null) {
            return false;
        }
        return begin(ended, null);
    }

    /** Biten rauntun gösterisini baştan oynatır. */
    public boolean replay() {
        Match now = game.match();
        return now != null && now.phase() == Phase.ENDED && clock == null && !game.backups().busy() && begin(now, null);
    }

    /** Yalnız isteyene, sahnede tek başına. */
    public boolean rehearse(ServerPlayer player) {
        Match now = game.match();
        boolean calm = now != null && (now.phase() == Phase.LOBBY || now.phase() == Phase.BUILD || now.phase() == Phase.ENDED);
        return calm && now.arenaReady() && clock == null && !game.backups().busy() && begin(now, player);
    }

    private boolean begin(Match now, ServerPlayer alone) {
        List<ServerPlayer> watching = new ArrayList<>();
        for (ServerPlayer player : game.server().getPlayerList().getPlayers()) {
            boolean mine = alone == null ? now.player(player.getUUID()) != null || guests.contains(player.getUUID()) : player == alone;
            if (mine && !player.hasDisconnected() && player.connection.hasChannel(ShowPayloads.Start.TYPE)) {
                watching.add(player);
            }
        }
        if (watching.isEmpty()) {
            return false;
        }
        match = now;
        phase = now.phase();
        trial = alone != null;
        clock = new ShowClock(KuleConfig.SHOW_BOMB.get() * 20, KuleConfig.SHOW_STAGE.get() * 20);
        script = write(now, alone);
        KuleSavasi.LOGGER.info("Raunt sonu gösterisi başladı: {} izleyen, {} kişi sahnede, müzik {}", watching.size(), stars.size(),
                script.music().hash().isEmpty() ? script.music().tune() : "yüklenen");
        watching.forEach(this::admit);
        return true;
    }

    private ShowPayloads.Start write(Match now, ServerPlayer alone) {
        int seed = game.server().getTickCount() * 31 + now.round();
        List<PlayerState> onStage = alone == null ? Awards.stars(now, MOST_STARS) : List.of();
        Awards.Mvp mvp = Awards.mvp(onStage, seed);
        TeamColor winner = alone == null ? now.winner() : null;
        stars.clear();
        if (mvp != null) {
            // MVP listenin başında, kürsüde durur.
            onStage = new ArrayList<>(onStage);
            onStage.sort(java.util.Comparator.comparing(state -> !state.id().equals(mvp.chosen().id())));
        }
        for (PlayerState state : onStage) {
            star(state.id(), state.name(), state.team().rgb(), Awards.proud(state));
        }
        PlayerState self = alone == null ? null : now.player(alone.getUUID());
        if (alone != null) {
            star(alone.getUUID(), alone.getScoreboardName(), self == null ? GOLD : self.team().rgb(), self == null ? null : Awards.proud(self));
        }
        List<ShowPayloads.Prize> prizes = new ArrayList<>();
        if (alone == null) {
            for (Awards.Entry entry : Awards.awards(now)) {
                prizes.add(new ShowPayloads.Prize(entry.award(), entry.value(), entry.holders().stream().map(ShowPayloads.Name::of).toList()));
            }
        }
        ShowPayloads.Music song;
        if (mvp != null) {
            song = music.of(mvp.chosen().id(), mvp.chosen().name());
        } else if (alone != null) {
            song = music.of(alone.getUUID(), alone.getScoreboardName());
        } else {
            // MVP yoksa kimsenin seçimi çalmaz.
            var tunes = com.cayadev.kulesavasi.core.show.Tune.values();
            song = new ShowPayloads.Music("", tunes[Math.floorMod(seed, tunes.length)].id(), "");
        }
        Vec3 center = BattleField.center(now);
        Box inner = now.layout().inner();
        return new ShowPayloads.Start(0, clock.bombTicks(), clock.stageTicks(), center.x, center.y, center.z, inner.sizeX() / 2F, inner.sizeZ() / 2F, seed,
                winner == null ? "" : now.team(winner).name(), winner == null ? self == null ? GOLD : self.team().rgb() : winner.rgb(), List.copyOf(stars.values()),
                mvp == null ? List.of() : mvp.tied().stream().map(ShowPayloads.Name::of).toList(), mvp == null ? 0 : mvp.score(),
                mvp == null ? List.of() : mvp.reasons().stream().map(ShowPayloads.Line::of).toList(), prizes, song);
    }

    private void star(UUID id, String name, int color, Awards.Reason best) {
        ServerPlayer player = game.server().getPlayerList().getPlayer(id);
        List<ItemStack> armor = new ArrayList<>();
        for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
            armor.add(player == null ? ItemStack.EMPTY : player.getItemBySlot(slot).copy());
        }
        stars.put(id, new ShowPayloads.Star(id, name, color, Dance.ALKIS.ordinal(), armor, best == null ? List.of() : List.of(ShowPayloads.Line.of(best))));
    }

    /** Oyuncunun yerini saklar ve gösteriye alır. */
    private void admit(ServerPlayer player) {
        player.closeContainer();
        player.stopRiding();
        if (player.getCamera() != player) {
            player.setCamera(player);
        }
        if (!player.hasData(SEAT)) {
            player.setData(SEAT, new Seat(player.level().dimension(), player.position(), player.getYRot(), player.getXRot(), player.gameMode.getGameModeForPlayer()));
        }
        viewers.add(player.getUUID());
        wait(player);
        PacketDistributor.sendToPlayer(player, new ShowPayloads.Start(clock.elapsed(), script.bombTicks(), script.stageTicks(), script.x(), script.y(), script.z(),
                script.halfX(), script.halfZ(), script.seed(), script.winner(), script.color(), List.copyOf(stars.values()), script.mvp(), script.points(), script.reasons(),
                script.prizes(), script.music()));
    }

    private void wait(ServerPlayer player) {
        Players.setMode(player, GameType.SPECTATOR);
        player.teleportTo(game.arena(), script.x(), script.y() + WAIT_HEIGHT, script.z(), Set.of(), 0, 90, true);
        Players.calm(player);
    }

    /** İzleyeni bıraktığı yere koyar. Kaç kez çağrılırsa çağrılsın sonuç aynıdır. */
    private void seat(ServerPlayer player) {
        if (!player.hasData(SEAT)) {
            return;
        }
        Seat seat = player.getData(SEAT);
        player.removeData(SEAT);
        ServerLevel level = game.server().getLevel(seat.world());
        if (level != null) {
            player.teleportTo(level, seat.position().x, seat.position().y, seat.position().z, Set.of(), seat.yaw(), seat.pitch(), true);
        }
        Players.setMode(player, seat.mode());
        Players.calm(player);
    }

    /** Gösteriyi hemen bitirir ve herkesi yerine koyar; duyuru yapmaz. */
    void cancel() {
        if (clock == null) {
            return;
        }
        List<UUID> all = List.copyOf(viewers);
        clock = null;
        script = null;
        match = null;
        viewers.clear();
        votes.clear();
        stars.clear();
        lastDance.clear();
        for (UUID id : all) {
            ServerPlayer player = game.server().getPlayerList().getPlayer(id);
            if (player != null) {
                seat(player);
                send(player, new ShowPayloads.End());
            }
        }
    }

    private void finish() {
        Match ended = match;
        boolean announce = !trial;
        List<UUID> all = List.copyOf(viewers);
        cancel();
        guests.clear();
        for (UUID id : all) {
            ServerPlayer player = game.server().getPlayerList().getPlayer(id);
            if (player != null) {
                game.players().sync(player);
            }
        }
        if (announce) {
            game.finished(ended);
        }
    }

    // --- Her tick

    void tick() {
        music.tick();
        if (clock == null) {
            return;
        }
        if (game.match() != match || match.phase() != phase || game.backups().busy()) {
            cancel();
            return;
        }
        clock.tick();
        if (clock.scene() == ShowClock.Scene.OVER) {
            finish();
            return;
        }
        for (UUID id : viewers) {
            ServerPlayer player = game.server().getPlayerList().getPlayer(id);
            if (player == null) {
                continue;
            }
            boolean away = !WorldGuard.isArena(player.level()) || player.position().distanceToSqr(script.x(), script.y() + WAIT_HEIGHT, script.z()) > 4;
            if (away || !player.isSpectator()) {
                wait(player);
            } else if (player.getCamera() != player) {
                player.setCamera(player);
            }
        }
        if (clock.elapsed() % SYNC_EVERY == 0) {
            sync();
        }
    }

    private void sync() {
        all(new ShowPayloads.Sync(clock.elapsed(), votes.size(), viewers.size()));
    }

    private void all(CustomPacketPayload payload) {
        for (UUID id : viewers) {
            ServerPlayer player = game.server().getPlayerList().getPlayer(id);
            if (player != null) {
                send(player, payload);
            }
        }
    }

    private static void send(ServerPlayer player, CustomPacketPayload payload) {
        if (player.connection.hasChannel(payload.type())) {
            PacketDistributor.sendToPlayer(player, payload);
        }
    }

    // --- Oyuncunun istekleri

    public void dance(ServerPlayer player, int dance) {
        ShowPayloads.Star star = clock == null ? null : stars.get(player.getUUID());
        int now = game.server().getTickCount();
        if (star == null || clock.scene() != ShowClock.Scene.STAGE || !viewers.contains(player.getUUID()) || now - lastDance.getOrDefault(player.getUUID(), -100) < 4) {
            return;
        }
        lastDance.put(player.getUUID(), now);
        int chosen = Dance.of(dance).ordinal();
        stars.put(star.id(), new ShowPayloads.Star(star.id(), star.name(), star.color(), chosen, star.armor(), star.best()));
        all(new ShowPayloads.Danced(star.id(), chosen));
    }

    /** İzleyenlerin hepsi isterse bulunulan sahne atlanır. */
    public void vote(ServerPlayer player) {
        if (clock == null || !viewers.contains(player.getUUID()) || !votes.add(player.getUUID())) {
            return;
        }
        count();
    }

    private void count() {
        votes.retainAll(viewers);
        if (ShowClock.skips(votes.size(), viewers.size())) {
            votes.clear();
            clock.skip();
        }
        sync();
    }

    /** Kurucu oy beklemeden atlar. */
    public boolean skip() {
        if (clock == null) {
            return false;
        }
        votes.clear();
        clock.skip();
        sync();
        return true;
    }

    // --- Çıkma ve dönme

    /** Gösteri sırasında çıkmış veya sunucu kapanmış oyuncu önce yerine konur. */
    void login(ServerPlayer player) {
        seat(player);
        music.joined(player);
    }

    /** Maçtaki oyuncu süren gösteriye kaldığı yerden katılır. */
    void join(ServerPlayer player) {
        if (clock != null && !trial && match.player(player.getUUID()) != null && player.connection.hasChannel(ShowPayloads.Start.TYPE)) {
            admit(player);
            sync();
        }
    }

    void logout(ServerPlayer player) {
        music.left(player.getUUID());
        if (clock == null || !viewers.remove(player.getUUID())) {
            return;
        }
        // Yeri kayıtta kalır, dönünce oraya konur. Sahnedeki yeri boşalmaz, gösteri ötekiler için sürer.
        if (viewers.isEmpty()) {
            finish();
        } else {
            count();
        }
    }

    // --- Olaylar

    /** Verilen gerçek hasar: zırh ve kalkandan sonra, rakibin kalan canını aşmadan. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent.Pre event) {
        GameService game = GameService.get();
        Match now = game == null ? null : game.match();
        if (now == null || now.phase() != Phase.BATTLE || !(event.getEntity() instanceof ServerPlayer victim) || !WorldGuard.isArena(victim.level())) {
            return;
        }
        UUID attacker = Players.attackerOf(event.getSource());
        PlayerState by = attacker == null ? null : now.player(attacker);
        PlayerState hurt = now.player(victim.getUUID());
        if (by == null || hurt == null || by.team() == hurt.team() || !hurt.alive()) {
            return;
        }
        double dealt = Math.min(event.getNewDamage(), victim.getHealth() + victim.getAbsorptionAmount());
        if (dealt > 0) {
            by.count(Stat.DAMAGE, (int) Math.round(dealt * 10));
        }
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("kule").then(Commands.literal("gosteri").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("oynat").executes(context -> answer(context.getSource(), GameService.get().show().replay(), "kulesavasi.show.cannot_replay")))
                .then(Commands.literal("dene").executes(context -> answer(context.getSource(),
                        GameService.get().show().rehearse(context.getSource().getPlayerOrException()), "kulesavasi.show.cannot_try")))
                .then(Commands.literal("gec").executes(context -> answer(context.getSource(), GameService.get().show().skip(), "kulesavasi.show.none")))));
    }

    private static int answer(net.minecraft.commands.CommandSourceStack source, boolean done, String problem) {
        if (!done) {
            source.sendFailure(Component.translatable(problem).withStyle(ChatFormatting.RED));
        }
        return done ? 1 : 0;
    }
}
