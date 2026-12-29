package com.cayadev.kulesavasi.itest;

import com.cayadev.kulesavasi.KuleConfig;
import com.cayadev.kulesavasi.block.ModBlocks;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.PostKind;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.gun.Attachment.Mag;
import com.cayadev.kulesavasi.core.gun.Attachment.Muzzle;
import com.cayadev.kulesavasi.core.gun.Attachment.Optic;
import com.cayadev.kulesavasi.core.gun.Attachment.Underbarrel;
import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.core.gun.GunState;
import com.cayadev.kulesavasi.core.trap.Part;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.game.Posts;
import com.cayadev.kulesavasi.gun.GunItem;
import com.cayadev.kulesavasi.gun.Guns;
import com.cayadev.kulesavasi.item.ModItems;
import com.cayadev.kulesavasi.rules.Context;
import com.cayadev.kulesavasi.trap.TrapCoreBlockEntity;
import com.cayadev.kulesavasi.trap.TrapPages;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * README resimlerinin maçı: gerçek istemcideki oyuncu, yanında ve karşısında sahte oyuncular, iki dolu kule. İstemci bir
 * dosyaya sahnenin adını yazar, burası sahneyi oyunun kendi kurallarıyla kurar ve cevap dosyasını bırakır.
 */
final class Showcase {
    private static final int G = 40;
    /** Kulelerin ortası, arenanın ortasına göre. */
    private static final int RED_X = 51;
    private static final int BLUE_X = -52;
    private static final int Z = 41;
    static final Path ROOM = Path.of("../vitrin");
    static final boolean ENGLISH = "en".equals(System.getProperty("kulesavasi.dil"));
    static final String ME = ENGLISH ? "Player1" : "Oyuncu1";

    private final Driver d;
    private final Bot friend;
    private final Bot r1;
    private final Bot r2;
    private int ox;
    private Map<Long, String> red;
    private Map<Long, String> blue;

    Showcase(Driver d) {
        this.d = d;
        friend = new Bot(d.server, ENGLISH ? "Player2" : "Oyuncu2");
        r1 = new Bot(d.server, ENGLISH ? "Rival1" : "Rakip1");
        r2 = new Bot(d.server, ENGLISH ? "Rival2" : "Rakip2");
    }

    private static Match m() {
        return GameService.get().match();
    }

    private static ServerLevel a() {
        return GameService.get().arena();
    }

    private ServerPlayer me() {
        return d.server.getPlayerList().getPlayerByName(ME);
    }

    private PlayerState st(ServerPlayer player) {
        return m().player(player.getUUID());
    }

    private BlockPos p(int x, int y, int z) {
        return new BlockPos(ox + x, G + y, z);
    }

    private static void put(BlockPos pos, Block block) {
        Context.asSystem(() -> a().setBlockAndUpdate(pos, block.defaultBlockState()));
    }

    private void go(double x, double y, double z, double lookX, double lookY, double lookZ) {
        Vec3 eye = new Vec3(ox + x, G + y + 1.62, z);
        Vec3 to = new Vec3(ox + lookX, G + lookY, lookZ).subtract(eye);
        float yaw = (float) (Math.toDegrees(Math.atan2(to.z, to.x)) - 90);
        float pitch = (float) -Math.toDegrees(Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)));
        me().teleportTo(a(), ox + x, G + y, z, Set.of(), yaw, pitch, true);
    }

    private void fly(boolean on) {
        me().getAbilities().flying = on;
        me().onUpdateAbilities();
    }

    private void face(Bot bot, double x, double y, double z) {
        bot.player.lookAt(EntityAnchorArgument.Anchor.EYES, new Vec3(ox + x, G + y, z));
        bot.player.setYHeadRot(bot.player.getYRot());
        bot.player.setYBodyRot(bot.player.getYRot());
    }

    private void stand(Bot bot, double x, double y, double z, double lookX, double lookY, double lookZ) {
        bot.at(ox + x - 0.5, G + y, z - 0.5);
        face(bot, lookX, lookY, lookZ);
    }

    void run() throws Exception {
        Files.createDirectories(ROOM);
        d.waitFor("istemci", 6000, () -> me() != null);
        for (String line : List.of("gamerule random_tick_speed 0", "time set 7500", "weather clear")) {
            d.console(line);
        }
        if (ENGLISH) {
            for (String line : List.of("kule takim sil kirmizi", "kule takim sil mavi", "kule takim kur Red red", "kule takim kur Blue blue")) {
                d.console(line);
            }
        }
        d.run(() -> {
            d.server.getPlayerList().op(me().nameAndId());
            List.of(friend, r1, r2).forEach(Bot::join);
            mine("kule takim katil " + (ENGLISH ? "Red" : "kirmizi"));
            friend.command("kule takim katil " + (ENGLISH ? "Red" : "kirmizi"));
            r1.command("kule takim katil " + (ENGLISH ? "Blue" : "mavi"));
            r2.command("kule takim katil " + (ENGLISH ? "Blue" : "mavi"));
        });
        d.console("kule arena kur 2 orta");
        d.waitFor("arena", 3600, () -> m() != null && m().arenaReady());
        d.console("kule basla");
        d.waitFor("yapım", 200, () -> m().phase() == Phase.BUILD);
        ox = d.get(() -> m().originX());
        red = Towers.build(Towers.RED, -1);
        blue = Towers.build(Towers.BLUE, 1);
        answer("basla");
        for (int i = 0; ; i++) {
            Path ask = ROOM.resolve("istek-" + i);
            for (int wait = 0; !Files.exists(ask); wait++) {
                if (wait > 6000) {
                    throw new IllegalStateException("istemciden istek gelmedi: " + i);
                }
                Thread.sleep(50);
            }
            Thread.sleep(20);
            String step = Files.readString(ask).strip();
            d.note("sahne " + step);
            try {
                step(step);
            } catch (Exception | AssertionError e) {
                com.cayadev.kulesavasi.KuleSavasi.LOGGER.error("DENEME sahne kurulamadı: " + step, e);
                d.check("sahne " + step, false);
            }
            answer("cevap-" + i);
            if (step.equals("son")) {
                return;
            }
        }
    }

    private static void answer(String name) throws Exception {
        Files.writeString(ROOM.resolve(name), "tamam");
    }

    private void mine(String command) {
        d.server.getCommands().performPrefixedCommand(me().createCommandSourceStack(), command);
    }

    private void step(String step) throws Exception {
        if (step.startsWith("komut ")) {
            d.run(() -> mine(step.substring(6)));
            return;
        }
        switch (step) {
            case "yarim" -> half();
            case "tam" -> whole();
            case "duvar" -> d.run(() -> {
                fly(true);
                go(34, 13, 41.5, 0, 14, 41.5);
            });
            case "tuzakmenu" -> trapMenu();
            case "acilis" -> opening();
            case "savas" -> battle();
            case "nisanci" -> d.run(() -> {
                me().getInventory().setItem(0, gun(Gun.SNIPER, Optic.SCOPE_8X, Muzzle.SUPPRESSOR, Underbarrel.NONE));
                go(41.5, 28.05, 42.5, BLUE_X + 9.5, 35, 42.5);
                stand(r2, BLUE_X + 9.5, 34, 42.5, 40, 28, 42);
            });
            case "sis" -> smoke();
            case "sis2" -> d.run(() -> go(35.5, 11, 36.5, 0, 6, 42));
            case "ustten" -> d.run(() -> go(41.5, 28.05, 42.5, BLUE_X, 16, 41));
            case "kafes" -> trap(Part.CAGE, 20);
            case "diken" -> trap(Part.SPIKES, 1);
            case "ates" -> trap(Part.FLAME, 5);
            case "zindan" -> dungeon();
            case "gosteri" -> show();
            case "arsiv" -> archive();
            case "arsivgoz" -> d.run(() -> {
                me().getAbilities().flying = true;
                me().onUpdateAbilities();
                d.note("arşivde yer " + me().position() + " dünya " + me().level().dimension());
                tour(0, 72, 81, 0, 8, 38);
            });
            case "arsivgoz2" -> d.run(() -> tour(78, 58, 80, -6, 8, 30));
            case "arsivgoz3" -> d.run(() -> tour(80, 34, 74, -20, 14, 36));
            case "arsivgoz4" -> d.run(() -> tour(0, 50, 81, 0, 14, 20));
            case "atolye" -> d.run(() -> {
                while (m().team(TeamColor.RED).points() < 60) {
                    m().award(TeamColor.RED, 1);
                }
                go(47.5, 1, 37.5, 48.5, 1.5, 34.5);
            });
            case "son" -> d.check("istemci sonuna kadar oynadı", true);
            default -> throw new IllegalArgumentException(step);
        }
        d.ticks(5);
    }

    // --- Yapım

    private void place(Map<Long, String> tower, int middle, int fromY, int toY) {
        Context.asSystem(() -> {
            for (int pass = 0; pass < 2; pass++) {
                for (var entry : tower.entrySet()) {
                    int[] at = Towers.unpack(entry.getKey());
                    if (at[1] < fromY || at[1] > toY) {
                        continue;
                    }
                    BlockPos pos = p(at[0] + middle, at[1], at[2] + Z);
                    if (pass == 0) {
                        a().setBlock(pos, parse(entry.getValue()), 2 | 16);
                    } else {
                        BlockState now = a().getBlockState(pos);
                        BlockState fit = Block.updateFromNeighbourShapes(now, a(), pos);
                        if (fit != now && !fit.isAir()) {
                            a().setBlock(pos, fit, 2 | 16);
                        }
                    }
                }
            }
        });
    }

    private static BlockState parse(String text) {
        try {
            return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, "minecraft:" + text, false).blockState();
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(text, e);
        }
    }

    private void sweep() {
        for (ItemEntity item : a().getEntitiesOfClass(ItemEntity.class, new AABB(p(-90, -5, -10)).minmax(new AABB(p(90, 60, 95))))) {
            item.discard();
        }
    }

    private void half() throws Exception {
        d.run(() -> {
            for (TeamColor color : List.of(TeamColor.RED, TeamColor.BLUE)) {
                Bot bot = color == TeamColor.RED ? friend : r1;
                for (PostKind kind : PostKind.values()) {
                    BlockPos post = Posts.pos(m().team(color), kind);
                    if (post != null) {
                        bot.at(post.getX() + 1, post.getY(), post.getZ());
                        bot.breaks(post);
                    }
                }
            }
            place(red, RED_X, -1, 16);
            sweep();
            ServerPlayer me = me();
            me.getInventory().clearContent();
            for (net.minecraft.world.item.Item item : List.of(Items.STONE_BRICKS, Items.STONE_BRICK_STAIRS, Items.POLISHED_ANDESITE, Items.SPRUCE_PLANKS, Items.SPRUCE_LOG, Items.LANTERN)) {
                me.getInventory().add(new ItemStack(item, 64));
            }
            fly(true);
            go(34, 17, 62, 49, 12, 41);
            friend.hold(Items.STONE_BRICKS);
            friend.player.getAbilities().flying = true;
            stand(friend, 40.5, 17, 46.5, 43, 16, 44);
        });
        d.ticks(20);
        // Arkadaşı bir sıra tuğla koyar.
        for (int z = 48; z >= 45; z--) {
            BlockPos below = p(43, 16, z);
            d.run(() -> {
                stand(friend, 40.8, 17, below.getZ() + 1.5, 43, 16.5, below.getZ() + 0.5);
                friend.use(below, net.minecraft.core.Direction.UP);
            });
            d.ticks(4);
        }
    }

    private void whole() throws Exception {
        d.run(() -> {
            friend.player.getAbilities().flying = false;
            place(red, RED_X, -1, 90);
            place(blue, BLUE_X, -1, 90);
            for (int side : new int[] {1, -1}) {
                // Zindanın kapısı
                int x = side > 0 ? RED_X - (-Towers.RED.radius() + 6) : BLUE_X - Towers.BLUE.radius() + 6;
                int z = Z + (side > 0 ? Towers.RED.radius() : Towers.BLUE.radius()) - 3;
                put(p(x, 1, z), side > 0 ? Blocks.SPRUCE_FENCE_GATE : Blocks.DARK_OAK_FENCE_GATE);
                put(p(x, 2, z), Blocks.AIR);
            }
            Context.asSystem(() -> {
                for (int side : new int[] {1, -1}) {
                    int x = side > 0 ? RED_X - (-Towers.RED.radius() + 6) : BLUE_X - Towers.BLUE.radius() + 6;
                    int z = Z + (side > 0 ? Towers.RED.radius() : Towers.BLUE.radius()) - 3;
                    a().setBlockAndUpdate(p(x, 1, z), a().getBlockState(p(x, 1, z)).setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING,
                            side > 0 ? net.minecraft.core.Direction.WEST : net.minecraft.core.Direction.EAST));
                }
            });
            sweep();
        });
        d.ticks(5);
        posts(friend, -1, RED_X, Towers.RED.radius());
        posts(r1, 1, BLUE_X, Towers.BLUE.radius());
        for (TeamColor color : List.of(TeamColor.RED, TeamColor.BLUE)) {
            d.note(color + " görev blokları: " + d.get(() -> java.util.Arrays.stream(PostKind.values()).map(kind -> kind + " " + Posts.pos(m().team(color), kind)).toList())
                    + ", kontrol: " + d.get(() -> com.cayadev.kulesavasi.game.Scan.team(a(), m(), color)));
        }
        d.run(() -> {
            fly(true);
            go(20, 20, 66, 50, 14, 41);
            stand(friend, 41, 1, 40.5, 30, 1, 41);
        });
    }

    /** Görev blokları zemin kata: zindan arkadaki hücreye, ötekiler duvar diplerine. */
    private void posts(Bot bot, int front, int middle, int r) {
        int[][] spots = {{r - 2, -r + 1}, {-r + 4, r - 3}, {-1, r - 2}, {r - 2, r - 2}, {-r + 2, -r + 3}, {3, -r + 1}};
        for (PostKind kind : PostKind.values()) {
            int[] at = spots[kind.ordinal()];
            BlockPos pos = p(middle + at[0] * front, 1, Z + at[1]);
            d.run(() -> {
                bot.at(pos.getX() + (pos.getX() > ox + middle ? -1 : 1), pos.getY(), pos.getZ());
                put(pos, Blocks.AIR);
                bot.places(ModBlocks.of(kind).asItem(), pos);
            });
        }
    }

    private TrapCoreBlockEntity core(BlockPos pos, Object... parts) {
        put(pos, ModBlocks.TRAP_CORE.get());
        TrapCoreBlockEntity core = (TrapCoreBlockEntity) a().getBlockEntity(pos);
        core.owner = me().getUUID();
        core.ownerName = ME;
        int effects = 0;
        int links = 0;
        for (int i = 0; i < parts.length; i++) {
            Part part = (Part) parts[i];
            boolean number = i + 1 < parts.length && parts[i + 1] instanceof Integer;
            String slot = part.kind() == Part.Kind.TRIGGER ? "tetik" : part.kind() == Part.Kind.COVER ? "kaplama" : part.kind() == Part.Kind.LINK ? "bag" + ++links : "etki" + ++effects;
            TrapPages.set(core, slot, part, number ? (Integer) parts[i + 1] : part.start());
            i += number ? 1 : 0;
        }
        return core;
    }

    private void trapMenu() throws Exception {
        d.run(() -> {
            fly(false);
            TrapCoreBlockEntity first = core(p(39, 0, 46), Part.PRESSURE, Part.DELAY, 1, Part.CAGE, 20, Part.SPIKES, 2, Part.FALSE_FLOOR);
            TrapCoreBlockEntity second = core(p(38, 0, 49), Part.REMOTE, Part.FLAME, 5);
            first.node.wires.add(second.getBlockPos().asLong());
            go(37, 1, 45, 39, 0.5, 46.5);
        });
        d.ticks(10);
        d.run(() -> mine("kule tuzak ac " + (ox + 39) + " " + G + " 46"));
    }

    // --- Savaş

    private void opening() throws Exception {
        d.run(() -> {
            put(p(39, 0, 46), Blocks.GRASS_BLOCK);
            put(p(38, 0, 49), Blocks.GRASS_BLOCK);
            KuleConfig.SHOW_ENABLED.set(false);
            mine("kule hazir");
            for (Bot bot : List.of(friend, r1, r2)) {
                bot.command("kule hazir");
            }
        });
        d.waitFor("duvarın inişi", 1200, () -> m().phase() == Phase.OPENING || m().phase() == Phase.BATTLE);
        d.run(() -> go(41.5, 28.05, 42.5, -10, 14, 41));
    }

    private static ItemStack gun(Gun gun, Optic optic, Muzzle muzzle, Underbarrel under) {
        ItemStack stack = Guns.loaded(gun);
        GunState state = GunItem.state(stack);
        GunItem.setState(stack, new GunState(state.loaded(), state.chambered(), state.fireMode(), optic, muzzle, Mag.STANDARD, under));
        return stack;
    }

    private void battle() throws Exception {
        d.waitFor("savaş", 1200, () -> m().phase() == Phase.BATTLE);
        d.note("sunucuda duvardan kalan: " + d.get(() -> {
            int left = 0;
            for (BlockPos pos : BlockPos.betweenClosed(p(-1, 1, 0), p(0, 64, 82))) {
                left += a().getBlockState(pos).isAir() ? 0 : 1;
            }
            return left;
        }));
        d.waitFor("korumalar", 600, () -> List.of(me(), friend.player, r1.player, r2.player).stream().allMatch(player -> st(player).protection() == 0));
        d.run(() -> {
            for (Bot bot : List.of(friend, r1, r2)) {
                bot.wear(ModItems.HELMET.get(), EquipmentSlot.HEAD);
                bot.wear(ModItems.CHESTPLATE.get(), EquipmentSlot.CHEST);
                bot.wear(ModItems.LEGGINGS.get(), EquipmentSlot.LEGS);
                bot.wear(ModItems.BOOTS.get(), EquipmentSlot.FEET);
            }
            me().setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.HELMET.get()));
            me().setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.CHESTPLATE.get()));
            me().setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.LEGGINGS.get()));
            me().setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.BOOTS.get()));
            var bag = me().getInventory();
            bag.setItem(0, gun(Gun.RIFLE, Optic.HOLO, Muzzle.COMPENSATOR, Underbarrel.NONE));
            bag.setItem(1, gun(Gun.PISTOL, Optic.RED_DOT, Muzzle.NONE, Underbarrel.NONE));
            bag.setItem(2, new ItemStack(ModItems.CLIP.get(), 6));
            bag.setItem(3, new ItemStack(ModItems.SMOKE_GRENADE.get(), 2));
            bag.setItem(4, new ItemStack(ModItems.FRAG_GRENADE.get(), 2));
            bag.setItem(5, new ItemStack(ModItems.ARMOR_PLATE.get(), 2));
            bag.setItem(6, new ItemStack(ModItems.GRAPPLE.get()));
            bag.setItem(7, new ItemStack(Items.COOKED_BEEF, 24));
            friend.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, Guns.loaded(Gun.RIFLE));
            r1.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, Guns.loaded(Gun.KZ47));
            r2.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, Guns.loaded(Gun.HM9));
            go(17, 1, 45.5, -12, 4.2, 42);
            stand(friend, 11, 1, 40.5, -9, 1.6, 41);
            stand(r1, -4, 1, 42.5, 17, 1.6, 45);
            stand(r2, -14, 1, 39.5, 11, 1.6, 41);
        });
    }

    private void smoke() throws Exception {
        d.run(() -> {
            me().getInventory().setItem(0, gun(Gun.RIFLE, Optic.HOLO, Muzzle.COMPENSATOR, Underbarrel.NONE));
            go(22.5, 1, 45.5, -10, 5, 42);
            stand(friend, 14, 1, 41.5, 0, 1.6, 41);
            stand(r1, -20, 1, 42.5, 17, 1.6, 45);
            stand(r2, -24, 1, 38.5, 11, 1.6, 41);
            for (BlockPos at : List.of(p(-2, 1, 47), p(-3, 1, 36))) {
                put(at, ModBlocks.SMOKE_TNT.get());
                friend.hold(Items.FLINT_AND_STEEL);
                friend.at(at.getX() + 1, at.getY(), at.getZ());
                friend.use(at, net.minecraft.core.Direction.UP);
            }
            friend.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, Guns.loaded(Gun.RIFLE));
            stand(friend, 14, 1, 41.5, 0, 1.6, 41);
        });
        d.ticks(200);
    }

    private void trap(Part part, int value) throws Exception {
        BlockPos at = p(50, 0, 57);
        d.run(() -> {
            stand(r1, 44.5, 1, 57.5, 56, 1.6, 57);
            stand(friend, 52.5, 1, 54.0, 50, 1.6, 57);
            r1.player.setHealth(20);
            r1.player.clearFire();
            me().getInventory().setItem(0, gun(Gun.RIFLE, Optic.HOLO, Muzzle.COMPENSATOR, Underbarrel.NONE));
            core(at, Part.PRESSURE, part, value);
            go(54.5, 1, 58.8, 50, 1.3, 57);
        });
        d.ticks(40);
        d.run(() -> stand(r1, 50.5, 1, 57.5, 54.5, 1.6, 58.5));
        d.ticks(part == Part.CAGE ? 10 : 6);
    }

    private void dungeon() throws Exception {
        d.run(() -> {
            put(p(50, 0, 57), Blocks.GRASS_BLOCK);
            stand(r1, 20, 1, 41.5, 0, 1, 41);
            stand(friend, 21, 1, 41.5, 0, 1, 41);
            r1.vulnerable();
            r1.player.clearFire();
            r1.player.hurtServer(a(), a().damageSources().playerAttack(friend.player), 1000);
        });
        d.ticks(5);
        d.run(() -> friend.player.setShiftKeyDown(true));
        d.waitFor("esir alma", 400, () -> st(r1.player).status() == PlayerState.Status.CARRIED);
        BlockPos post = d.get(() -> Posts.pos(m().team(TeamColor.RED), PostKind.DUNGEON));
        d.run(() -> friend.at(post.getX() + 1, post.getY(), post.getZ()));
        d.waitFor("zindan", 400, () -> st(r1.player).status() == PlayerState.Status.CAPTIVE);
        d.run(() -> {
            friend.player.setShiftKeyDown(false);
            double x = post.getX() - ox + 0.5;
            stand(friend, x - 3.2, 1, 42.2, x, 1.6, 47);
            stand(r1, x + 0.9, 1, 45.9, x, 1.6, 41);
            go(x - 0.2, 1, 39.6, x + 0.2, 1.7, 46);
        });
        d.ticks(20);
    }

    private void show() throws Exception {
        d.run(() -> {
            KuleConfig.SHOW_ENABLED.set(true);
            m().rules().downed = false;
        });
        for (int i = 0; i < 80 && d.get(() -> m().phase() == Phase.BATTLE); i++) {
            ServerPlayer from = i % 3 == 0 ? friend.player : d.get(this::me);
            for (Bot bot : List.of(r1, r2)) {
                if (d.get(() -> m().phase() != Phase.BATTLE)) {
                    break;
                }
                d.waitFor("rakibin koruması", 400, () -> st(bot.player).dead() || st(bot.player).protection() == 0 || !st(bot.player).alive());
                d.run(() -> {
                    bot.vulnerable();
                    bot.player.hurtServer(a(), a().damageSources().playerAttack(from), 1000);
                    bot.command("kule canlan");
                });
            }
        }
        d.note("raunt sonu: " + d.get(() -> m().phase()));
        d.waitFor("gösteri", 200, () -> GameService.get().show().running());
    }

    private void archive() throws Exception {
        d.waitFor("gösterinin sonu", 2400, () -> !GameService.get().show().running());
        String match = d.get(() -> m().id());
        d.console("kule bitir");
        d.waitFor("arşiv", 1200, () -> GameService.get().backups().archived().contains(match + "-r1-son"));
        d.note("arşiv: " + GameService.get().backups().archived());
        d.console("kule kapat");
        d.ticks(40);
        d.run(() -> mine("kule arsiv gez " + match + "-r1-son"));
    }

    /** Arşiv dünyasında arena kendi yerinde durur mu bilinmez; oyuncunun konduğu yer ortası sayılır. */
    private void tour(double x, double y, double z, double lookX, double lookY, double lookZ) {
        Vec3 eye = new Vec3(ox + x, G + y + 1.62, z);
        Vec3 to = new Vec3(ox + lookX, G + lookY, lookZ).subtract(eye);
        float yaw = (float) (Math.toDegrees(Math.atan2(to.z, to.x)) - 90);
        float pitch = (float) -Math.toDegrees(Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)));
        me().teleportTo(me().level(), ox + x, G + y, z, Set.of(), yaw, pitch, true);
    }
}
