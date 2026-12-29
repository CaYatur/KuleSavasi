package com.cayadev.kulesavasi.itest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.embedded.EmbeddedChannel;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundChunkBatchFinishedPacket;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.network.protocol.game.ClientboundForgetLevelChunkPacket;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.players.NameAndId;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import org.jspecify.annotations.Nullable;

/** Ağın öbür ucunda kimse olmayan gerçek bir sunucu oyuncusu. */
final class Bot {
    final String name;
    final GameProfile profile;
    private final MinecraftServer server;
    private Connection connection;
    ServerPlayer player;
    /** Bilgisayarına gerçekten giden dünya: parçalar ve sonradan gelen blok değişiklikleri. */
    final Map<Long, LevelChunk> view = new ConcurrentHashMap<>();
    /** Gelen seslerin, parçacıkların ve varlıkların kaydı. */
    final Queue<Packet<?>> heard = new ConcurrentLinkedQueue<>();
    /** Sohbetine düşen yazılar. */
    final Queue<String> said = new ConcurrentLinkedQueue<>();
    private int count;
    private final Queue<Integer> batches = new ConcurrentLinkedQueue<>();

    /** Oyuncunun ekranında bu yerde görünen blok; parça hiç gelmediyse null. */
    BlockState sees(int x, int y, int z) {
        LevelChunk chunk = view.get(ChunkPos.pack(x >> 4, z >> 4));
        return chunk == null ? null : chunk.getSection(chunk.getSectionIndex(y)).getBlockState(x & 15, y & 15, z & 15);
    }

    private void receive(Packet<?> packet) {
        switch (packet) {
            case ClientboundBundlePacket bundle -> bundle.subPackets().forEach(this::receive);
            case ClientboundRespawnPacket respawn -> view.clear();
            case ClientboundLevelChunkWithLightPacket sent -> {
                LevelChunk chunk = new LevelChunk(player.level(), new ChunkPos(sent.x(), sent.z()));
                var data = sent.chunkData().getReadBuffer();
                for (var section : chunk.getSections()) {
                    section.read(data);
                }
                view.put(ChunkPos.pack(sent.x(), sent.z()), chunk);
            }
            case ClientboundForgetLevelChunkPacket gone -> view.remove(gone.pos().pack());
            case ClientboundBlockUpdatePacket update -> show(update.getPos(), update.getBlockState());
            case ClientboundSectionBlocksUpdatePacket update -> update.runUpdates(this::show);
            case ClientboundChunkBatchFinishedPacket batch -> batches.add(1);
            case ClientboundSoundPacket sound -> hear(sound);
            case ClientboundLevelParticlesPacket particles -> hear(particles);
            case ClientboundExplodePacket explosion -> hear(explosion);
            case net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket custom when custom.payload() instanceof com.cayadev.kulesavasi.net.CombatEventPayload -> hear(custom);
            case ClientboundAddEntityPacket entity -> hear(entity);
            case net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket info -> hear(info);
            default -> {
            }
        }
    }

    /** Uzun denemede bellek dolmasın diye yalnız son paketler tutulur. */
    private void hear(Packet<?> packet) {
        heard.add(packet);
        if (++count > 6000) {
            count = heard.size() - 1;
            while (count > 4000) {
                heard.poll();
                count--;
            }
        }
    }

    private void show(BlockPos pos, BlockState state) {
        LevelChunk chunk = view.get(ChunkPos.pack(pos.getX() >> 4, pos.getZ() >> 4));
        if (chunk != null) {
            chunk.getSection(chunk.getSectionIndex(pos.getY())).setBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15, state, false);
        }
    }

    Bot(MinecraftServer server, String name) {
        this.server = server;
        this.name = name;
        this.profile = new GameProfile(id(name), name);
    }

    static UUID id(String name) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
    }

    /** Oyunun giriş sırasını izler: kayıt okunur, oyuncu kaldığı dünyaya konur. */
    void join() {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        Optional<CompoundTag> saved = server.getPlayerList().loadPlayerData(new NameAndId(profile));
        ServerLevel level = saved.flatMap(tag -> tag.getString("Dimension"))
                .map(text -> server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(text)))).orElse(server.overworld());
        ServerPlayer fresh = new ServerPlayer(server, level, profile, cookie.clientInformation());
        if (saved.isPresent()) {
            ValueInput input = TagValueInput.create(ProblemReporter.DISCARDING, server.registryAccess(), saved.get());
            fresh.load(input);
        } else {
            BlockPos spawn = level.getRespawnData().pos();
            fresh.snapTo(Vec3.atBottomCenterOf(spawn).add(0, 1, 0), 0, 0);
        }
        player = fresh;
        view.clear();
        Queue<Integer> moves = new ArrayDeque<>();
        connection = new Connection(PacketFlow.SERVERBOUND) {
            @Override
            public boolean isMemoryConnection() {
                return true;
            }

            @Override
            public void tick() {
                super.tick();
                fresh.resetLastActionTime();
                fresh.connection.markClientLoaded();
                while (batches.poll() != null) {
                    fresh.connection.chunkSender.onChunkBatchReceivedByClient(64);
                }
                // Yanıt yeni bir ışınlanma doğurabilir; o da sonraki tick'te yanıtlanır, yoksa sunucu bu döngüden çıkamaz.
                for (int left = moves.size(); left > 0; left--) {
                    fresh.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(moves.poll(), fresh.getX(), fresh.getY(), fresh.getZ(), fresh.getYRot(), fresh.getXRot()));
                }
            }

            @Override
            public void send(Packet<?> packet, @Nullable ChannelFutureListener listener, boolean flush) {
                if (packet instanceof ClientboundKeepAlivePacket alive && fresh.connection != null) {
                    fresh.connection.handleKeepAlive(new ServerboundKeepAlivePacket(alive.getId()));
                } else if (packet instanceof ClientboundPlayerPositionPacket moved) {
                    moves.add(moved.id());
                } else if (packet instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket chat && said.size() < 200) {
                    said.add(chat.content().toString());
                }
                if (fresh.connection != null) {
                    receive(packet);
                }
            }
        };
        new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        server.getPlayerList().placeNewPlayer(connection, fresh, cookie);
        server.getConnection().getConnections().add(connection);
        fresh.connection.markClientLoaded();
        var info = net.minecraft.server.level.ClientInformation.createDefault();
        // Varsayılan görüş iki parçadır; rakip alanı görebilsin diye büyütülür.
        fresh.updateOptions(new net.minecraft.server.level.ClientInformation(info.language(), 8, info.chatVisibility(), info.chatColors(), info.modelCustomisation(),
                info.mainHand(), info.textFilteringEnabled(), info.allowsListing(), info.particleStatus()));
    }

    void leave() {
        player.connection.onDisconnect(new net.minecraft.network.DisconnectionDetails(Component.literal("deneme")));
        server.getConnection().getConnections().remove(connection);
        player = null;
    }

    void command(String command) {
        server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), command);
    }

    /** Oyuncuyu yürüyerek gitmiş gibi yerleştirir. */
    void at(double x, double y, double z) {
        player.setPos(x + 0.5, y, z + 0.5);
        player.setDeltaMovement(Vec3.ZERO);
    }

    /** Son vuruştan kalan kısa dokunulmazlığı siler. */
    void vulnerable() {
        player.setInvulnerableTime(0);
        player.damageCooldownTime = 0;
    }

    void wear(Item item, net.minecraft.world.entity.EquipmentSlot slot) {
        player.setItemSlot(slot, new ItemStack(item));
    }

    void hold(Item item) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
    }

    boolean breaks(BlockPos pos) {
        var before = player.level().getBlockState(pos);
        player.gameMode.destroyBlock(pos);
        return player.level().getBlockState(pos) != before;
    }

    /** Eldekini verilen bloğun yüzüne kullanır. */
    InteractionResult use(BlockPos pos, Direction face) {
        ItemStack stack = player.getMainHandItem();
        Vec3 hit = Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(face.getUnitVec3i()).scale(0.5));
        return player.gameMode.useItemOn(player, player.level(), stack, InteractionHand.MAIN_HAND, new BlockHitResult(hit, face, pos, false));
    }

    /** Altındaki bloğun üstüne koymayı dener; blok gerçekten oluştuysa true. */
    boolean places(Item item, BlockPos target) {
        hold(item);
        var before = player.level().getBlockState(target);
        use(target.below(), Direction.UP);
        return player.level().getBlockState(target) != before;
    }

    /** Baktığı yere eşya kullanır (kova gibi). */
    void useLooking(Item item, BlockPos target) {
        hold(item);
        player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(target));
        player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
    }
}
