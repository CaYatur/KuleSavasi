package com.cayadev.kulesavasi.rules;

import com.cayadev.kulesavasi.core.Box;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Reason;
import com.cayadev.kulesavasi.core.TeamState;
import com.cayadev.kulesavasi.game.GameService;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.TriState;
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
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Yasaklı eşyanın envanter dışındaki yolları. Yaratıcı menüden alınıp yere atılan eşya savaş başlayınca toplanabiliyordu;
 * yer, sandık, çerçeve, askı ve vagon artık aynı kurala bakar. İzinli eşyaya dokunulmaz: kutunun ve kesenin içinden
 * yalnız yasak olan çıkar.
 */
public final class Sweep {
    private Sweep() {
    }

    private static Match running(net.minecraft.world.level.Level level) {
        GameService game = GameService.get();
        Match match = game == null || !WorldGuard.isArena(level) ? null : game.match();
        return match != null && match.phase().running() ? match : null;
    }

    /** Yere düşen, düşenek veya kırılan sandıktan saçılan, ya da kayıttan yüklenen eşya. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ItemEntity item) || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        Match match = running(level);
        if (match == null || !clean(level, match, item, false)) {
            return;
        }
        if (item.getOwner() instanceof ServerPlayer player) {
            WorldGuard.deny(player, Reason.BANNED, item.blockPosition(), Bans.name(item.getItem().getItem()));
        }
        if (item.isRemoved()) {
            event.setCanceled(true);
        }
    }

    /** Yasak liste maç içinde değiştiyse yerde kalan eşya da alınamaz. */
    @SubscribeEvent
    public static void onPickup(ItemEntityPickupEvent.Pre event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) {
            return;
        }
        Match match = running(player.level());
        if (match != null && Bans.cleaned(match, player.level().registryAccess(), event.getItemEntity().getItem(), false) != event.getItemEntity().getItem()) {
            event.setCanPickup(TriState.FALSE);
            WorldGuard.deny(player, Reason.BANNED, player.blockPosition(), Bans.name(event.getItemEntity().getItem().getItem()));
            clean(player.level(), match, event.getItemEntity(), false);
        }
    }

    /** Envanter birkaç tickte bir temizlenir; o arada yasak eşya kullanılamaz, çerçeveye veya askıya konamaz. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onUse(PlayerInteractEvent.RightClickItem event) {
        if (holdsBanned(event)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onUseEntity(PlayerInteractEvent.EntityInteract event) {
        if (holdsBanned(event)) {
            event.setCanceled(true);
        }
    }

    private static boolean holdsBanned(PlayerInteractEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getItemStack().isEmpty()) {
            return false;
        }
        Match match = running(player.level());
        return match != null && match.player(player.getUUID()) != null && Bans.illegal(match, player, event.getItemStack());
    }

    /** @return bir şey çıktıysa true */
    private static boolean clean(ServerLevel level, Match match, ItemEntity item, boolean sealed) {
        ItemStack stack = item.getItem();
        ItemStack left = Bans.cleaned(match, level.registryAccess(), stack, sealed);
        if (left == stack) {
            return false;
        }
        if (left.isEmpty()) {
            item.discard();
        } else {
            item.setItem(left);
        }
        return true;
    }

    /** Arenanın her yerinde yerde duran yasak eşya silinir. */
    public static int ground(ServerLevel level, Match match, boolean sealed) {
        int removed = 0;
        List<ItemEntity> items = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof ItemEntity item) {
                items.add(item);
            }
        }
        for (ItemEntity item : items) {
            if (clean(level, match, item, sealed)) {
                removed++;
            }
        }
        return removed;
    }

    /**
     * Takım alanındaki sandıklar, fıçılar, düşenekler, huniler, vagonlar, çerçeveler ve askılar. Hazır kontrolünden sonra
     * saklanan ne varsa duvar inmeden çıkar.
     */
    public static int stored(ServerLevel level, Match match, TeamState team) {
        int removed = 0;
        Box area = match.layout().area(team.slot());
        for (int cx = area.minX() >> 4; cx <= area.maxX() >> 4; cx++) {
            for (int cz = area.minZ() >> 4; cz <= area.maxZ() >> 4; cz++) {
                LevelChunk chunk = level.getChunk(cx, cz);
                for (BlockEntity entity : List.copyOf(chunk.getBlockEntities().values())) {
                    BlockPos pos = entity.getBlockPos();
                    if (entity instanceof Container box && area.contains(pos.getX(), pos.getY(), pos.getZ())) {
                        removed += box(level, match, box);
                    }
                }
            }
        }
        List<Entity> found = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            if (!(entity instanceof Player) && area.contains(entity.getBlockX(), entity.getBlockY(), entity.getBlockZ())) {
                found.add(entity);
            }
        }
        for (Entity entity : found) {
            if (entity instanceof Container box) {
                removed += box(level, match, box);
            } else if (entity instanceof ItemFrame frame) {
                ItemStack left = Bans.cleaned(match, level.registryAccess(), frame.getItem(), true);
                if (left != frame.getItem()) {
                    frame.setItem(left, false);
                    removed++;
                }
            } else if (entity instanceof LivingEntity living) {
                for (EquipmentSlot slot : EquipmentSlot.values()) {
                    ItemStack worn = living.getItemBySlot(slot);
                    ItemStack left = Bans.cleaned(match, level.registryAccess(), worn, true);
                    if (left != worn) {
                        living.setItemSlot(slot, left);
                        removed++;
                    }
                }
            }
        }
        return removed;
    }

    static int box(ServerLevel level, Match match, Container box) {
        int removed = 0;
        for (int i = 0; i < box.getContainerSize(); i++) {
            ItemStack stack = box.getItem(i);
            ItemStack left = Bans.cleaned(match, level.registryAccess(), stack, true);
            if (left != stack) {
                box.setItem(i, left);
                removed++;
            }
        }
        if (removed > 0) {
            box.setChanged();
        }
        return removed;
    }
}
