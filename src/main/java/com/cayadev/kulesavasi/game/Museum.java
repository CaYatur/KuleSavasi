package com.cayadev.kulesavasi.game;

import com.cayadev.kulesavasi.KuleConfig;
import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.Box;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.rules.Context;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Eski arenaların gezildiği ayrı dünya. Arşivdeki görüntü buraya, arenadaki yerine kurulur; asıl arenaya ve arşiv dosyasına
 * dokunulmaz. Her arenanın yeri farklı olduğu için aynı anda birden çok arena durabilir.
 */
public final class Museum {
    /** Gezen, arenanın dışına bu kadar çıkabilir. */
    private static final int MARGIN = 32;

    private record Visit(UUID player, String team) {
    }

    private static final class Job {
        final Snapshots.Index index;
        final List<Visit> waiting = new ArrayList<>();
        ArrayDeque<Snapshots.Loaded> parts;
        int total = 1;
        ChunkQueue chunks;

        Job(Snapshots.Index index) {
            this.index = index;
        }
    }

    private final GameService game;
    /** Arenanın yeri: orada kurulu görüntü. Sunucu yeniden açılınca boştur, ilk gezen yeniden kurdurur. */
    private final Map<Integer, Snapshots.Index> shown = new HashMap<>();
    private Job job;

    Museum(GameService game) {
        this.game = game;
    }

    public static boolean is(Level level) {
        return level.dimension() == KuleSavasi.MUSEUM;
    }

    /** Gezerken yalnız kapılar açılır. */
    public static boolean usable(BlockState state) {
        return state.getBlock() instanceof DoorBlock || state.getBlock() instanceof TrapDoorBlock || state.getBlock() instanceof FenceGateBlock;
    }

    private ServerLevel level() {
        return game.server().getLevel(KuleSavasi.MUSEUM);
    }

    public Snapshots.Index find(String name) {
        for (Snapshots.Index index : Snapshots.list(game.backups().store().archive())) {
            if (index.name.equals(name)) {
                return index;
            }
        }
        return null;
    }

    /** @return sorun varsa mesaj anahtarı, yoksa boş */
    public String visit(ServerPlayer player, String name, String team) {
        if (level() == null) {
            return "kulesavasi.error.museum.world";
        }
        if (game.match() != null && game.match().phase() != Phase.LOBBY && game.match().player(player.getUUID()) != null) {
            return "kulesavasi.error.museum.in_match";
        }
        if (!player.isAlive()) {
            return "kulesavasi.error.museum.dead";
        }
        Snapshots.Index index = find(name);
        if (index == null || index.box == null) {
            return "kulesavasi.error.museum.missing";
        }
        Visit visit = new Visit(player.getUUID(), team);
        Snapshots.Index here = shown.get(index.originX);
        if (here != null && here.name.equals(name)) {
            enter(player, index, team);
            return "";
        }
        if (job != null) {
            if (!job.index.name.equals(name)) {
                return "kulesavasi.error.museum.busy";
            }
            job.waiting.add(visit);
            return "";
        }
        if (level().players().stream().anyMatch(other -> other != player && index.box.containsColumn(other.getBlockX(), other.getBlockZ()))) {
            return "kulesavasi.error.museum.taken";
        }
        Job next = new Job(index);
        next.waiting.add(visit);
        job = next;
        shown.remove(index.originX);
        player.sendSystemMessage(Component.translatable("kulesavasi.museum.loading").withStyle(ChatFormatting.GRAY));
        game.backups().load(index, parts -> {
            if (parts == null) {
                tell(next, Component.translatable("kulesavasi.error.museum.missing").withStyle(ChatFormatting.RED));
                job = null;
                return;
            }
            KuleSavasi.LOGGER.info("Arşiv {} okundu, {} parça kuruluyor", index.name, parts.size());
            next.chunks = new ChunkQueue(level());
            for (Snapshots.Loaded part : parts) {
                next.chunks.ask(part.x(), part.z());
            }
            next.parts = new ArrayDeque<>(parts);
            next.total = Math.max(1, parts.size());
        });
        return "";
    }

    private void tell(Job done, Component message) {
        for (Visit visit : done.waiting) {
            ServerPlayer player = game.server().getPlayerList().getPlayer(visit.player());
            if (player != null) {
                player.sendSystemMessage(message);
            }
        }
    }

    void tick() {
        if (job != null && job.parts != null) {
            build();
        }
        ServerLevel level = level();
        if (level == null || level.players().isEmpty()) {
            return;
        }
        for (ServerPlayer player : List.copyOf(level.players())) {
            hold(player);
        }
        if (level.getRainLevel(1) > 0) {
            level.setRainLevel(0);
            level.setThunderLevel(0);
        }
    }

    private void build() {
        long end = System.nanoTime() + KuleConfig.BUILD_MILLIS.get() * 1_000_000L;
        Job now = job;
        now.chunks.tick();
        Context.asSystem(() -> {
            int skipped = 0;
            while (skipped < now.parts.size() && System.nanoTime() < end) {
                Snapshots.Loaded part = now.parts.poll();
                if (!now.chunks.ready(part.x(), part.z())) {
                    // Dünyanın bu parçası arka planda üretiliyor, sunucu onu beklemez.
                    now.parts.add(part);
                    skipped++;
                    continue;
                }
                Backups.apply(level(), opened(part, now.index.groundY), now.index.box, 0, 0, (x, y, z) -> true);
            }
        });
        if (game.server().getTickCount() % 10 == 0) {
            int percent = 100 - now.parts.size() * 100 / now.total;
            for (Visit visit : now.waiting) {
                ServerPlayer player = game.server().getPlayerList().getPlayer(visit.player());
                if (player != null) {
                    player.sendOverlayMessage(Component.translatable("kulesavasi.museum.building", percent));
                }
            }
        }
        if (now.parts.isEmpty()) {
            job = null;
            KuleSavasi.LOGGER.info("Arşiv {} kuruldu, bekleyen {} kişi", now.index.name, now.waiting.size());
            shown.put(now.index.originX, now.index);
            for (Visit visit : now.waiting) {
                ServerPlayer player = game.server().getPlayerList().getPlayer(visit.player());
                if (player != null && !(game.match() != null && game.match().phase() != Phase.LOBBY && game.match().player(player.getUUID()) != null)) {
                    enter(player, now.index, visit.team());
                }
            }
        }
    }

    /** Savaş başında alınan görüntüde orta duvar ayaktadır; gezerken açıktır. */
    private static Snapshots.Loaded opened(Snapshots.Loaded part, int groundY) {
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int i = 0; i < part.sections().length; i++) {
            BlockState[] states = part.sections()[i];
            int base = (part.minSection() + i) * 16;
            for (int n = 0; states != null && n < 4096; n++) {
                if (states[n] == ArenaBuilder.MIDDLE && base + (n >> 8) > groundY) {
                    states[n] = air;
                }
            }
        }
        return part;
    }

    private void enter(ServerPlayer player, Snapshots.Index index, String team) {
        Box box = index.box;
        int x = box.centerX();
        int z = box.centerZ();
        for (Snapshots.TeamInfo info : index.teams) {
            if (info.color.equals(team) && info.area != null) {
                x = info.area.centerX();
                z = info.area.centerZ();
            }
        }
        Vec3 spot = Players.safeSpot(level(), x, index.groundY + 1, z, box.maxY());
        game.players().tour(player, level(), spot);
        player.sendSystemMessage(Pages.describeArchive(index));
        player.sendSystemMessage(Component.translatable("kulesavasi.museum.welcome").withStyle(ChatFormatting.GRAY));
    }

    /** Gezen zarar görmez, uçabilir ve arenanın çevresinden uzaklaşmaz. */
    private void hold(ServerPlayer player) {
        if (!player.hasData(ModAttachments.OUTSIDE)) {
            // Komutla gelen kurucuya karışılmaz.
            return;
        }
        if (!player.getAbilities().mayfly || !player.getAbilities().invulnerable) {
            player.getAbilities().mayfly = true;
            player.getAbilities().invulnerable = true;
            player.onUpdateAbilities();
        }
        player.getFoodData().setFoodLevel(20);
        Snapshots.Index here = null;
        for (Snapshots.Index index : shown.values()) {
            if (index.box.expandSides(MARGIN).containsColumn(player.getBlockX(), player.getBlockZ())) {
                here = index;
            }
        }
        if (here != null && player.getY() > here.groundY - 110 || shown.isEmpty()) {
            return;
        }
        Box box = here == null ? shown.values().stream().min(java.util.Comparator.comparingInt(index -> Math.abs(index.originX - player.getBlockX()))).orElseThrow().box
                : here.box;
        double x = Math.clamp(player.getX(), box.minX() + 1.0, box.maxX());
        double z = Math.clamp(player.getZ(), box.minZ() + 1.0, box.maxZ());
        player.teleportTo(x, Math.clamp(player.getY(), box.minY() + 2, box.maxY() + 60), z);
    }

    public boolean touring(ServerPlayer player) {
        return is(player.level()) && player.hasData(ModAttachments.OUTSIDE);
    }

    @SubscribeEvent
    public static void onEntity(PlayerInteractEvent.EntityInteract event) {
        if (is(event.getLevel())) {
            event.setCanceled(true);
        }
    }
}
