package com.cayadev.kulesavasi.trap;

import com.cayadev.kulesavasi.block.ModBlocks;
import com.cayadev.kulesavasi.core.trap.Circuit;
import com.cayadev.kulesavasi.core.trap.Part;
import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** Çekirdeğin parçaları. Hiçbir oyuncunun bilgisayarına gönderilmez. */
public class TrapCoreBlockEntity extends BlockEntity {
    public final Circuit.Node node = new Circuit.Node();
    public Part cover;
    /** Rakibin gördüğü blok. */
    public BlockState look = Blocks.STONE.defaultBlockState();
    /** Tetiğin bağlı olduğu blok. */
    public BlockPos target;
    /** Etkinin işaretli noktası. */
    public BlockPos point;
    public Direction direction = Direction.NORTH;
    public UUID owner;
    public String ownerName = "";
    /** Takımın verdiği özel ad; yoksa null. */
    public String customName;
    /** Yuvadaki patlayıcı ve sayısı. */
    public String charge = "";
    public int chargeCount;

    // Yalnız çalışırken gereken izler; kaydedilmez.
    boolean receiving;
    final Set<UUID> inside = new HashSet<>();
    final Map<UUID, Integer> progress = new HashMap<>();
    final Map<UUID, Vec3> entered = new HashMap<>();
    UUID firstPasser;
    long firstAt;
    int lastItems = -1;

    public TrapCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.TRAP_CORE_ENTITY.get(), pos, state);
        node.refill(3);
    }

    void placed(ServerPlayer player) {
        owner = player.getUUID();
        ownerName = player.getScoreboardName();
        direction = player.getDirection();
        look = Traps.surroundings(player.level(), worldPosition);
        setChanged();
    }

    /** Rakibe gönderilen blok. */
    public BlockState disguise() {
        Direction facing = getBlockState().getValue(TrapCoreBlock.FACING);
        return switch (cover == null ? Part.LOOKALIKE : cover) {
            case FALSE_WALL, FALSE_FLOOR -> FalseBlock.like(look.getBlock(), ModBlocks.FALSE_BLOCK.get());
            case FALSE_CHEST -> Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing);
            case FALSE_DOOR -> Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, facing);
            case FALSE_LEVER -> Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR).setValue(LeverBlock.FACING, facing);
            case FALSE_TORCH -> Blocks.TORCH.defaultBlockState();
            case UNSEEN -> Blocks.AIR.defaultBlockState();
            default -> look;
        };
    }

    Form form() {
        return switch (cover == null ? Part.LOOKALIKE : cover) {
            case FALSE_WALL, FALSE_FLOOR, FALSE_LEVER, FALSE_TORCH, UNSEEN -> Form.OPEN;
            case FALSE_CHEST -> Form.CHEST;
            case FALSE_DOOR -> Form.DOOR;
            default -> Form.CUBE;
        };
    }

    void forget(UUID player) {
        node.forget(player);
        inside.remove(player);
        progress.remove(player);
        entered.remove(player);
    }

    void rest() {
        inside.clear();
        progress.clear();
        entered.clear();
        firstPasser = null;
        lastItems = -1;
    }

    /** Konduğu anda listeye girer; onLoad ancak bir sonraki tick'te gelir. */
    @Override
    public void setLevel(net.minecraft.world.level.Level next) {
        super.setLevel(next);
        if (next instanceof ServerLevel server && server.getServer().isSameThread()) {
            Traps.loaded(this);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel) {
            Traps.loaded(this);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level instanceof ServerLevel) {
            Traps.unloaded(this);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        put(output, "tetik", node.trigger, node.triggerValue);
        put(output, "kaplama", cover, 0);
        for (int i = 0; i < Circuit.SLOTS; i++) {
            put(output, "etki" + i, node.effects[i], node.effectValues[i]);
            put(output, "bag" + i, node.links[i], node.linkValues[i]);
        }
        output.store("teller", Codec.LONG.listOf(), List.copyOf(node.wires));
        output.store("gorunum", BlockState.CODEC, look);
        output.storeNullable("hedef", BlockPos.CODEC, target);
        output.storeNullable("nokta", BlockPos.CODEC, point);
        output.store("yon", Direction.CODEC, direction);
        output.storeNullable("kuran", UUIDUtil.CODEC, owner);
        output.putString("kuranAdi", ownerName);
        output.putString("ozelAd", customName == null ? "" : customName);
        output.putString("patlayici", charge);
        output.putInt("patlayiciSayisi", chargeCount);
        output.putInt("dolum", node.charges);
        output.putInt("sayac", node.count);
        output.putInt("sira", node.turn);
        output.putBoolean("acik", node.on);
        output.putBoolean("guc", receiving);
    }

    private static void put(ValueOutput output, String name, Part part, int value) {
        output.putString(name, part == null ? "" : part.key());
        output.putInt(name + "Deger", value);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        node.trigger = Part.parse(input.getStringOr("tetik", ""));
        node.triggerValue = input.getIntOr("tetikDeger", 0);
        cover = Part.parse(input.getStringOr("kaplama", ""));
        for (int i = 0; i < Circuit.SLOTS; i++) {
            node.effects[i] = Part.parse(input.getStringOr("etki" + i, ""));
            node.effectValues[i] = input.getIntOr("etki" + i + "Deger", 0);
            node.links[i] = Part.parse(input.getStringOr("bag" + i, ""));
            node.linkValues[i] = input.getIntOr("bag" + i + "Deger", 0);
        }
        node.wires.clear();
        node.wires.addAll(input.read("teller", Codec.LONG.listOf()).orElse(List.of()));
        look = input.read("gorunum", BlockState.CODEC).orElse(Blocks.STONE.defaultBlockState());
        target = input.read("hedef", BlockPos.CODEC).orElse(null);
        point = input.read("nokta", BlockPos.CODEC).orElse(null);
        direction = input.read("yon", Direction.CODEC).orElse(Direction.NORTH);
        owner = input.read("kuran", UUIDUtil.CODEC).orElse(null);
        ownerName = input.getStringOr("kuranAdi", "");
        customName = com.cayadev.kulesavasi.core.trap.TrapName.clean(input.getStringOr("ozelAd", ""));
        charge = input.getStringOr("patlayici", "");
        chargeCount = input.getIntOr("patlayiciSayisi", 0);
        node.charges = input.getIntOr("dolum", 3);
        node.count = input.getIntOr("sayac", 0);
        node.turn = input.getIntOr("sira", 0);
        node.on = input.getBooleanOr("acik", false);
        receiving = input.getBooleanOr("guc", false);
    }
}
