package com.cayadev.kulesavasi.compat;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.rules.CommandGuard;
import com.cayadev.kulesavasi.rules.WorldGuard;
import com.sk89q.worldedit.EditSession;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.WorldEditException;
import com.sk89q.worldedit.entity.BaseEntity;
import com.sk89q.worldedit.entity.Entity;
import com.sk89q.worldedit.event.extent.EditSessionEvent;
import com.sk89q.worldedit.extension.platform.Actor;
import com.sk89q.worldedit.extent.AbstractDelegateExtent;
import com.sk89q.worldedit.extent.Extent;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.neoforge.NeoForgeAdapter;
import com.sk89q.worldedit.neoforge.NeoForgePermissionsProvider;
import com.sk89q.worldedit.neoforge.NeoForgeWorldEdit;
import com.sk89q.worldedit.regions.Region;
import com.sk89q.worldedit.util.Location;
import com.sk89q.worldedit.util.eventbus.Subscribe;
import com.sk89q.worldedit.world.biome.BiomeType;
import com.sk89q.worldedit.world.block.BaseBlock;
import com.sk89q.worldedit.world.block.BlockState;
import com.sk89q.worldedit.world.block.BlockStateHolder;
import com.sk89q.worldedit.world.block.BlockTypes;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/**
 * WorldEdit bloğu oyunun kapısından geçmeden, doğrudan parçaya yazar. Bu yüzden her işine (komut, balta, fırça,
 * yapıştırma, geri alma) kendi arayüzünden bir çit eklenir. Bu sınıf yalnız WorldEdit kuruluysa yüklenir.
 */
public final class WorldEditBridge {
    private WorldEditBridge() {
    }

    public static void start() {
        WorldEdit.getInstance().getEventBus().register(new WorldEditBridge());
        // Pusula savaşta ışınlardı; komutları FairPlay, blokları çit durdurur, bu ikisine de uğramaz.
        NeoForgePermissionsProvider usual = NeoForgeWorldEdit.inst.getPermissionsProvider();
        NeoForgeWorldEdit.inst.setPermissionsProvider(new NeoForgePermissionsProvider() {
            @Override
            public boolean hasPermission(ServerPlayer player, String permission) {
                boolean travel = permission.startsWith("worldedit.navigation.") && permission.endsWith(".tool");
                return !(travel && CommandGuard.Remote.travelClosed()) && usual.hasPermission(player, permission);
            }

            @Override
            public void registerPermission(String permission) {
                usual.registerPermission(permission);
            }
        });
        KuleSavasi.LOGGER.info("WorldEdit bulundu, alan kuralları ona da uygulanıyor");
    }

    @Subscribe
    public void onEdit(EditSessionEvent event) {
        Actor who = event.getActor();
        GameService game = GameService.get();
        // Geçmişten önceki aşama sayıyı ve geri almayı doğru tutar, sonuncusu geçmişi atlayan geri almayı yakalar.
        if (who == null || !who.isPlayer() || game == null || event.getWorld() == null || event.getStage() == EditSession.Stage.BEFORE_REORDER) {
            return;
        }
        ServerPlayer player = game.server().getPlayerList().getPlayer(who.getUniqueId());
        if (player != null) {
            event.setExtent(new Fence(event.getExtent(), player, NeoForgeAdapter.adapt(event.getWorld()), event.getStage() == EditSession.Stage.BEFORE_CHANGE));
        }
    }

    private static final class Fence extends AbstractDelegateExtent {
        private final ServerLevel level;
        private final CommandGuard.Remote guard;
        private final boolean last;

        Fence(Extent extent, ServerPlayer player, ServerLevel level, boolean last) {
            super(extent);
            this.level = level;
            this.guard = new CommandGuard.Remote(player, level, "WorldEdit");
            this.last = last;
        }

        private static BlockPos pos(BlockVector3 at) {
            return new BlockPos(at.x(), at.y(), at.z());
        }

        private static BlockPos pos(Location at) {
            return BlockPos.containing(at.x(), at.y(), at.z());
        }

        @Override
        public <T extends BlockStateHolder<T>> boolean setBlock(BlockVector3 at, T block) throws WorldEditException {
            BlockPos pos = pos(at);
            if (!guard.mayChange(pos, NeoForgeAdapter.adapt(block.toImmutableState()))) {
                return false;
            }
            if (!last || !WorldGuard.isArena(level)) {
                return super.setBlock(at, block);
            }
            // Kapıdan geçmediği için modun haberi olması da burada sağlanır: görev bloğu, tuzak çekirdeği, gizli blok.
            net.minecraft.world.level.block.state.BlockState old = level.getBlockState(pos);
            boolean changed = super.setBlock(at, block);
            net.minecraft.world.level.block.state.BlockState now = level.getBlockState(pos);
            if (old != now) {
                WorldGuard.changed(level, pos, old, now);
            }
            return changed;
        }

        @Override
        public BlockState getBlock(BlockVector3 at) {
            return guard.mayRead(pos(at)) ? super.getBlock(at) : BlockTypes.AIR.getDefaultState();
        }

        @Override
        public BaseBlock getFullBlock(BlockVector3 at) {
            return guard.mayRead(pos(at)) ? super.getFullBlock(at) : BlockTypes.AIR.getDefaultState().toBaseBlock();
        }

        @Override
        public boolean setBiome(BlockVector3 at, BiomeType biome) {
            return guard.mayPlace(pos(at)) && super.setBiome(at, biome);
        }

        @Override
        public @Nullable Entity createEntity(Location at, BaseEntity entity) {
            return guard.mayPlace(pos(at)) ? super.createEntity(at, entity) : null;
        }

        @Override
        public List<? extends Entity> getEntities() {
            return super.getEntities().stream().filter(entity -> guard.mayTouchEntity(pos(entity.getLocation()))).toList();
        }

        @Override
        public List<? extends Entity> getEntities(Region region) {
            return super.getEntities(region).stream().filter(entity -> guard.mayTouchEntity(pos(entity.getLocation()))).toList();
        }
    }
}
