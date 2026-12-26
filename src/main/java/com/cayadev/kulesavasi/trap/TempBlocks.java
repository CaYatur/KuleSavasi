package com.cayadev.kulesavasi.trap;

import com.cayadev.kulesavasi.core.TempBlock;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.rules.Context;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Bir süreliğine değişen bloklar: çöken zemin, kapanan duvar, buz. Eski hâlleri maç kaydında durur, bu
 * yüzden sunucu çökse bile kule eksik kalmaz.
 */
public final class TempBlocks {
    private static final int SILENT = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private final GameService game;

    TempBlocks(GameService game) {
        this.game = game;
    }

    private List<TempBlock> list() {
        return game.state().temps();
    }

    private static String write(BlockState state) {
        // Özelliği olmayan blok tek yazı olarak kodlanır; kayıt hep aynı biçimde kalsın diye sarılır.
        CompoundTag tag = new CompoundTag();
        tag.put("blok", BlockState.CODEC.encodeStart(NbtOps.INSTANCE, state).getOrThrow());
        return tag.toString();
    }

    private static BlockState read(String text) {
        try {
            net.minecraft.nbt.Tag tag = TagParser.parseCompoundFully(text).get("blok");
            return BlockState.CODEC.parse(NbtOps.INSTANCE, tag).result().orElse(Blocks.AIR.defaultBlockState());
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            return Blocks.AIR.defaultBlockState();
        }
    }

    /**
     * Bloğu geçici olarak değiştirir. İçinde eşya olan, zaten geçici olan ve oyuncunun durduğu yer
     * değişmez.
     */
    boolean place(BlockPos pos, BlockState next, int ticks) {
        return put(pos, next, ticks, com.cayadev.kulesavasi.core.ZoneType.TEAM_AREA);
    }

    /** Şeride kurulan süreli blok. */
    public boolean put(BlockPos pos, BlockState next, int ticks) {
        return put(pos, next, ticks, com.cayadev.kulesavasi.core.ZoneType.STRIP);
    }

    private boolean put(BlockPos pos, BlockState next, int ticks, com.cayadev.kulesavasi.core.ZoneType zone) {
        ServerLevel level = game.arena();
        BlockState old = level.getBlockState(pos);
        if (old == next || old.hasBlockEntity() || old.getBlock() instanceof Disguised || old.is(Blocks.BEDROCK) || old.is(Blocks.REINFORCED_DEEPSLATE)
                || game.match() == null || game.match().zoneAt(pos.getX(), pos.getY(), pos.getZ()).type() != zone) {
            return false;
        }
        if (!next.isAir() && !next.getCollisionShape(level, pos).isEmpty() && !level.getEntitiesOfClass(Player.class, new AABB(pos)).isEmpty()) {
            return false;
        }
        for (TempBlock temp : list()) {
            if (!temp.done && temp.x == pos.getX() && temp.y == pos.getY() && temp.z == pos.getZ()) {
                return false;
            }
        }
        list().add(new TempBlock(pos.getX(), pos.getY(), pos.getZ(), write(old), write(next), game.server().getTickCount() + ticks));
        Context.asSystem(() -> level.setBlock(pos, next, SILENT));
        game.markDirty();
        return true;
    }

    /** Süresi dolanları geri koyar. */
    void tick() {
        int now = game.server().getTickCount();
        for (TempBlock temp : list()) {
            if (!temp.done && temp.until <= now) {
                restore(temp);
            }
        }
    }

    private void restore(TempBlock temp) {
        temp.done = true;
        BlockPos pos = new BlockPos(temp.x, temp.y, temp.z);
        BlockState old = read(temp.old);
        // Süreliyken patlayan veya sıvıya dönen yer de eski hâline döner.
        Context.asSystem(() -> game.arena().setBlock(pos, old, SILENT));
        for (Player player : game.arena().getEntitiesOfClass(Player.class, new AABB(pos))) {
            // Geri gelen bloğun içinde kalan oyuncu üstüne çıkarılır.
            if (!old.getCollisionShape(game.arena(), pos).isEmpty()) {
                player.teleportTo(player.getX(), pos.getY() + 1, player.getZ());
            }
        }
        game.markDirty();
    }

    /** Hepsini hemen geri koyar. */
    void restoreAll() {
        for (TempBlock temp : List.copyOf(list())) {
            if (!temp.done) {
                restore(temp);
            }
        }
    }

    /** Açılış: dünya dosyası kayıttan eski kalmış olabilir, bitmiş görünenlere de bakılır. */
    public void recover() {
        Map<BlockPos, String> olds = new HashMap<>();
        for (TempBlock temp : list()) {
            BlockPos pos = new BlockPos(temp.x, temp.y, temp.z);
            if (game.arena().getBlockState(pos) == read(temp.now)) {
                olds.putIfAbsent(pos, temp.old);
            }
        }
        olds.forEach((pos, old) -> Context.asSystem(() -> game.arena().setBlock(pos, read(old), SILENT)));
        list().clear();
    }

    /** Dünya diske yazıldı: bitenlerin kaydına gerek kalmadı. */
    public void saved() {
        list().removeIf(temp -> temp.done);
    }

    boolean any() {
        return list().stream().anyMatch(temp -> !temp.done);
    }

    static List<BlockPos> square(BlockPos center, int radius) {
        List<BlockPos> result = new ArrayList<>();
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                result.add(center.offset(x, 0, z));
            }
        }
        return result;
    }

}
