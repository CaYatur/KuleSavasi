package com.cayadev.kulesavasi.itest;

import com.cayadev.kulesavasi.block.ModBlocks;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PostKind;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.game.Posts;
import com.cayadev.kulesavasi.rules.Context;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ServerboundSetStructureBlockPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.StructureMode;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;

/**
 * Yetkili oyuncu komutla da yalnız elle dokunabildiği yere dokunur. WorldEdit kuruluysa aynısı onunla da denenir.
 * Kırmızı alan x 32..82, mavi alan x -83..-33; tampon 3 blok, arası şerit.
 */
final class CommandBattle {
    private static final int G = 40;
    private static final int Y = G + 1;
    private final Driver d;
    private final Bot k1;
    private final Bot k2;
    private final Bot m1;
    private final Bot m2;
    private final boolean worldEdit = ModList.get().isLoaded("worldedit");

    CommandBattle(Driver d, Bot k1, Bot k2, Bot m1, Bot m2) {
        this.d = d;
        this.k1 = k1;
        this.k2 = k2;
        this.m1 = m1;
        this.m2 = m2;
    }

    private static Match m() {
        return GameService.get().match();
    }

    private static ServerLevel a() {
        return GameService.get().arena();
    }

    private static BlockPos p(int x, int y, int z) {
        return new BlockPos(x, y, z);
    }

    private static Block block(int x, int y, int z) {
        return a().getBlockState(p(x, y, z)).getBlock();
    }

    private static void put(int x, int y, int z, BlockState state) {
        Context.asSystem(() -> a().setBlockAndUpdate(p(x, y, z), state));
    }

    /** Kutudaki bütün bloklar bu mu. */
    private static boolean all(int x1, int y1, int z1, int x2, int y2, int z2, Predicate<Block> wanted) {
        for (BlockPos pos : BlockPos.betweenClosed(p(x1, y1, z1), p(x2, y2, z2))) {
            if (!wanted.test(a().getBlockState(pos).getBlock())) {
                return false;
            }
        }
        return true;
    }

    /** Komutu yazar, ekranına gelen yazıları verir. */
    private String type(Bot bot, String command) {
        return d.get(() -> {
            bot.said.clear();
            bot.command(command);
            return String.join("\n", bot.said);
        });
    }

    private void refused(String what, String command, String reason, java.util.function.BooleanSupplier untouched) {
        String said = type(k1, command);
        boolean told = said.contains("kulesavasi.command.refused") && said.contains("kulesavasi.reason." + reason);
        if (!told) {
            d.note(command + " yanıtı: " + said);
        }
        d.check(what + " (nedeni söylenir)", told);
        d.check(what, untouched);
    }

    void run() throws Exception {
        d.note("WorldEdit " + (worldEdit ? "kurulu: " + ModList.get().getModContainerById("worldedit").orElseThrow().getModInfo().getVersion() : "yok"));
        d.run(() -> {
            List.of(k1, k2, m1, m2).forEach(Bot::join);
            for (Bot bot : List.of(k1, m1)) {
                d.server.getPlayerList().op(new NameAndId(bot.profile));
            }
            k1.command("kule takim katil kirmizi");
            k2.command("kule takim katil kirmizi");
            m1.command("kule takim katil mavi");
            m2.command("kule takim katil mavi");
            k1.command("kule arena kur 2 orta");
        });
        d.waitFor("yetkili oyuncunun kurduğu arena", 2400, () -> m() != null && m().arenaReady());
        d.run(() -> k1.command("kule basla"));
        d.ticks(5);
        d.check("modun kendi komutları oyuncudan da çalışır", () -> m().phase() == Phase.BUILD && block(83, 104, 40) == Blocks.BEDROCK && block(0, Y, 40) != Blocks.AIR);
        // /fill yüklenmemiş parçada kuraldan önce oyunun kendi hatasını verir.
        d.console("execute in kulesavasi:arena run forceload add -100 0 100 90");
        d.waitFor("arena parçaları", 600, () -> a().hasChunkAt(p(-95, Y, 85)) && a().hasChunkAt(p(95, Y, 5)) && a().hasChunkAt(p(40, Y, 40)));
        d.run(() -> k1.at(36, Y, 5));
        blocks();
        reading();
        entities();
        indirect();
        if (worldEdit) {
            worldEditInBuild();
        }
        battle();
        repair();
        d.console("kule bitir");
        d.console("kule kapat");
        d.ticks(5);
        regions();
    }

    private void blocks() {
        type(k1, "fill 40 41 10 49 43 19 stone");
        d.check("kendi alanında /fill çalışır", () -> all(40, Y, 10, 49, 43, 19, one -> one == Blocks.STONE));
        // İlk çalıştırmalar ısınma içindir.
        for (int i = 0; i < 3; i++) {
            type(k1, "fill 40 45 20 71 76 51 dirt");
            d.console("execute in kulesavasi:arena run fill 40 45 20 71 76 51 air");
        }
        long start = System.nanoTime();
        type(k1, "fill 40 45 20 71 76 51 stone");
        long player = System.nanoTime() - start;
        d.check("en büyük /fill (32768 blok) kendi alanında tamamlanır", () -> all(40, 45, 20, 71, 76, 51, one -> one == Blocks.STONE));
        d.console("execute in kulesavasi:arena run fill 40 45 20 71 76 51 air");
        start = System.nanoTime();
        d.console("execute in kulesavasi:arena run fill 40 45 20 71 76 51 stone");
        long free = System.nanoTime() - start;
        d.console("execute in kulesavasi:arena run fill 40 45 20 71 76 51 air");
        d.note("32768 blokluk /fill: oyuncuda " + player / 1_000_000 + " ms, denetimsiz konsolda " + free / 1_000_000 + " ms");

        refused("rakip alanda /fill çalışmaz", "fill -50 41 10 -45 42 14 stone", "enemy_area", () -> all(-50, Y, 10, -45, 42, 14, one -> one == Blocks.AIR));
        refused("sınırı aşan /fill hiç başlamaz", "fill 25 41 30 40 41 30 stone", "only_own_area", () -> all(25, Y, 30, 40, Y, 30, one -> one == Blocks.AIR));
        refused("iki ucu da dışarıda olan /fill rakibin üstünden geçemez", "fill 95 41 30 -95 41 30 stone", "outer_wall",
                () -> all(-83, Y, 30, -33, Y, 30, one -> one == Blocks.AIR) && all(32, Y, 30, 82, Y, 30, one -> one == Blocks.AIR));
        refused("orta duvara /fill çalışmaz", "fill 0 41 30 0 45 32 air", "middle_wall", () -> all(0, Y, 30, 0, 45, 32, one -> one != Blocks.AIR));
        refused("rakip alanda /setblock çalışmaz", "setblock -40 41 10 stone", "enemy_area", () -> block(-40, Y, 10) == Blocks.AIR);
        d.run(() -> put(-40, Y, 11, Blocks.OAK_STAIRS.defaultBlockState()));
        refused("rakibin merdiveni komutla döndürülemez", "setblock -40 41 11 oak_stairs[facing=east]", "enemy_area",
                () -> a().getBlockState(p(-40, Y, 11)).getValue(StairBlock.FACING) == Blocks.OAK_STAIRS.defaultBlockState().getValue(StairBlock.FACING));
        refused("/execute ile uzaktan konmaz", "execute positioned -40 41 10 run setblock ~ ~ ~ stone", "enemy_area", () -> block(-40, Y, 10) == Blocks.AIR);
        d.run(() -> m1.at(-60, Y, 60));
        refused("/execute ile rakibin adına konmaz", "execute as mavi1 at @s run fill ~ ~3 ~ ~2 ~3 ~2 stone", "enemy_area", () -> all(-60, Y + 3, 60, -58, Y + 3, 62, one -> one == Blocks.AIR));
        refused("rakip alanda biyom değişmez", "fillbiome -48 41 10 -40 44 14 minecraft:desert", "enemy_area", () -> !a().getBiome(p(-44, 42, 12)).is(net.minecraft.world.level.biome.Biomes.DESERT));
        refused("rakip alana /place çalışmaz", "place feature minecraft:oak -50 41 60", "enemy_area", () -> block(-50, Y, 60) == Blocks.AIR);
        type(k1, "place feature minecraft:oak 32 41 62");
        d.check("sınırdaki ağaç şeride taşmaz", () -> all(24, Y, 56, 31, Y + 12, 68, one -> one == Blocks.AIR));

        d.run(() -> k1.at(36, Y, 5));
        String said = d.get(() -> {
            int[] c = m().player(k1.player.getUUID()).kitChest();
            k1.said.clear();
            k1.command("fill " + (c[0] - 1) + " " + c[1] + " " + c[2] + " " + (c[0] + 1) + " " + c[1] + " " + c[2] + " glass");
            return String.join("\n", k1.said);
        });
        d.check("/fill başlangıç sandığını atlar, yanını doldurur ve söyler", () -> {
            int[] c = m().player(k1.player.getUUID()).kitChest();
            return block(c[0], c[1], c[2]) == Blocks.CHEST && block(c[0] - 1, c[1], c[2]) == Blocks.GLASS && said.contains("kulesavasi.command.skipped") && said.contains("kit_chest");
        });
        String banned = type(k1, "setblock 45 45 5 bedrock");
        d.check("yasak blok komutla da konmaz", () -> block(45, 45, 5) == Blocks.AIR && banned.contains("kulesavasi.reason.banned"));
        d.console("execute in kulesavasi:arena run setblock -40 44 10 gold_block");
        d.check("sunucu konsolu engellenmez", () -> block(-40, 44, 10) == Blocks.GOLD_BLOCK);
    }

    private void reading() {
        d.run(() -> {
            put(-40, Y, 12, Blocks.CHEST.defaultBlockState());
            ((ChestBlockEntity) a().getBlockEntity(p(-40, Y, 12))).setItem(0, new ItemStack(Items.DIAMOND, 5));
            put(45, Y, 25, Blocks.CHEST.defaultBlockState());
            ((ChestBlockEntity) a().getBlockEntity(p(45, Y, 25))).setItem(0, new ItemStack(Items.APPLE, 5));
        });
        java.util.function.BooleanSupplier chest = () -> a().getBlockEntity(p(-40, Y, 12)) instanceof ChestBlockEntity one && one.getItem(0).is(Items.DIAMOND) && one.getItem(0).getCount() == 5 && one.getItem(1).isEmpty();
        refused("gizli kule /clone ile kopyalanamaz", "clone -40 41 12 -40 41 12 50 41 25", "enemy_area", () -> block(50, Y, 25) == Blocks.AIR);
        refused("/clone rakip alana yapıştırmaz", "clone 45 41 25 45 41 25 -50 41 25", "enemy_area", () -> block(-50, Y, 25) == Blocks.AIR);
        type(k1, "clone 45 41 25 45 41 25 47 41 25");
        d.check("kendi alanında /clone sandığı içiyle kopyalar", () -> a().getBlockEntity(p(47, Y, 25)) instanceof ChestBlockEntity one && one.getItem(0).getCount() == 5);
        refused("rakip sandığın içi okunmaz", "data get block -40 41 12", "enemy_area", chest);
        refused("rakip sandığın içi değişmez", "data merge block -40 41 12 {Items:[]}", "enemy_area", chest);
        refused("rakip sandığa eşya konmaz", "item replace block -40 41 12 container.1 with stone", "enemy_area", chest);
        refused("rakip sandığa ganimet konmaz", "loot insert -40 41 12 loot minecraft:chests/simple_dungeon", "enemy_area", chest);
        refused("rakibin bloğu /execute if ile sorulamaz", "execute if block -40 41 12 minecraft:chest run say var", "enemy_area", chest);
        refused("sonuç rakip bloğa yazılamaz", "execute store result block -40 41 12 Lock int 1 run time query gametime", "enemy_area", chest);
        type(k1, "item replace block 45 41 25 container.1 with stone 7");
        type(k1, "data merge block 45 41 25 {CustomName:\"deneme\"}");
        d.check("kendi sandığını komutla değiştirir", () -> a().getBlockEntity(p(45, Y, 25)) instanceof ChestBlockEntity one && one.getItem(1).getCount() == 7 && one.hasCustomName());
    }

    private static long count(net.minecraft.world.entity.EntityType<?> type, int x, int y, int z) {
        return a().getEntities((Entity) null, new AABB(p(x, y, z)).inflate(6), one -> one.getType() == type).size();
    }

    private void entities() throws Exception {
        refused("rakip alana /summon çalışmaz", "summon minecraft:tnt -60 41 20", "enemy_area", () -> count(EntityTypes.TNT, -60, Y, 20) == 0);
        refused("/execute summon da çalışmaz", "execute positioned -60 41 20 summon minecraft:pig run say selam", "enemy_area", () -> count(EntityTypes.PIG, -60, Y, 20) == 0);
        type(k1, "summon minecraft:pig 60 41 20");
        d.check("kendi alanında /summon çalışır", () -> count(EntityTypes.PIG, 60, Y, 20) == 1);
        d.run(() -> {
            for (int x : new int[] {-60, 60}) {
                ArmorStand stand = new ArmorStand(a(), x + 0.5, Y, 30.5);
                Context.asSystem(() -> a().addFreshEntity(stand));
            }
        });
        type(k1, "kill @e[type=minecraft:armor_stand]");
        d.ticks(2);
        d.check("/kill yalnız kendi alanındaki askıyı siler", () -> count(EntityTypes.ARMOR_STAND, -60, Y, 30) == 1 && count(EntityTypes.ARMOR_STAND, 60, Y, 30) == 0);
        type(k1, "tp @e[type=minecraft:armor_stand] 60 41 30");
        d.check("rakibin askısı çekilemez", () -> count(EntityTypes.ARMOR_STAND, -60, Y, 30) == 1);
        refused("rakip alana varlık gönderilmez", "tp @e[type=minecraft:pig,limit=1] -60 41 20", "enemy_area", () -> count(EntityTypes.PIG, -60, Y, 20) == 0);
        refused("gizli alana /tp çalışmaz", "tp @s -60 41 20", "enemy_area", () -> k1.player.getX() > 16);
        type(k1, "tp @s 50 41 5");
        d.check("kendi alanında /tp çalışır", () -> Math.abs(k1.player.getX() - 50.5) < 1.1);
        type(k1, "spreadplayers -60 40 0 3 false @s");
        d.check("/spreadplayers gizli alana atmaz", () -> k1.player.getX() > 16);
        d.run(() -> k1.player.getInventory().clearContent());
        type(k1, "give @s minecraft:apple 3");
        d.check("yapımda /give çalışır", () -> k1.player.getInventory().countItem(Items.APPLE) == 3);
        type(k1, "kill @e[type=minecraft:pig]");
    }

    /** Komut bloğu ve yapı bloğu; başta yasaklılar, yasakları kalksa da sınırı aşamazlar. */
    private void indirect() throws Exception {
        d.console("gamerule minecraft:command_blocks_work true");
        d.run(() -> {
            commandBlock(45, 50, "setblock 45 46 50 gold_block");
            commandBlock(47, 50, "setblock -40 46 50 gold_block");
            put(45, Y, 51, Blocks.REDSTONE_BLOCK.defaultBlockState());
            put(47, Y, 51, Blocks.REDSTONE_BLOCK.defaultBlockState());
        });
        d.ticks(10);
        d.check("komut bloğu bulunduğu alanda çalışır", () -> block(45, 46, 50) == Blocks.GOLD_BLOCK);
        d.check("komut bloğu rakip alana uzanamaz", () -> block(-40, 46, 50) == Blocks.AIR);
        d.run(() -> {
            put(45, Y, 50, Blocks.AIR.defaultBlockState());
            put(47, Y, 50, Blocks.AIR.defaultBlockState());
        });
        d.console("kule yasak structure_block ac");
        d.run(() -> {
            put(34, Y, 70, Blocks.STRUCTURE_BLOCK.defaultBlockState());
            k1.at(36, Y, 70);
            put(40, Y, 70, Blocks.LAPIS_BLOCK.defaultBlockState());
            put(-40, Y, 70, Blocks.LAPIS_BLOCK.defaultBlockState());
            structure(StructureBlockEntity.UpdateType.SAVE_AREA, StructureMode.SAVE, 6, 1, "deneme:benim");
            structure(StructureBlockEntity.UpdateType.LOAD_AREA, StructureMode.LOAD, 8, 1, "deneme:benim");
            structure(StructureBlockEntity.UpdateType.LOAD_AREA, StructureMode.LOAD, -4, 1, "deneme:benim");
        });
        d.check("yapı bloğu kendi alanına yazar, şeride yazamaz", () -> block(42, Y, 70) == Blocks.LAPIS_BLOCK && block(30, Y, 70) == Blocks.AIR);
        d.run(() -> structure(StructureBlockEntity.UpdateType.SAVE_AREA, StructureMode.SAVE, -48, 1, "deneme:rakip"));
        d.run(() -> {
            BlockPos far = p(8, Y, 70);
            put(8, Y, 70, Blocks.STRUCTURE_BLOCK.defaultBlockState());
            k1.player.connection.handleSetStructureBlock(packet(far, StructureBlockEntity.UpdateType.SAVE_AREA, StructureMode.SAVE, -48, "deneme:rakip"));
            put(8, Y, 70, Blocks.AIR.defaultBlockState());
            structure(StructureBlockEntity.UpdateType.LOAD_AREA, StructureMode.LOAD, 10, 1, "deneme:rakip");
        });
        d.check("yapı bloğu rakibin kulesini kaydetmez", () -> block(44, Y, 70) == Blocks.AIR);
        d.console("kule yasak structure_block kapat");
        d.run(() -> put(34, Y, 70, Blocks.AIR.defaultBlockState()));
    }

    private void commandBlock(int x, int z, String command) {
        put(x, Y, z, Blocks.COMMAND_BLOCK.defaultBlockState());
        ((CommandBlockEntity) a().getBlockEntity(p(x, Y, z))).getCommandBlock().setCommand(command);
    }

    private ServerboundSetStructureBlockPacket packet(BlockPos at, StructureBlockEntity.UpdateType type, StructureMode mode, int dx, String name) {
        return new ServerboundSetStructureBlockPacket(at, type, mode, name, new BlockPos(dx, 0, 0), new net.minecraft.core.Vec3i(1, 1, 1), Mirror.NONE, Rotation.NONE, "",
                true, false, false, false, 1, 0);
    }

    private void structure(StructureBlockEntity.UpdateType type, StructureMode mode, int dx, int size, String name) {
        k1.player.connection.handleSetStructureBlock(packet(p(34, Y, 70), type, mode, dx, name));
    }

    // --- WorldEdit

    private void select(int x1, int y1, int z1, int x2, int y2, int z2) {
        type(k1, "//pos1 " + x1 + "," + y1 + "," + z1);
        type(k1, "//pos2 " + x2 + "," + y2 + "," + z2);
    }

    private void worldEditInBuild() throws Exception {
        d.run(() -> k1.at(36, Y, 5));
        select(60, Y, 60, 69, Y + 4, 69);
        String said = type(k1, "//set gold_block");
        d.note("//set yanıtı: " + said);
        d.check("WorldEdit kendi alanında çalışır", () -> all(60, Y, 60, 69, Y + 4, 69, one -> one == Blocks.GOLD_BLOCK));
        type(k1, "//undo");
        d.check("WorldEdit geri alır", () -> all(60, Y, 60, 69, Y + 4, 69, one -> one == Blocks.AIR));
        type(k1, "//redo");
        d.check("WorldEdit yineler", () -> all(60, Y, 60, 69, Y + 4, 69, one -> one == Blocks.GOLD_BLOCK));

        select(-60, Y, 60, -55, Y + 2, 65);
        String enemy = type(k1, "//set gold_block");
        d.check("WorldEdit rakip alana yazamaz ve nedenini söyler", () -> all(-60, Y, 60, -55, Y + 2, 65, one -> one == Blocks.AIR)
                && enemy.contains("kulesavasi.command.skipped") && enemy.contains("enemy_area"));
        select(25, Y, 74, 36, Y, 76);
        String cross = type(k1, "//set diamond_block");
        d.note("sınırı aşan //set yanıtı: " + cross);
        d.check("sınırı aşan seçimin yalnız izinli kısmı değişir", () -> all(32, Y, 74, 36, Y, 76, one -> one == Blocks.DIAMOND_BLOCK) && all(25, Y, 74, 31, Y, 76, one -> one == Blocks.AIR));
        d.check("kaç blok atlandığı söylenir", () -> cross.contains("args=[21,"));

        d.run(() -> put(-45, Y, 78, Blocks.EMERALD_BLOCK.defaultBlockState()));
        select(-45, Y, 78, -45, Y, 78);
        String moved = type(k1, "//move 90 east");
        d.check("rakibin bloğu taşınamaz", () -> block(-45, Y, 78) == Blocks.EMERALD_BLOCK && block(45, Y, 78) != Blocks.EMERALD_BLOCK && moved.contains("kulesavasi.command.unread"));
        // Kopyala, 90 blok öteye yapıştır: gizli kule kendi alanına taşınmış olurdu.
        d.run(() -> k1.at(-45 + 90, Y, 78));
        type(k1, "//copy");
        d.run(() -> k1.at(-45 + 180, Y, 78));
        type(k1, "//paste");
        d.check("gizli kule WorldEdit ile kopyalanamaz", () -> block(45, Y, 78) != Blocks.EMERALD_BLOCK);
        d.run(() -> k1.at(36, Y, 5));

        // Kendi alanındaki kopya rakibe yapıştırılamaz.
        select(60, Y, 60, 62, Y, 62);
        d.run(() -> k1.at(60, Y + 6, 60));
        type(k1, "//copy");
        d.run(() -> k1.at(-60, Y + 6, 10));
        type(k1, "//paste");
        d.run(() -> k1.at(36, Y, 5));
        d.check("WorldEdit rakip alana yapıştıramaz", () -> all(-61, Y, 8, -55, Y, 14, one -> one != Blocks.GOLD_BLOCK));

        // Fırça sınırın dibinde
        d.run(() -> {
            put(34, Y + 1, 36, Blocks.STONE.defaultBlockState());
            k1.at(38, Y, 36);
            k1.hold(Items.IRON_SHOVEL);
        });
        type(k1, "/brush sphere iron_block 4");
        d.run(() -> k1.useLooking(Items.IRON_SHOVEL, p(34, Y + 1, 36)));
        d.ticks(3);
        d.check("WorldEdit fırçası kendi alanını boyar", () -> block(34, Y + 1, 37) == Blocks.IRON_BLOCK);
        d.check("WorldEdit fırçası sınırı aşmaz", () -> all(28, G - 4, 30, 31, Y + 6, 42, one -> one != Blocks.IRON_BLOCK));

        // Takımda bir tane olan blok, seçimle çoğaltılamaz ve mod yerini bilir.
        d.run(() -> k1.at(36, Y, 5));
        d.run(() -> {
            BlockPos old = Posts.pos(m().team(TeamColor.RED), PostKind.GENERATOR);
            if (old != null) {
                Context.asSystem(() -> a().setBlockAndUpdate(old, Blocks.AIR.defaultBlockState()));
            }
        });
        select(70, Y, 5, 74, Y, 5);
        type(k1, "//set kulesavasi:generator");
        d.check("WorldEdit takıma tek jeneratör koyar ve mod onu tanır", () -> {
            int found = 0;
            for (int x = 70; x <= 74; x++) {
                found += block(x, Y, 5) == ModBlocks.GENERATOR.get() ? 1 : 0;
            }
            BlockPos known = Posts.pos(m().team(TeamColor.RED), PostKind.GENERATOR);
            return found == 1 && known != null && known.getZ() == 5 && known.getX() >= 70;
        });
        d.run(() -> {
            ArmorStand stand = new ArmorStand(a(), 66.5, Y, 30.5);
            Context.asSystem(() -> a().addFreshEntity(stand));
        });
        type(k1, "/remove armor_stands -1");
        d.ticks(2);
        d.check("WorldEdit rakibin varlıklarını silemez", () -> count(EntityTypes.ARMOR_STAND, -60, Y, 30) == 1);

        select(33, -40, 1, 81, 20, 81);
        long start = System.nanoTime();
        type(k1, "//set stone");
        d.note("WorldEdit ile " + 49 * 61 * 81 + " blok: " + (System.nanoTime() - start) / 1_000_000 + " ms");
        start = System.nanoTime();
        type(k1, "//set dirt");
        type(k1, "//set stone");
        d.note("ikinci ve üçüncü kez: " + (System.nanoTime() - start) / 2_000_000 + " ms");
        d.check("büyük //set kendi alanında tamamlanır", () -> all(33, -40, 1, 81, 20, 81, one -> one == Blocks.STONE));
    }

    // --- Savaş ve tamir

    private void battle() throws Exception {
        d.run(() -> List.of(k1, k2, m1, m2).forEach(bot -> bot.command("kule hazir")));
        d.ticks(5);
        d.check("herkes hazır olunca geri sayım başlar", () -> m().phase() == Phase.COUNTDOWN);
        d.waitFor("savaş", 700, () -> m().phase() == Phase.BATTLE);
        String said = type(k1, "fill 60 41 40 62 41 42 bricks");
        d.check("savaşta /fill kendi alanında bile kapalı", () -> all(60, Y, 40, 62, Y, 42, one -> one != Blocks.BRICKS) && said.contains("banned_command"));
        if (worldEdit) {
            type(k1, "//pos1 60,41,40");
            type(k1, "//pos2 62,41,42");
            String closed = type(k1, "//set bricks");
            d.check("savaşta WorldEdit de kapalı", () -> all(60, Y, 40, 62, Y, 42, one -> one != Blocks.BRICKS) && closed.contains("banned_command"));
            d.run(() -> {
                k1.at(60, Y, 44);
                k1.useLooking(Items.IRON_SHOVEL, p(60, G, 40));
            });
            d.ticks(2);
            d.check("savaşta WorldEdit fırçası da kapalı", () -> all(56, G - 3, 36, 64, Y + 4, 44, one -> one != Blocks.IRON_BLOCK));
        }
    }

    private void repair() throws Exception {
        d.console("kule bitir");
        d.ticks(5);
        d.console("kule yeniraunt");
        d.waitFor("tamir", 1200, () -> !m().wallDown() && m().phase() == Phase.BUILD);
        d.ticks(5);
        d.run(() -> k1.at(34, Y, 40));
        d.check("tamirde kendi tamponunun üç sırasına da koyar ve kırar", () -> {
            for (int x = 31; x >= 29; x--) {
                put(x, G, 40, Blocks.STONE.defaultBlockState());
                put(x, Y, 40, Blocks.AIR.defaultBlockState());
                if (!k1.places(Items.STONE, p(x, Y, 40)) || !k1.breaks(p(x, Y, 40))) {
                    return false;
                }
            }
            return true;
        });
        d.check("tamirde kendi tamponunun en altına ve en üstüne dokunur", () -> {
            put(30, 103, 40, Blocks.STONE.defaultBlockState());
            boolean top = k1.places(Items.STONE, p(30, 104, 40)) && !k1.places(Items.STONE, p(30, 105, 40));
            put(30, 104, 40, Blocks.AIR.defaultBlockState());
            put(30, 103, 40, Blocks.AIR.defaultBlockState());
            return top && k1.breaks(p(30, -60, 40)) && !k1.breaks(p(30, -61, 40));
        });
        d.check("mavi de kendi tamponuna koyar", () -> {
            m1.at(-34, Y, 40);
            put(-31, G, 40, Blocks.STONE.defaultBlockState());
            return m1.places(Items.STONE, p(-31, Y, 40)) && m1.breaks(p(-31, Y, 40));
        });
        d.check("tamirde rakip tampona ve alana koyamaz", () -> {
            boolean blocked = true;
            for (int x : new int[] {-29, -30, -32, -33, -40}) {
                put(x, G, 42, Blocks.STONE.defaultBlockState());
                blocked &= !k1.places(Items.STONE, p(x, Y, 42)) == x <= -30;
            }
            k1.breaks(p(-29, Y, 42));
            return blocked;
        });
        d.check("jeneratör ve çekirdek tampona konmaz", () -> !k1.places(ModBlocks.GENERATOR.get().asItem(), p(30, Y, 40)) && !k1.places(ModBlocks.TRAP_CORE.get().asItem(), p(30, Y, 40)));
        d.run(() -> {
            k1.at(36, Y, 5);
            put(30, Y, 60, Blocks.WATER.defaultBlockState());
        });
        type(k1, "fill 29 41 44 33 42 46 stone");
        d.check("tamirde /fill de tampona yazar", () -> all(29, Y, 44, 33, 42, 46, one -> one == Blocks.STONE));
        refused("tamirde rakip tampona /fill çalışmaz", "fill -31 41 44 -30 42 46 stone", "enemy_buffer", () -> all(-31, Y, 44, -30, 42, 46, one -> one == Blocks.AIR));
        d.ticks(40);
        d.check("tamirde sahibin suyu tamponunda akar, şeride taşmaz", () -> block(31, Y, 60) == Blocks.WATER && block(28, Y, 60) == Blocks.AIR);
        if (worldEdit) {
            select(-34, Y, 48, 30, Y, 48);
            type(k1, "//set bricks");
            d.check("tamirde WorldEdit tampona ve şeride yazar, duvara ve rakibe yazamaz", () -> all(29, Y, 48, 30, Y, 48, one -> one == Blocks.BRICKS) && block(20, Y, 48) == Blocks.BRICKS
                    && all(-34, Y, 48, -30, Y, 48, one -> one != Blocks.BRICKS) && block(0, Y, 48) != Blocks.BRICKS);
        }
    }

    /** Arena dışındaki elle çizilmiş bölge. */
    private void regions() throws Exception {
        ServerLevel world = d.server.overworld();
        int y = 150;
        d.run(() -> {
            m1.at(1200, y, 1200);
            m1.command("kule bolge sec 1");
            m1.at(1210, y + 5, 1210);
            m1.command("kule bolge sec 2");
            m1.command("kule bolge kur komutdeneme mavi");
            k1.at(1190, y, 1190);
        });
        d.console("forceload add 1185 1185 1225 1225");
        d.waitFor("bölge parçaları", 600, () -> world.hasChunkAt(p(1190, y, 1205)) && world.hasChunkAt(p(1205, y, 1205)) && world.hasChunkAt(p(1220, y, 1220)));
        d.check("bölge kuruldu", () -> GameService.get().state().regions().regions().size() == 1);
        java.util.function.BiPredicate<Integer, Block> at = (x, block) -> world.getBlockState(p(x, y, 1205)).is(block);
        refused("başkasının bölgesine /fill çalışmaz", "fill 1190 150 1205 1205 150 1205 stone", "enemy_buffer", () -> at.test(1190, Blocks.AIR) && at.test(1205, Blocks.AIR));
        type(k1, "fill 1190 150 1205 1196 150 1205 stone");
        d.check("bölgenin dışında /fill çalışır", () -> at.test(1190, Blocks.STONE) && at.test(1196, Blocks.STONE));
        type(m1, "fill 1197 150 1205 1205 150 1205 bricks");
        d.check("sahibi kendi bölgesine ve tamponuna yazar", () -> at.test(1197, Blocks.BRICKS) && at.test(1205, Blocks.BRICKS));
        if (worldEdit) {
            select(1190, y, 1205, 1205, y, 1205);
            type(k1, "//set gold_block");
            d.check("WorldEdit bölgede de aynı kurala uyar", () -> at.test(1190, Blocks.GOLD_BLOCK) && at.test(1196, Blocks.GOLD_BLOCK) && at.test(1197, Blocks.BRICKS) && at.test(1205, Blocks.BRICKS));
        }
        d.run(() -> m1.command("kule bolge sil komutdeneme"));
        type(k1, "setblock 1205 150 1205 stone");
        d.check("bölge silinince komut serbest", () -> at.test(1205, Blocks.STONE));
    }
}
