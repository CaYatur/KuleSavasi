package com.cayadev.kulesavasi.game;

import com.cayadev.kulesavasi.KuleConfig;
import com.cayadev.kulesavasi.core.ArenaLayout;
import com.cayadev.kulesavasi.core.Box;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.Zone;
import com.cayadev.kulesavasi.core.ZoneType;
import com.cayadev.kulesavasi.rules.WorldGuard;
import com.cayadev.kulesavasi.trap.Disguised;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockDestructionPacket;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundBlockEventPacket;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.ticks.LevelChunkTicks;

/**
 * Oyuncunun bilgisayarına neyin gittiğine karar verir. Yapımda rakip alandan hiçbir şey gitmez. Savaşta
 * rakip alan görünür, ama altı yanı da kapalı bloklar taş olarak gider; bir yanı açılınca gerçeği gönderilir.
 */
public final class Veil {
    private static final BlockState PLAIN = Blocks.STONE.defaultBlockState();
    private static final Direction[] SIDES = Direction.values();

    /** Aynı tick içinde birden çok rakibe giden parça bir kez hazırlanır. */
    private static final Map<Long, ClientboundLevelChunkWithLightPacket> PREPARED = new HashMap<>();
    private static int preparedAt = -1;
    /** Ölçüm: gizlemeye harcanan süre (nanosaniye) ve hazırlanan parça sayısı. */
    public static long spent;
    public static int prepared;

    private Veil() {
    }

    // --- Yapım: rakip alan hiç gönderilmez

    /** Bu parça şu an oyuncudan gizli mi. */
    public static boolean hidden(ServerPlayer player, int chunkX, int chunkZ) {
        GameService game = GameService.get();
        Match match = game == null ? null : game.match();
        if (match == null || !WorldGuard.isArena(player.level())
                || !outsider(match, player) && (match.phase() != Phase.BUILD && match.phase() != Phase.COUNTDOWN || !KuleConfig.HIDE_CHUNKS.get())) {
            return false;
        }
        return foreign(match, player, chunkX, chunkZ);
    }

    /** Maç sürerken içeride olan ama maçta olmayan kişi hiçbir takımın alanını görmez. */
    private static boolean outsider(Match match, ServerPlayer player) {
        return match.phase().running() && match.player(player.getUUID()) == null;
    }

    /** Parçada rakip alandan sütun var ve kendi alanından yok mu. */
    private static boolean foreign(Match match, ServerPlayer player, int chunkX, int chunkZ) {
        PlayerState state = match.player(player.getUUID());
        ArenaLayout layout = match.layout();
        boolean enemy = false;
        for (int slot = 0; slot < layout.slots(); slot++) {
            TeamColor owner = layout.owner(slot);
            Box area = layout.area(slot);
            if (owner == null || chunkX < area.minX() >> 4 || chunkX > area.maxX() >> 4 || chunkZ < area.minZ() >> 4 || chunkZ > area.maxZ() >> 4) {
                continue;
            }
            if (state != null && state.team() == owner) {
                return false;
            }
            enemy = true;
        }
        return enemy;
    }

    /** Yapım sürerken takıma katılan oyuncunun parçalarını yeni takımına göre yeniden gönderir ya da gizler. */
    public static void refresh(ServerPlayer player) {
        GameService game = GameService.get();
        Match match = game == null ? null : game.match();
        if (match == null || !WorldGuard.isArena(player.level()) || !KuleConfig.HIDE_CHUNKS.get()
                || match.phase() != Phase.BUILD && match.phase() != Phase.COUNTDOWN) {
            return;
        }
        ServerLevel level = player.level();
        player.getChunkTrackingView().forEach(pos -> {
            if (foreign(match, player, pos.x(), pos.z())) {
                player.connection.chunkSender.dropChunk(player, pos);
            } else {
                LevelChunk chunk = level.getChunkSource().getChunkNow(pos.x(), pos.z());
                if (chunk != null) {
                    player.connection.chunkSender.markChunkPendingToSend(chunk);
                }
            }
        });
    }

    /** Aşama değişince gizlenen parçalar istemciden silinir, açılanlar gönderilir. */
    static void phaseChanged(GameService game, Match match, Phase from, Phase to) {
        boolean hide = to == Phase.BUILD && from != Phase.COUNTDOWN;
        boolean reveal = to == Phase.OPENING;
        if (!hide && !reveal || !KuleConfig.HIDE_CHUNKS.get()) {
            return;
        }
        for (ServerPlayer player : game.arena().players()) {
            resend(match, player, hide);
        }
    }

    private static void resend(Match match, ServerPlayer player, boolean hide) {
        ServerLevel level = player.level();
        player.getChunkTrackingView().forEach(pos -> {
            if (!foreign(match, player, pos.x(), pos.z())) {
                return;
            }
            if (hide) {
                player.connection.chunkSender.dropChunk(player, pos);
            } else {
                LevelChunk chunk = level.getChunkSource().getChunkNow(pos.x(), pos.z());
                if (chunk != null) {
                    player.connection.chunkSender.markChunkPendingToSend(chunk);
                }
            }
        });
    }

    /** Parça açılınca veya gizlenince yerinde duran varlıklar kendiliğinden yenilenmez. */
    static void tick(GameService game) {
        ServerLevel arena = game.arena();
        if (arena == null || game.server().getTickCount() % 20 != 0 || arena.players().isEmpty()) {
            return;
        }
        for (ChunkMap.TrackedEntity tracked : List.copyOf(arena.getChunkSource().chunkMap.entityMap.values())) {
            tracked.updatePlayers(arena.players());
        }
    }

    // --- Savaş: kapalı bloklar taş görünür

    /** Rakibin gözüyle bakılan alan mı. */
    private static boolean veiled(Match match, TeamColor viewer, int x, int y, int z) {
        Zone zone = match.zoneAt(x, y, z);
        return zone.type() == ZoneType.TEAM_AREA && zone.owner() != viewer;
    }

    private static boolean veiling(Match match) {
        return (match.phase() == Phase.OPENING || match.phase() == Phase.BATTLE || match.phase() == Phase.ENDED) && KuleConfig.HIDE_CLOSED.get();
    }

    /** Gösterilmesi bir şey ele verir mi. */
    private static boolean telling(BlockState state) {
        return !state.isAir() && !state.is(Blocks.STONE) && !state.is(Blocks.DIRT) && !state.is(Blocks.GRASS_BLOCK) && !state.is(Blocks.BEDROCK);
    }

    private static boolean solid(ServerLevel level, BlockPos pos) {
        if (level.isOutsideBuildHeight(pos)) {
            return true;
        }
        LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        return chunk == null || chunk.getBlockState(pos).isSolidRender();
    }

    private static boolean closed(ServerLevel level, BlockPos pos) {
        BlockPos.MutableBlockPos side = new BlockPos.MutableBlockPos();
        for (Direction direction : SIDES) {
            if (!solid(level, side.setWithOffset(pos, direction))) {
                return false;
            }
        }
        return true;
    }

    /** Rakibin göreceği blok. Çekirdek hiçbir zaman kendisi olarak gitmez. */
    private static BlockState shown(ServerLevel level, BlockPos pos, BlockState real) {
        if (real.getBlock() instanceof Disguised hidden) {
            real = hidden.disguise(level, pos, real);
        }
        return telling(real) && closed(level, pos) ? PLAIN : real;
    }

    /** Bir blok açılınca arkasındakilerin gerçeği gönderilir. */
    public static void changed(Level level, BlockPos pos, BlockState old, BlockState next) {
        GameService game = GameService.get();
        Match match = game == null ? null : game.match();
        if (match == null || !veiling(match) || !old.isSolidRender() || next.isSolidRender()) {
            return;
        }
        for (Direction direction : SIDES) {
            BlockPos side = pos.relative(direction);
            if (match.zoneAt(side.getX(), side.getY(), side.getZ()).type() == ZoneType.TEAM_AREA && telling(level.getBlockState(side))) {
                ((ServerLevel) level).getChunkSource().blockChanged(side);
            }
        }
    }

    // --- Giden paketler

    /** @return gönderilecek paket; hiç gönderilmeyecekse null */
    public static Packet<?> filter(ServerPlayer player, Packet<?> packet) {
        GameService game = GameService.get();
        Match match = game == null ? null : game.match();
        if (match == null || match.phase() == Phase.LOBBY || !game.server().isSameThread() || !WorldGuard.isArena(player.level())) {
            return packet;
        }
        if (packet instanceof ClientboundBundlePacket bundle) {
            return filterBundle(player, bundle);
        }
        boolean building = match.phase() == Phase.BUILD || match.phase() == Phase.COUNTDOWN || outsider(match, player);
        boolean veiling = !building && veiling(match);
        if (!building && !veiling) {
            return packet;
        }
        if (building) {
            return switch (packet) {
                case ClientboundSoundPacket sound -> seen(player, sound.getX(), sound.getZ()) ? packet : null;
                case ClientboundSoundEntityPacket sound -> {
                    Entity source = player.level().getEntity(sound.getId());
                    yield source == null || seen(player, source.getX(), source.getZ()) ? packet : null;
                }
                case ClientboundLevelParticlesPacket particles -> seen(player, particles.x(), particles.z()) ? packet : null;
                case ClientboundLevelEventPacket event -> event.isGlobalEvent() || seen(player, event.getPos().getX(), event.getPos().getZ()) ? packet : null;
                case ClientboundExplodePacket explosion -> seen(player, explosion.center().x, explosion.center().z) ? packet : null;
                case ClientboundBlockDestructionPacket crack -> seen(player, crack.getPos().getX(), crack.getPos().getZ()) ? packet : null;
                case ClientboundBlockEventPacket event -> seen(player, event.getPos().getX(), event.getPos().getZ()) ? packet : null;
                case ClientboundBlockUpdatePacket update -> seen(player, update.getPos().getX(), update.getPos().getZ()) ? packet : null;
                case ClientboundBlockEntityDataPacket data -> seen(player, data.getPos().getX(), data.getPos().getZ()) ? packet : null;
                default -> packet;
            };
        }
        PlayerState state = match.player(player.getUUID());
        TeamColor viewer = state == null ? null : state.team();
        return switch (packet) {
            case ClientboundLevelChunkWithLightPacket chunk -> foreign(match, player, chunk.x(), chunk.z())
                    ? prepare(player.level(), match, viewer, chunk) : packet;
            case ClientboundBlockUpdatePacket update -> {
                BlockPos pos = update.getPos();
                BlockState shown = veiled(match, viewer, pos.getX(), pos.getY(), pos.getZ()) ? shown(player.level(), pos, update.getBlockState()) : update.getBlockState();
                yield shown == update.getBlockState() ? packet : new ClientboundBlockUpdatePacket(pos, shown);
            }
            case ClientboundSectionBlocksUpdatePacket update -> filterSection(player.level(), match, viewer, update);
            case ClientboundBlockEntityDataPacket data -> {
                BlockPos pos = data.getPos();
                boolean core = player.level().getBlockState(pos).getBlock() instanceof Disguised;
                yield veiled(match, viewer, pos.getX(), pos.getY(), pos.getZ()) && (core || closed(player.level(), pos)) ? null : packet;
            }
            default -> packet;
        };
    }

    private static boolean seen(ServerPlayer player, double x, double z) {
        return !hidden(player, SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
    }

    private static Packet<?> filterBundle(ServerPlayer player, ClientboundBundlePacket bundle) {
        List<Packet<? super ClientGamePacketListener>> kept = new ArrayList<>();
        boolean same = true;
        for (Packet<? super ClientGamePacketListener> part : bundle.subPackets()) {
            @SuppressWarnings("unchecked")
            Packet<? super ClientGamePacketListener> shown = (Packet<? super ClientGamePacketListener>) filter(player, part);
            same &= shown == part;
            if (shown != null) {
                kept.add(shown);
            }
        }
        return same ? bundle : kept.isEmpty() ? null : new ClientboundBundlePacket(kept);
    }

    private static Packet<?> filterSection(ServerLevel level, Match match, TeamColor viewer, ClientboundSectionBlocksUpdatePacket update) {
        List<Packet<? super ClientGamePacketListener>> single = new ArrayList<>();
        boolean[] any = new boolean[1];
        update.runUpdates((pos, state) -> {
            BlockState shown = veiled(match, viewer, pos.getX(), pos.getY(), pos.getZ()) ? shown(level, pos, state) : state;
            any[0] |= shown != state;
            single.add(new ClientboundBlockUpdatePacket(pos.immutable(), shown));
        });
        return any[0] ? new ClientboundBundlePacket(single) : update;
    }

    /** Parçanın, kapalı blokları taşa çevrilmiş kopyası. */
    private static Packet<?> prepare(ServerLevel level, Match match, TeamColor viewer, ClientboundLevelChunkWithLightPacket original) {
        int now = level.getServer().getTickCount();
        if (now != preparedAt) {
            PREPARED.clear();
            preparedAt = now;
        }
        long key = ChunkPos.pack(original.x(), original.z());
        ClientboundLevelChunkWithLightPacket ready = PREPARED.get(key);
        if (ready != null) {
            return ready;
        }
        LevelChunk chunk = level.getChunkSource().getChunkNow(original.x(), original.z());
        if (chunk == null) {
            return original;
        }
        long started = System.nanoTime();
        LevelChunkSection[] sections = new LevelChunkSection[chunk.getSectionsCount()];
        List<BlockPos> covered = new ArrayList<>();
        for (int i = 0; i < sections.length; i++) {
            sections[i] = maskSection(level, match, viewer, chunk, i, covered);
        }
        LevelChunk copy = new LevelChunk(level, chunk.getPos(), UpgradeData.EMPTY, new LevelChunkTicks<>(), new LevelChunkTicks<>(), 0, sections, null, null);
        chunk.getHeightmaps().forEach(map -> copy.setHeightmap(map.getKey(), map.getValue().getRawData()));
        Map<BlockPos, BlockEntity> entities = new HashMap<>(chunk.getBlockEntities());
        covered.forEach(entities::remove);
        copy.getBlockEntities().putAll(entities);
        ready = new ClientboundLevelChunkWithLightPacket(copy, level.getLightEngine(), null, null);
        copy.getBlockEntities().clear();
        PREPARED.put(key, ready);
        spent += System.nanoTime() - started;
        prepared++;
        return ready;
    }

    private static LevelChunkSection maskSection(ServerLevel level, Match match, TeamColor viewer, LevelChunk chunk, int index, List<BlockPos> covered) {
        LevelChunkSection section = chunk.getSection(index);
        if (section.hasOnlyAir() || !section.maybeHas(Veil::telling)) {
            return section;
        }
        boolean[] solid = new boolean[4096];
        for (int i = 0; i < 4096; i++) {
            solid[i] = section.getBlockState(i & 15, i >> 8, i >> 4 & 15).isSolidRender();
        }
        int baseX = chunk.getPos().getMinBlockX();
        int baseY = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(index));
        int baseZ = chunk.getPos().getMinBlockZ();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        LevelChunkSection copy = null;
        for (int i = 0; i < 4096; i++) {
            int x = i & 15;
            int y = i >> 8;
            int z = i >> 4 & 15;
            BlockState state = section.getBlockState(x, y, z);
            if (state.getBlock() instanceof Disguised && veiled(match, viewer, baseX + x, baseY + y, baseZ + z)) {
                pos.set(baseX + x, baseY + y, baseZ + z);
                if (copy == null) {
                    copy = section.copy();
                }
                copy.setBlockState(x, y, z, shown(level, pos, state), false);
                covered.add(pos.immutable());
                continue;
            }
            // İçerideki komşular hazır dizi üstünden, kenardakiler dünyadan bakılır.
            if (x > 0 && !solid[i - 1] || x < 15 && !solid[i + 1] || z > 0 && !solid[i - 16] || z < 15 && !solid[i + 16]
                    || y > 0 && !solid[i - 256] || y < 15 && !solid[i + 256]) {
                continue;
            }
            if (!telling(state)) {
                continue;
            }
            pos.set(baseX + x, baseY + y, baseZ + z);
            boolean edge = x == 0 || x == 15 || y == 0 || y == 15 || z == 0 || z == 15;
            if (!veiled(match, viewer, pos.getX(), pos.getY(), pos.getZ()) || edge && !closed(level, pos)) {
                continue;
            }
            if (copy == null) {
                copy = section.copy();
            }
            copy.setBlockState(x, y, z, PLAIN, false);
            if (state.hasBlockEntity()) {
                covered.add(pos.immutable());
            }
        }
        return copy == null ? section : copy;
    }
}
