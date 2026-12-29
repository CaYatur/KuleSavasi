package com.cayadev.kulesavasi.rules;

import com.cayadev.kulesavasi.core.BanGroup;
import com.cayadev.kulesavasi.core.BanList;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.Reason;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.item.ModItems;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Yasak listesinin oyundaki karşılığı. Yalnız arena dünyasında ve maç sürerken geçerlidir. */
public final class Bans {
    /** Eşya kimlikleri her tick yeniden kurulmasın diye saklanır. */
    private static final Map<Item, String> NAMES = new HashMap<>();

    /** Yapımda sandıkta da saklanamayan savaş eşyaları. */
    private static final java.util.List<String> WAR_IDS = java.util.List.of("kulesavasi:gun_", "kulesavasi:rk7_rocket", "kulesavasi:frag_grenade", "kulesavasi:smoke_grenade", "kulesavasi:flashbang", "kulesavasi:molotov", "kulesavasi:armor_plate", "kulesavasi:repair_kit", "kulesavasi:pop_cover", "kulesavasi:siege_", "kulesavasi:grapple", "kulesavasi:clone_device", "kulesavasi:infinite_ammo");

    private Bans() {
    }

    public static String name(Item item) {
        return NAMES.computeIfAbsent(item, key -> BuiltInRegistries.ITEM.getKey(key).toString());
    }

    private static Match running(Level level) {
        GameService game = GameService.get();
        Match match = game == null || !WorldGuard.isArena(level) ? null : game.match();
        return match != null && match.phase().running() ? match : null;
    }

    /** Deneme eşyası: maçta hiçbir ayarla, oylamayla veya modla açılmaz. */
    private static final String ENDLESS_AMMO = "kulesavasi:infinite_ammo";

    /** Bu maçta yasak mı; sorulup kabul edilen eşya serbesttir. */
    public static boolean banned(Match match, String item) {
        if (item.equals(ENDLESS_AMMO)) {
            return true;
        }
        if (match.voteBannedItems().contains(item)) {
            return true;
        }
        if (match.askedItems().contains(item)) {
            return false;
        }
        return GameService.get().state().bans().banned(item);
    }

    public static boolean banned(Match match, Item item) {
        return item != Items.AIR && banned(match, name(item));
    }

    public static boolean banned(Match match, BanGroup group) {
        return GameService.get().state().bans().banned(group);
    }

    public static boolean blocked(Level level, BlockState state) {
        Match match = running(level);
        return match != null && !state.isAir() && banned(match, state.getBlock().asItem()) || match != null && portal(state) && banned(match, BanGroup.TELEPORT);
    }

    private static boolean portal(BlockState state) {
        Block block = state.getBlock();
        return block == net.minecraft.world.level.block.Blocks.NETHER_PORTAL || block == net.minecraft.world.level.block.Blocks.END_PORTAL
                || block == net.minecraft.world.level.block.Blocks.END_GATEWAY;
    }

    /** Dünyaya giren varlık yasak bir eşyanın işi mi. */
    public static boolean blocked(Level level, Entity entity) {
        Match match = running(level);
        if (match == null) {
            return false;
        }
        var type = entity.getType();
        return type == EntityTypes.ENDER_PEARL && banned(match, Items.ENDER_PEARL)
                || type == EntityTypes.END_CRYSTAL && banned(match, Items.END_CRYSTAL)
                || (type == EntityTypes.WITHER || type == EntityTypes.WITHER_SKULL || type == EntityTypes.ENDER_DRAGON) && banned(match, BanGroup.OP_EXPLOSION)
                || type == EntityTypes.WIND_CHARGE && banned(match, Items.WIND_CHARGE);
    }

    // --- Envanter

    /**
     * Yasak eşyayı oyuncunun üstünden alır. Yaratıcı menüden, sandıktan veya üretimden gelmesi fark etmez.
     *
     * @return bir şey alındıysa true
     */
    public static boolean clean(ServerPlayer player, PlayerState state) {
        Match match = running(player.level());
        if (match == null) {
            return false;
        }
        var inventory = player.getInventory();
        boolean taken = false;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty() && illegal(match, player, stack)) {
                taken = true;
                WorldGuard.deny(player, Reason.BANNED, player.blockPosition(), name(stack.getItem()));
                inventory.setItem(i, rest(match, player, stack));
            }
        }
        // Ender sandığı oyuncuyla taşınır; maçtan önce içine konan yasak eşya da çıkar.
        var ender = player.getEnderChestInventory();
        for (int i = 0; i < ender.getContainerSize(); i++) {
            ItemStack stack = ender.getItem(i);
            if (!stack.isEmpty() && illegal(match, player, stack)) {
                taken = true;
                ender.setItem(i, rest(match, player, stack));
            }
        }
        ItemStack carried = player.containerMenu.getCarried();
        if (!carried.isEmpty() && illegal(match, player, carried)) {
            taken = true;
            WorldGuard.deny(player, Reason.BANNED, player.blockPosition(), name(carried.getItem()));
            player.containerMenu.setCarried(rest(match, player, carried));
        }
        if (taken) {
            player.containerMenu.broadcastFullState();
        }
        return taken;
    }

    static boolean illegal(Match match, ServerPlayer player, ItemStack stack) {
        ServerLevel level = player.level();
        // Onarım kiti yapım ve tamirde yaratıcı menüden alınıp elde tutulabilir; sandığa depolama ayrıca engellenir.
        if (building(match) && stack.is(ModItems.REPAIR_KIT.get())
                && com.cayadev.kulesavasi.core.RepairKitRules.mayHoldInBuild(match.phase())) {
            return false;
        }
        if (banned(match, stack.getItem())) {
            return true;
        }
        // Yapımda takım seti dağıtılmaz; üstünde görülen kopyadır.
        if (undealt(match) && ModItems.isTeamArmor(stack)) {
            return true;
        }
        // Silah ve mermi yalnız savaşta, herkese eşit verilir. Onarım kiti yapımda elde tutulabilir ancak sandıklara depolanamaz.
        if (building(match) && ModItems.isWarGear(stack) && !stack.is(ModItems.REPAIR_KIT.get())) {
            return true;
        }
        if (stack.has(DataComponents.ENCHANTMENTS) || stack.has(DataComponents.STORED_ENCHANTMENTS) || stack.has(DataComponents.CONTAINER)
                || stack.has(DataComponents.BUNDLE_CONTENTS) || stack.has(DataComponents.UNBREAKABLE)) {
            return problem(match, level.registryAccess(), tag(level.registryAccess(), stack)) != null;
        }
        return false;
    }

    /** Kutunun veya kesenin yalnız yasak içeriği çıkar; eşyanın kendisi yasaksa hiçbir şey kalmaz. */
    private static ItemStack rest(Match match, ServerPlayer player, ItemStack stack) {
        ItemStack left = cleaned(match, player.level().registryAccess(), stack, false);
        return left == stack ? ItemStack.EMPTY : left;
    }

    /** Takım setinin ortada olmaması gereken an: yapım, tamir ve geri sayım. */
    private static boolean undealt(Match match) {
        // Sonraki rauntlarda gerçek setler saklanır (Depot, BATTLE_GEAR); tamirde ortada görülen yine kopyadır.
        return building(match);
    }

    private static boolean building(Match match) {
        return match.phase() == Phase.BUILD || match.phase() == Phase.COUNTDOWN;
    }

    private static Tag tag(RegistryAccess registries, ItemStack stack) {
        return ItemStack.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), stack).result().orElseGet(CompoundTag::new);
    }

    // --- İç içe eşya

    /** Eşya silah, mermi, takım seti gibi yalnız savaşta dağıtılan bir şey mi, ya da kutusunda öyle bir şey var mı. */
    static boolean holdsGear(Match match, RegistryAccess registries, ItemStack stack) {
        return count(tag(registries, stack), id -> id.startsWith("kulesavasi:team_") || WAR_IDS.stream().anyMatch(id::startsWith)) > 0;
    }

    /** Yığında ve içindeki kutularda bu eşyadan kaç tane var. */
    public static int count(RegistryAccess registries, ItemStack stack, Item item) {
        String wanted = name(item);
        return stack.isEmpty() ? 0 : count(tag(registries, stack), wanted::equals);
    }

    private static int count(Tag tag, java.util.function.Predicate<String> wanted) {
        int found = 0;
        if (tag instanceof ListTag list) {
            for (Tag entry : list) {
                found += count(entry, wanted);
            }
        } else if (tag instanceof CompoundTag compound) {
            String id = compound.getString("id").orElse("");
            if (!id.isEmpty() && wanted.test(id)) {
                found += compound.getInt("count").orElse(1);
            }
            for (String key : compound.keySet()) {
                found += count(compound.get(key), wanted);
            }
        }
        return found;
    }

    /**
     * Kaydedilmiş bir eşyanın, sandığın veya varlığın içindeki ilk yasak şey. Sandık içindeki kutuya ve
     * kesenin içine de bakar.
     *
     * @return eşyanın kimliği, aşırı büyüyse büyünün kimliği; temizse null
     */
    public static String problem(Match match, RegistryAccess registries, Tag tag) {
        return problem(match, registries, tag, undealt(match), building(match));
    }

    private static String problem(Match match, RegistryAccess registries, Tag tag, boolean undealt, boolean building) {
        if (tag instanceof ListTag list) {
            for (Tag entry : list) {
                String found = problem(match, registries, entry, undealt, building);
                if (found != null) {
                    return found;
                }
            }
            return null;
        }
        if (!(tag instanceof CompoundTag compound)) {
            return null;
        }
        String id = compound.getString("id").orElse("");
        // Tek eşyanın sayısı yazılmaz; bu yüzden kimlik taşıyan her kayıt eşya sayılır.
        if (!id.isEmpty() && (banned(match, id) || undealt && id.startsWith("kulesavasi:team_") || building && WAR_IDS.stream().anyMatch(id::startsWith)
                && !(id.equals("kulesavasi:repair_kit") && compound.getCompound("components").flatMap(c -> c.getCompound("minecraft:custom_data"))
                        .map(c -> c.getBooleanOr(com.cayadev.kulesavasi.war.RepairKits.WAR_KEY, false)).orElse(false)))) {
            return id;
        }
        for (String key : compound.keySet()) {
            Tag value = compound.get(key);
            if (key.equals("minecraft:unbreakable")) {
                return id.isEmpty() ? key : id;
            }
            if ((key.equals("minecraft:enchantments") || key.equals("minecraft:stored_enchantments")) && value instanceof CompoundTag levels) {
                String over = overLevel(registries, levels);
                if (over != null) {
                    return over;
                }
                continue;
            }
            String found = problem(match, registries, value, undealt, building);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    /**
     * Yerde veya bir kapta duran eşyanın yasak kısmı alınmış hâli.
     *
     * @param sealed yapım kuralları uygulansın: duvar inerken yapımdan kalan silah ve takım seti de yasaktır
     * @return değişen bir şey yoksa aynı nesne, hiçbir şey kalmadıysa {@link ItemStack#EMPTY}
     */
    static ItemStack cleaned(Match match, RegistryAccess registries, ItemStack stack, boolean sealed) {
        if (stack.isEmpty()) {
            return stack;
        }
        boolean undealt = undealt(match) || sealed;
        boolean building = building(match) || sealed;
        boolean plain = !stack.has(DataComponents.ENCHANTMENTS) && !stack.has(DataComponents.STORED_ENCHANTMENTS) && !stack.has(DataComponents.CONTAINER)
                && !stack.has(DataComponents.BUNDLE_CONTENTS) && !stack.has(DataComponents.UNBREAKABLE);
        String id = name(stack.getItem());
        if (plain && !banned(match, id) && !id.startsWith("kulesavasi:")) {
            return stack;
        }
        Tag tag = tag(registries, stack);
        if (problem(match, registries, tag, undealt, building) == null) {
            return stack;
        }
        Tag left = strip(match, registries, tag, undealt, building);
        return left == null ? ItemStack.EMPTY
                : ItemStack.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), left).result().orElse(ItemStack.EMPTY);
    }

    /** Listelerden yasak girdiyi düşürür; kendisi yasak olan eşya için null. */
    private static Tag strip(Match match, RegistryAccess registries, Tag tag, boolean undealt, boolean building) {
        if (problem(match, registries, tag, undealt, building) == null) {
            return tag;
        }
        if (tag instanceof ListTag list) {
            ListTag left = new ListTag();
            for (Tag entry : list) {
                Tag kept = strip(match, registries, entry, undealt, building);
                if (kept != null) {
                    left.add(kept);
                }
            }
            return left;
        }
        if (!(tag instanceof CompoundTag compound)) {
            return null;
        }
        CompoundTag left = new CompoundTag();
        for (String key : compound.keySet()) {
            Tag value = compound.get(key);
            if (key.equals("minecraft:unbreakable") || key.equals("minecraft:enchantments") || key.equals("minecraft:stored_enchantments")) {
                left.put(key, value);
                continue;
            }
            Tag kept = strip(match, registries, value, undealt, building);
            if (kept == null) {
                return null;
            }
            left.put(key, kept);
        }
        // Hâlâ sorun varsa yasak olan eşyanın kendisidir.
        return problem(match, registries, left, undealt, building) == null ? left : null;
    }

    private static String overLevel(RegistryAccess registries, CompoundTag levels) {
        for (String key : levels.keySet()) {
            Tag value = levels.get(key);
            Identifier id = Identifier.tryParse(key);
            if (id == null || !(value instanceof NumericTag number)) {
                continue;
            }
            Holder<Enchantment> enchantment = registries.lookupOrThrow(Registries.ENCHANTMENT)
                    .get(ResourceKey.create(Registries.ENCHANTMENT, id)).orElse(null);
            if (enchantment != null && number.intValue() > enchantment.value().getMaxLevel()) {
                return key;
            }
        }
        return null;
    }

    public static BanList list() {
        return GameService.get().state().bans();
    }
}
