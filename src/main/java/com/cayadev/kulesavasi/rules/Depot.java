package com.cayadev.kulesavasi.rules;

import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.TeamState;
import com.cayadev.kulesavasi.core.Box;
import com.cayadev.kulesavasi.KuleSavasi;
import com.mojang.serialization.DynamicOps;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

/**
 * Savaşta kazanılıp sandığa, çerçeveye, askıya konan veya yerde kalan savaş eşyası. Tamir raundunda oyuncular yaratıcı moddadır
 * ve her eşyayı kopyalayabilir; bu yüzden tamir başlarken dünyadan alınıp maç kaydında saklanır, savaş açılırken yerine konur.
 * Oyuncunun üstündekiler aynı nedenle {@code ModAttachments.BATTLE_GEAR} içinde bekler.
 */
public final class Depot {
    private Depot() {
    }

    /** Savaş biter bitmez, yaratıcı mod açılmadan çağrılır. */
    public static int take(ServerLevel level, Match match) {
        int taken = 0;
        for (TeamState team : match.teams()) {
            Box area = match.layout().area(team.slot());
            for (int cx = area.minX() >> 4; cx <= area.maxX() >> 4; cx++) {
                for (int cz = area.minZ() >> 4; cz <= area.maxZ() >> 4; cz++) {
                    LevelChunk chunk = level.getChunk(cx, cz);
                    for (BlockEntity entity : List.copyOf(chunk.getBlockEntities().values())) {
                        BlockPos pos = entity.getBlockPos();
                        if (entity instanceof Container box && area.contains(pos.getX(), pos.getY(), pos.getZ())) {
                            taken += box(level, match, team, box, pos, null);
                        }
                    }
                }
            }
        }
        List<Entity> found = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            if (!(entity instanceof Player)) {
                found.add(entity);
            }
        }
        for (Entity entity : found) {
            BlockPos pos = entity.blockPosition();
            TeamState team = owner(match, pos);
            if (entity instanceof Container box) {
                taken += box(level, match, team, box, pos, entity.getUUID());
            } else if (entity instanceof ItemEntity item) {
                if (keep(level, match, team, pos, null, 0, item.getItem())) {
                    item.discard();
                    taken++;
                }
            } else if (entity instanceof ItemFrame frame) {
                if (keep(level, match, team, pos, entity.getUUID(), 0, frame.getItem())) {
                    frame.setItem(ItemStack.EMPTY, false);
                    taken++;
                }
            } else if (entity instanceof LivingEntity living) {
                for (EquipmentSlot slot : EquipmentSlot.values()) {
                    if (keep(level, match, team, pos, entity.getUUID(), slot.ordinal(), living.getItemBySlot(slot))) {
                        living.setItemSlot(slot, ItemStack.EMPTY);
                        taken++;
                    }
                }
            }
        }
        return taken;
    }

    private static int box(ServerLevel level, Match match, TeamState team, Container box, BlockPos pos, UUID holder) {
        int taken = 0;
        for (int i = 0; i < box.getContainerSize(); i++) {
            if (keep(level, match, team, pos, holder, i, box.getItem(i))) {
                box.setItem(i, ItemStack.EMPTY);
                taken++;
            }
        }
        if (taken > 0) {
            box.setChanged();
        }
        return taken;
    }

    /** Savaş eşyasıysa veya içinde savaş eşyası varsa kayda yazar. */
    private static boolean keep(ServerLevel level, Match match, TeamState team, BlockPos pos, UUID holder, int slot, ItemStack stack) {
        if (stack.isEmpty() || !Bans.holdsGear(match, level.registryAccess(), stack)) {
            return false;
        }
        Tag item = ItemStack.CODEC.encodeStart(ops(level), stack).result().orElse(null);
        if (item == null) {
            return false;
        }
        CompoundTag tag = new CompoundTag();
        tag.putInt("x", pos.getX());
        tag.putInt("y", pos.getY());
        tag.putInt("z", pos.getZ());
        tag.putInt("goz", slot);
        tag.putString("kap", holder == null ? "" : holder.toString());
        tag.putString("takim", team == null ? "" : team.color().name());
        tag.put("esya", item);
        match.depot().add(tag.toString());
        return true;
    }

    /** Duvar inerken her şeyi alındığı yere koyar. Sandığı artık yoksa takımın başlangıç sandığına, o da doluysa yere bırakır. */
    public static int giveBack(ServerLevel level, Match match) {
        int given = 0;
        for (String text : List.copyOf(match.depot())) {
            try {
                CompoundTag tag = TagParser.parseCompoundFully(text);
                ItemStack stack = ItemStack.CODEC.parse(ops(level), tag.get("esya")).result().orElse(ItemStack.EMPTY);
                // Bu arada oylamayla yasaklanan geri gelmez.
                stack = Bans.cleaned(match, level.registryAccess(), stack, false);
                if (!stack.isEmpty()) {
                    put(level, match, tag, stack);
                    given++;
                }
            } catch (com.mojang.brigadier.exceptions.CommandSyntaxException | RuntimeException e) {
                KuleSavasi.LOGGER.error("Saklanan savaş eşyası okunamadı: {}", text, e);
            }
        }
        match.depot().clear();
        return given;
    }

    private static void put(ServerLevel level, Match match, CompoundTag tag, ItemStack stack) {
        BlockPos pos = new BlockPos(tag.getInt("x").orElse(0), tag.getInt("y").orElse(0), tag.getInt("z").orElse(0));
        int slot = tag.getInt("goz").orElse(0);
        String holder = tag.getString("kap").orElse("");
        String color = tag.getString("takim").orElse("");
        Entity entity = holder.isEmpty() ? null : level.getEntity(UUID.fromString(holder));
        level.getChunk(pos);
        if (entity instanceof Container box && insert(box, slot, stack)) {
            return;
        }
        if (entity instanceof ItemFrame frame && frame.getItem().isEmpty()) {
            frame.setItem(stack, false);
            return;
        }
        if (entity instanceof LivingEntity living && slot < EquipmentSlot.values().length && living.getItemBySlot(EquipmentSlot.values()[slot]).isEmpty()) {
            living.setItemSlot(EquipmentSlot.values()[slot], stack);
            return;
        }
        if (holder.isEmpty() && level.getBlockEntity(pos) instanceof Container box && insert(box, slot, stack)) {
            return;
        }
        for (PlayerState state : match.players()) {
            if (state.team().name().equals(color) && state.kitChest() != null
                    && level.getBlockEntity(new BlockPos(state.kitChest()[0], state.kitChest()[1], state.kitChest()[2])) instanceof Container box && insert(box, slot, stack)) {
                return;
            }
        }
        // Eski yerine duvar örülmüş olabilir; ilk boş yere bırakılır.
        BlockPos free = pos;
        for (int i = 0; i < 40 && !level.getBlockState(free).getCollisionShape(level, free).isEmpty(); i++) {
            free = free.above();
        }
        Vec3 at = Vec3.atCenterOf(free);
        ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, stack);
        item.setDeltaMovement(Vec3.ZERO);
        item.setUnlimitedLifetime();
        level.addFreshEntity(item);
    }

    /** Önce kendi gözüne, doluysa ilk boş göze. */
    private static boolean insert(Container box, int slot, ItemStack stack) {
        if (slot >= box.getContainerSize() || !box.getItem(slot).isEmpty()) {
            slot = -1;
            for (int i = 0; i < box.getContainerSize() && slot < 0; i++) {
                if (box.getItem(i).isEmpty() && box.canPlaceItem(i, stack)) {
                    slot = i;
                }
            }
        }
        if (slot < 0) {
            return false;
        }
        box.setItem(slot, stack);
        box.setChanged();
        return true;
    }

    private static TeamState owner(Match match, BlockPos pos) {
        for (TeamState team : match.teams()) {
            if (match.layout().area(team.slot()).contains(pos.getX(), pos.getY(), pos.getZ())) {
                return team;
            }
        }
        return null;
    }

    private static DynamicOps<Tag> ops(ServerLevel level) {
        return level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
    }
}
