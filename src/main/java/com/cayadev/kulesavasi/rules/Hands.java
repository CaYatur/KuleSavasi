package com.cayadev.kulesavasi.rules;

import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.Reason;
import com.cayadev.kulesavasi.core.Stat;
import com.cayadev.kulesavasi.game.BattleField;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.game.ModAttachments;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Yerde, esir, ölü veya durdurulmuş oyuncunun eli kolu bağlıdır: vuramaz, eşya kullanamaz, atamaz. */
public final class Hands {
    private Hands() {
    }

    /** Oyuncunun elini tutan neden; serbestse {@link Reason#ALLOWED}. */
    public static Reason tied(Entity entity) {
        GameService game = GameService.get();
        Match match = game == null || !(entity instanceof ServerPlayer) || !WorldGuard.isArena(entity.level()) ? null : game.match();
        PlayerState state = match == null || match.phase() != Phase.BATTLE ? null : match.player(entity.getUUID());
        if (state == null) {
            return Reason.ALLOWED;
        }
        return state.dead() ? Reason.DEAD : !state.alive() ? Reason.DOWN : match.paused() ? Reason.PAUSED
                : game.traps().effects().locked(entity.getUUID()) ? Reason.ITEM_LOCKED : Reason.ALLOWED;
    }

    /** Kırık kalkanla yenemeyen elmalar. */
    public static boolean goldenApple(net.minecraft.world.item.ItemStack stack) {
        return stack.is(net.minecraft.world.item.Items.GOLDEN_APPLE) || stack.is(net.minecraft.world.item.Items.ENCHANTED_GOLDEN_APPLE);
    }

    private static boolean stop(Entity entity) {
        Reason reason = tied(entity);
        if (reason.allowed()) {
            return false;
        }
        WorldGuard.tell((ServerPlayer) entity, reason);
        return true;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onUse(PlayerInteractEvent.RightClickItem event) {
        event.setCanceled(event.isCanceled() || stop(event.getEntity()));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onUseOnEntity(PlayerInteractEvent.EntityInteract event) {
        event.setCanceled(event.isCanceled() || stop(event.getEntity()));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAttack(AttackEntityEvent event) {
        event.setCanceled(event.isCanceled() || stop(event.getEntity()));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onStartUsing(LivingEntityUseItemEvent.Start event) {
        if (goldenApple(event.getItem()) && event.getEntity() instanceof ServerPlayer player && GameService.get() != null
                && GameService.get().guns().stunned(GameService.get().match(), player.getUUID())) {
            event.setCanceled(true);
            player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("kulesavasi.gun.no_apple"));
            return;
        }
        event.setCanceled(event.isCanceled() || stop(event.getEntity()));
    }

    /** Atılan eşya dünyaya girmez, geri konur; yoksa kaybolurdu. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onToss(ItemTossEvent event) {
        if (event.getPlayer() instanceof ServerPlayer sp && WorldGuard.isArena(sp.level()) && GameService.get() != null
                && GameService.get().match() != null
                && (GameService.get().match().phase() == Phase.BUILD || GameService.get().match().phase() == Phase.COUNTDOWN)
                && event.getEntity().getItem().is(com.cayadev.kulesavasi.item.ModItems.REPAIR_KIT.get())
                && !com.cayadev.kulesavasi.war.RepairKits.isWarKit(event.getEntity().getItem())) {
            event.setCanceled(true);
            if (!sp.isCreative()) {
                sp.getInventory().placeItemBackInInventory(event.getEntity().getItem().copy(), net.minecraft.util.Prediction.SERVER_ONLY);
            }
            sp.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("kulesavasi.repair.no_stockpile").withStyle(net.minecraft.ChatFormatting.RED));
            return;
        }
        if (tied(event.getPlayer()) != Reason.ITEM_LOCKED && stop(event.getPlayer())) {
            event.setCanceled(true);
            event.getPlayer().getInventory().placeItemBackInInventory(event.getEntity().getItem().copy(), net.minecraft.util.Prediction.SERVER_ONLY);
        }
    }

    /** Yerdeyken, esirken ve durdurmada can kendiliğinden dolmaz. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onHeal(LivingHealEvent event) {
        Reason reason = tied(event.getEntity());
        if (!reason.allowed() && reason != Reason.ITEM_LOCKED) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onJoin(EntityJoinLevelEvent event) {
        Entity entity = event.getEntity();
        if (event.getLevel().isClientSide() || event.isCanceled()) {
            return;
        }
        if (event.loadedFromDisk() && entity.entityTags().contains(BattleField.RELIC_TAG)) {
            // Görev eşyasının görüntüsü maç kaydından yeniden konur.
            event.setCanceled(true);
        } else if (!event.loadedFromDisk() && entity instanceof PrimedTnt && WorldGuard.isArena(event.getLevel()) && entity.hasData(ModAttachments.ORIGIN)
                && GameService.get() != null && GameService.get().match() != null) {
            var owner = entity.getData(ModAttachments.ORIGIN).playerOrNull();
            PlayerState state = owner == null ? null : GameService.get().match().player(owner);
            if (state != null) {
                state.count(Stat.TNT, 1);
            }
        }
    }
}
