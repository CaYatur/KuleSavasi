package com.cayadev.kulesavasi.war;

import com.cayadev.kulesavasi.block.ModBlocks;
import com.cayadev.kulesavasi.core.Blast;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.PostKind;
import com.cayadev.kulesavasi.core.Role;
import com.cayadev.kulesavasi.core.TeamState;
import com.cayadev.kulesavasi.core.shop.Deal;
import com.cayadev.kulesavasi.core.shop.Good;
import com.cayadev.kulesavasi.core.shop.Path;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.game.Posts;
import com.cayadev.kulesavasi.gun.Guns;
import com.cayadev.kulesavasi.item.ModItems;
import com.cayadev.kulesavasi.net.PagePayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.phys.Vec3;

/** Savaş atölyesi: menüsü ve malların verilmesi. */
public final class Shop {
    private static final double REACH = 8;
    private static final java.util.Map<java.util.UUID, Good.Shelf> SELECTED = new java.util.concurrent.ConcurrentHashMap<>();

    private Shop() {
    }

    static MutableComponent text(String key, Object... args) {
        return Component.translatable("kulesavasi.shop." + key, args);
    }

    /** Oyuncu kendi atölyesinin yanında mı. */
    private static boolean near(GameService game, ServerPlayer player, PlayerState state) {
        BlockPos pos = Posts.pos(game.match().team(state.team()), PostKind.SHOP);
        return pos != null && player.level() == game.arena() && player.position().distanceTo(Vec3.atCenterOf(pos)) <= REACH;
    }

    public static PagePayload page(GameService game, ServerPlayer player, boolean open) {
        return page(game, player, SELECTED.getOrDefault(player.getUUID(), Good.Shelf.AMMO), open);
    }

    public static PagePayload page(GameService game, ServerPlayer player, Good.Shelf shelf, boolean open) {
        Good.Shelf chosen = shelf == null ? Good.Shelf.AMMO : shelf;
        SELECTED.put(player.getUUID(), chosen);
        shelf = chosen;
        Match match = game.match();
        PlayerState state = match == null ? null : match.player(player.getUUID());
        if (state == null || !match.rules().shop) {
            return null;
        }
        TeamState team = match.team(state.team());
        boolean here = near(game, player, state);
        List<Component> lines = new ArrayList<>();
        lines.add(text("points", team.points()).withStyle(ChatFormatting.GOLD));
        if (match.phase() != Phase.BATTLE) {
            lines.add(text("closed").withStyle(ChatFormatting.GRAY));
        } else if (!here) {
            lines.add(text("far").withStyle(ChatFormatting.RED));
        } else if (match.behind(state.team())) {
            lines.add(text("behind").withStyle(ChatFormatting.GREEN));
        }
        lines.add(team.path() == null ? text("path.none") : text("path.now", text("path." + team.path().key()), team.tier()));
        List<PagePayload.Entry> buttons = new ArrayList<>();
        for (Good.Shelf each : Good.Shelf.values()) {
            buttons.add(new PagePayload.Entry(text("shelf." + each.key()).withStyle(each == shelf ? ChatFormatting.GOLD : ChatFormatting.WHITE), "atolye raf " + each.key(), "", Component.empty(),
                    each != shelf, false));
        }
        for (Good good : Good.values()) {
            if (good.shelf() == shelf) {
                Deal deal = match.offer(state.id(), good);
                MutableComponent label = text("good." + good.key()).append(" ").append(Component.literal(String.valueOf(match.price(state.team(), good))).withStyle(ChatFormatting.GOLD));
                MutableComponent hint = text("good." + good.key() + ".hint");
                if (deal != Deal.DONE) {
                    hint.append("\n").append(Component.translatable(deal.key()).withStyle(ChatFormatting.RED));
                }
                buttons.add(new PagePayload.Entry(label, "atolye al " + good.key(), good.icon(), hint, deal == Deal.DONE && here, false));
            }
        }
        if (buttons.size() % 2 == 1) {
            buttons.add(new PagePayload.Entry(Component.literal(" "), "", "", Component.empty(), false, false));
        }
        for (Path path : Path.values()) {
            boolean own = team.path() == path;
            int step = own ? team.tier() + 1 : 1;
            Component label = step > 2 ? text("path." + path.key()).append(" ").append(text("path.full")).withStyle(ChatFormatting.GREEN)
                    : text("path." + path.key()).append(" " + step + ": ").append(Component.literal(String.valueOf(step == 1 ? Path.FIRST : Path.SECOND)).withStyle(ChatFormatting.GOLD));
            boolean enabled = here && match.phase() == Phase.BATTLE && step <= 2 && (own || team.path() == null) && team.points() >= (step == 1 ? Path.FIRST : Path.SECOND);
            buttons.add(new PagePayload.Entry(label, "atolye yol " + path.key(), "", text("path." + path.key() + ".hint"), enabled, false));
        }
        return new PagePayload("atolye", Component.translatable("block.kulesavasi.workshop"), lines, buttons, 2, open);
    }

    public static boolean buy(GameService game, ServerPlayer player, Good good) {
        Match match = game.match();
        PlayerState state = match == null ? null : match.player(player.getUUID());
        if (state == null || good == null || !near(game, player, state)) {
            player.sendOverlayMessage(text("far").withStyle(ChatFormatting.RED));
            return false;
        }
        Deal deal = match.buy(state.id(), good);
        if (deal != Deal.DONE) {
            player.sendOverlayMessage(Component.translatable(deal.key()).withStyle(ChatFormatting.RED));
            return false;
        }
        if (!hand(game, match, state, player, good)) {
            match.refund(state.team(), good);
            player.sendOverlayMessage(text("nothing").withStyle(ChatFormatting.RED));
            return false;
        }
        game.tellTeam(match, state.team(), text("bought", state.name(), text("good." + good.key()), match.team(state.team()).points()));
        game.arena().playSound(null, player.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.4F, 1.6F);
        game.handleEvents(match);
        return true;
    }

    public static boolean upgrade(GameService game, ServerPlayer player, Path path) {
        Match match = game.match();
        PlayerState state = match == null ? null : match.player(player.getUUID());
        if (state == null || path == null || !near(game, player, state)) {
            return false;
        }
        Deal deal = match.upgrade(state.id(), path);
        if (deal != Deal.DONE) {
            player.sendOverlayMessage(Component.translatable(deal.key()).withStyle(ChatFormatting.RED));
            return false;
        }
        game.tellTeam(match, state.team(), text("upgraded", state.name(), text("path." + path.key()), match.team(state.team()).tier()));
        return true;
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        player.getInventory().placeItemBackInInventory(stack, net.minecraft.util.Prediction.SERVER_ONLY);
    }

    private static void give(ServerPlayer player, ItemLike item, int count) {
        give(player, new ItemStack(item, count));
    }

    private static boolean hand(GameService game, Match match, PlayerState state, ServerPlayer player, Good good) {
        TeamState team = match.team(state.team());
        switch (good) {
            case CLIP -> give(player, ModItems.CLIP.get(), 1);
            case ARROWS -> give(player, Items.ARROW, 16);
            case MARK_ARROWS -> give(player, Items.SPECTRAL_ARROW, 8);
            case SLOW_ARROWS -> {
                ItemStack arrows = new ItemStack(Items.TIPPED_ARROW, 8);
                // Ok, iksir süresinin sekizde birini uygular: 480 tick 3 saniye eder.
                arrows.set(DataComponents.POTION_CONTENTS, new PotionContents(Optional.empty(), Optional.of(0x6A7F96), List.of(new MobEffectInstance(MobEffects.SLOWNESS, 480, 2)), Optional.empty()));
                arrows.set(DataComponents.CUSTOM_NAME, text("good.slow_arrows").withStyle(style -> style.withItalic(false)));
                give(player, arrows);
            }
            case TNT -> give(player, Items.TNT, 8);
            case PUSH_TNT -> give(player, ModBlocks.PUSH_TNT.get(), 1);
            case SMOKE_TNT -> give(player, ModBlocks.SMOKE_TNT.get(), 1);
            case FIRE_TNT -> {
                team.addBlasts(Blast.FIRE, 1, match.rules());
                give(player, ModBlocks.FIRE_TNT.get(), 1);
            }
            case BIG_TNT -> {
                team.addBlasts(Blast.BIG, 1, match.rules());
                give(player, ModBlocks.BIG_TNT.get(), 1);
            }
            case BREACH_TNT -> {
                give(player, ModBlocks.BREACH_TNT.get(), 1);
            }
            case APPLES -> give(player, Items.GOLDEN_APPLE, 8);
            case COVER -> give(player, ModItems.COVER.get(), 1);
            case IRON_SET -> List.of(Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS).forEach(item -> give(player, item, 1));
            case SHIELD_REFILL -> game.guns().shield(state.id()).refill();
            case REPAIR_KIT -> give(player, RepairKits.markWarKit(new ItemStack(ModItems.REPAIR_KIT.get())));
            case QUICK_REVIVE -> state.addQuickRevive();
            case ARMOR_FIX -> {
                boolean fixed = false;
                for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
                    ItemStack armor = player.getItemBySlot(slot);
                    if (armor.isDamageableItem() && armor.getDamageValue() > armor.getMaxDamage() / 2) {
                        armor.setDamageValue(armor.getMaxDamage() / 2);
                        fixed = true;
                    }
                }
                return fixed;
            }
            case CLONE -> give(player, ModItems.CLONE.get(), 1);
            case TRAP_CORE -> {
                game.traps().allow(state.team());
                give(player, ModBlocks.TRAP_CORE.get(), 1);
            }
            case TRAP_CHARGE -> {
                return game.traps().recharge(match, state.team());
            }
            case FAKE_STEPS -> game.war().fakeSteps(match, state.team());
            case GENERATOR_SPARE -> team.addSpare();
            case FAKE_CRATE -> game.war().supplies().fake(match, state.team());
            case REVEAL -> game.war().reveal(match, state.team(), 200);
            case CANNON -> give(player, ModBlocks.CANNON.get(), 1);
            case SHELL -> give(player, ModItems.SHELL.get(), 1);
            case GRAPPLE -> give(player, ModItems.GRAPPLE.get(), 1);
            case FORTRESS -> {
                team.fortify(match.rules().fortressTime);
                game.broadcast(text("fortress", GameService.teamName(team), match.rules().fortressTime / 20).withStyle(ChatFormatting.LIGHT_PURPLE));
            }
            case LIFE -> {
            }
            // v0.9.0 ürünleri: daha önce satın alınınca puan düşüyor ama eşya verilmiyordu.
            case FRAG_GRENADE -> give(player, ModItems.FRAG_GRENADE.get(), 1);
            case SMOKE_GRENADE -> give(player, ModItems.SMOKE_GRENADE.get(), 1);
            case FLASHBANG -> give(player, ModItems.FLASHBANG.get(), 1);
            case MOLOTOV -> give(player, ModItems.MOLOTOV.get(), 1);
            case RPG_ROCKET -> give(player, ModItems.RPG_ROCKET.get(), 1);
            case ARMOR_PLATE -> give(player, ModItems.ARMOR_PLATE.get(), 1);
            case TARGET_DUMMY -> give(player, ModItems.TARGET_DUMMY.get(), 1);
            case GUN_DEAGLE -> give(player, com.cayadev.kulesavasi.gun.Guns.loaded(com.cayadev.kulesavasi.core.gun.Gun.DEAGLE));
            case GUN_MP5 -> give(player, com.cayadev.kulesavasi.gun.Guns.loaded(com.cayadev.kulesavasi.core.gun.Gun.MP5));
            case GUN_VECTOR -> give(player, com.cayadev.kulesavasi.gun.Guns.loaded(com.cayadev.kulesavasi.core.gun.Gun.VECTOR));
            case GUN_AK47 -> give(player, com.cayadev.kulesavasi.gun.Guns.loaded(com.cayadev.kulesavasi.core.gun.Gun.AK47));
            case GUN_MK14 -> give(player, com.cayadev.kulesavasi.gun.Guns.loaded(com.cayadev.kulesavasi.core.gun.Gun.MK14));
            case GUN_M249 -> give(player, com.cayadev.kulesavasi.gun.Guns.loaded(com.cayadev.kulesavasi.core.gun.Gun.M249));
            case GUN_RPG7 -> {
                give(player, com.cayadev.kulesavasi.gun.Guns.loaded(com.cayadev.kulesavasi.core.gun.Gun.RPG7));
                // Roketatarla birlikte 2 roket: yoksa ilk atıştan sonra doldurulamazdı.
                give(player, ModItems.RPG_ROCKET.get(), 2);
            }
        }
        return true;
    }

    // --- Rol seçimi

    public static PagePayload roles(GameService game, ServerPlayer player, boolean open) {
        Match match = game.match();
        PlayerState state = match == null ? null : match.player(player.getUUID());
        if (state == null || !match.rules().roles) {
            return null;
        }
        boolean choosing = match.phase() == Phase.BUILD || match.phase() == Phase.COUNTDOWN;
        List<PagePayload.Entry> buttons = new ArrayList<>();
        for (Role role : Role.values()) {
            PlayerState holder = match.members(state.team()).stream().filter(mate -> mate.role() == role).findFirst().orElse(null);
            MutableComponent label = Component.translatable("kulesavasi.role." + role.key());
            if (holder != null) {
                label.append(": " + holder.name()).withStyle(holder == state ? ChatFormatting.GREEN : ChatFormatting.GRAY);
            }
            buttons.add(new PagePayload.Entry(label, "rol " + role.key(), "", Component.translatable("kulesavasi.role." + role.key() + ".hint"), choosing && holder == null, false));
        }
        buttons.add(new PagePayload.Entry(Component.translatable("kulesavasi.role.none"), "rol yok", "", Component.empty(), choosing && state.role() != null, false));
        return new PagePayload("roller", Component.translatable("kulesavasi.menu.page.roller"), List.of(Component.translatable("kulesavasi.role.about")), buttons, 1, open);
    }
}
