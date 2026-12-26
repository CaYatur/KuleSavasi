package com.cayadev.kulesavasi.clone;

import com.cayadev.kulesavasi.block.Post;
import com.cayadev.kulesavasi.core.Box;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.net.MapPayload;
import com.cayadev.kulesavasi.trap.Disguised;
import com.cayadev.kulesavasi.trap.FalseBlock;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** Klonların gördüklerinden çizilen, takımın ortak keşif haritası. */
public final class ScoutMap {
    /** Bir harita katının yüksekliği. */
    public static final int FLOOR = 4;
    private static final double RANGE = 16;
    private static final int RAYS = 40;

    /** Hücrede ne var; büyük olan küçüğün üstüne yazılır. */
    public static final byte PATH = 1;
    public static final byte WALL = 2;
    public static final byte STAIR = 3;
    public static final byte WATER = 4;
    public static final byte LAVA = 5;
    public static final byte DOOR = 6;
    public static final byte CHEST = 7;
    /** Klonun yok olduğu yer. */
    public static final byte MARK = 8;
    /** Önceki rauntta görülenler. */
    public static final byte OLD = 16;

    private final GameService game;
    private final Map<TeamColor, Map<Integer, Map<Long, Byte>>> maps = new EnumMap<>(TeamColor.class);
    private String match = "";
    private int round;

    ScoutMap(GameService game) {
        this.game = game;
    }

    private static long key(int x, int z) {
        return BlockPos.asLong(x, 0, z);
    }

    private void set(TeamColor team, Match match, int x, int y, int z, byte kind) {
        int floor = Math.floorDiv(y - match.layout().groundY(), FLOOR);
        maps.computeIfAbsent(team, color -> new TreeMap<>()).computeIfAbsent(floor, key -> new HashMap<>())
                .merge(key(x, z), kind, (old, next) -> old >= OLD || next > old ? next : old);
    }

    /** Yeni maçta silinir, yeni rauntta soluklaşır. */
    private void turn(Match current) {
        if (!match.equals(current.id())) {
            match = current.id();
            maps.clear();
        } else if (round != current.round()) {
            maps.values().forEach(floors -> floors.values().forEach(cells -> cells.replaceAll((cell, kind) -> kind >= OLD ? kind : (byte) (kind + OLD))));
        }
        round = current.round();
    }

    /** Klonun gözünden rastgele yönlere bakar. Tuzak, kapladığı sıradan blok gibi görünür. */
    void look(Match current, CloneEntity clone) {
        turn(current);
        ServerLevel level = game.arena();
        RandomSource random = clone.getRandom();
        Vec3 eye = clone.getEyePosition();
        for (int i = 0; i < RAYS; i++) {
            double yaw = random.nextDouble() * Math.PI * 2;
            double pitch = (random.nextDouble() - 0.55) * Math.PI * 0.8;
            Vec3 step = new Vec3(Math.cos(yaw) * Math.cos(pitch), Math.sin(pitch), Math.sin(yaw) * Math.cos(pitch)).scale(0.2);
            BlockPos last = null;
            for (int n = 1; n < RANGE * 5; n++) {
                BlockPos pos = BlockPos.containing(eye.add(step.scale(n)));
                if (pos.equals(last)) {
                    continue;
                }
                byte seen = kind(level, pos);
                if (seen != 0) {
                    boolean top = last != null && last.getY() > pos.getY();
                    if (seen == WALL && top) {
                        set(clone.team, current, pos.getX(), pos.getY() + 1, pos.getZ(), PATH);
                    } else {
                        set(clone.team, current, pos.getX(), pos.getY(), pos.getZ(), seen);
                    }
                    break;
                }
                last = pos;
            }
        }
        set(clone.team, current, clone.getBlockX(), clone.getBlockY(), clone.getBlockZ(), PATH);
    }

    /** Işığı tutmayan blok 0 döner, ötesi görünür. */
    private static byte kind(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof Disguised hidden) {
            state = hidden.disguise(level, pos, state);
        }
        if (state.getBlock() instanceof FalseBlock) {
            return WALL;
        }
        if (state.getFluidState().is(FluidTags.LAVA)) {
            return LAVA;
        }
        if (state.getFluidState().is(FluidTags.WATER)) {
            return WATER;
        }
        if (state.getBlock() instanceof DoorBlock || state.getBlock() instanceof TrapDoorBlock || state.is(BlockTags.FENCE_GATES)) {
            return DOOR;
        }
        if (state.getBlock() instanceof ChestBlock || state.getBlock() instanceof Post) {
            return CHEST;
        }
        if (state.getBlock() instanceof StairBlock || state.is(BlockTags.CLIMBABLE)) {
            return STAIR;
        }
        return state.isAir() || !state.canOcclude() ? 0 : WALL;
    }

    void ended(CloneEntity clone) {
        if (game.match() != null && maps.containsKey(clone.team)) {
            set(clone.team, game.match(), clone.getBlockX(), clone.getBlockY(), clone.getBlockZ(), MARK);
        }
    }

    public int cells(TeamColor team) {
        return maps.getOrDefault(team, Map.of()).values().stream().mapToInt(Map::size).sum();
    }

    public byte at(TeamColor team, int floor, int x, int z) {
        return maps.getOrDefault(team, Map.of()).getOrDefault(floor, Map.of()).getOrDefault(key(x, z), (byte) 0);
    }

    /** Oyuncuya yalnız takımının gördüğü bir kat gider. */
    public boolean show(ServerPlayer player, Integer floor) {
        Match current = game.match();
        PlayerState state = current == null ? null : current.player(player.getUUID());
        if (state == null || !player.connection.hasChannel(MapPayload.TYPE)) {
            return false;
        }
        turn(current);
        Map<Integer, Map<Long, Byte>> floors = maps.getOrDefault(state.team(), Map.of());
        List<Integer> known = new ArrayList<>(floors.keySet());
        int chosen = floor != null && floors.containsKey(floor) ? floor : known.isEmpty() ? 0 : known.contains(0) ? 0 : known.getFirst();
        Box box = current.layout().inner();
        byte[] cells = new byte[box.sizeX() * box.sizeZ()];
        for (Map.Entry<Long, Byte> cell : floors.getOrDefault(chosen, Map.of()).entrySet()) {
            int x = BlockPos.getX(cell.getKey()) - box.minX();
            int z = BlockPos.getZ(cell.getKey()) - box.minZ();
            if (x >= 0 && z >= 0 && x < box.sizeX() && z < box.sizeZ()) {
                cells[z * box.sizeX() + x] = cell.getValue();
            }
        }
        PacketDistributor.sendToPlayer(player, new MapPayload(chosen, known, box.sizeX(), cells, player.getBlockX() - box.minX(), player.getBlockZ() - box.minZ()));
        return true;
    }
}
