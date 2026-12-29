package com.cayadev.kulesavasi.itest;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.block.ModBlocks;
import com.cayadev.kulesavasi.clone.CloneEntity;
import com.cayadev.kulesavasi.clone.Clones;
import com.cayadev.kulesavasi.clone.ScoutMap;
import com.cayadev.kulesavasi.core.Crate;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.PostKind;
import com.cayadev.kulesavasi.core.Role;
import com.cayadev.kulesavasi.core.Stat;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.shop.Good;
import com.cayadev.kulesavasi.core.trap.Part;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.game.Posts;
import com.cayadev.kulesavasi.gun.Guns;
import com.cayadev.kulesavasi.item.ModItems;
import com.cayadev.kulesavasi.net.SteerPayload;
import com.cayadev.kulesavasi.rules.Context;
import com.cayadev.kulesavasi.trap.TrapCoreBlockEntity;
import com.cayadev.kulesavasi.trap.TrapPages;
import com.cayadev.kulesavasi.war.Supplies;
import java.util.List;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Atölye, ikmal, onarım, roller, gözetleme, ateşkes, siper, top, kanca, klon ve harita. */
final class WarBattle {
    private static final int G = 40;
    private final Driver d;
    private final Bot k1;
    private final Bot k2;
    private final Bot m1;
    private final Bot m2;
    private int ox;

    WarBattle(Driver d, Bot k1, Bot k2, Bot m1, Bot m2) {
        this.d = d;
        this.k1 = k1;
        this.k2 = k2;
        this.m1 = m1;
        this.m2 = m2;
    }

    private static GameService game() {
        return GameService.get();
    }

    private static Match m() {
        return GameService.get().match();
    }

    private static ServerLevel a() {
        return GameService.get().arena();
    }

    private static PlayerState st(Bot bot) {
        return m().player(Bot.id(bot.name));
    }

    private static int points(TeamColor team) {
        return m().team(team).points();
    }

    private static int count(Bot bot, Item item) {
        return bot.player.getInventory().countItem(item);
    }

    private static int sx(int x) {
        return x >= 16 ? x + 16 : x <= -17 ? x - 16 : x;
    }

    private BlockPos p(int x, int y, int z) {
        return new BlockPos(ox + sx(x), G + y, z);
    }

    private static void put(BlockPos pos, Block block) {
        Context.asSystem(() -> a().setBlockAndUpdate(pos, block.defaultBlockState()));
    }

    private void at(Bot bot, int x, int y, int z) {
        bot.at(ox + sx(x), G + y, z);
    }

    private static void hand(Bot bot, ItemStack stack) {
        bot.player.setItemInHand(InteractionHand.MAIN_HAND, stack);
    }

    private static List<Clones.Clone> clones(Bot bot) {
        return game().clones().of(Bot.id(bot.name));
    }

    private static CloneEntity clone(Bot bot) {
        return clones(bot).getFirst().entity();
    }

    private void home() throws Exception {
        d.run(() -> {
            at(k1, 25, 1, 20);
            at(k2, 27, 1, 20);
            at(m1, -25, 1, 20);
            at(m2, -27, 1, 20);
            for (Bot bot : List.of(k1, k2, m1, m2)) {
                bot.player.setHealth(20);
                bot.player.clearFire();
                bot.player.setSprinting(false);
                bot.player.setShiftKeyDown(false);
                hand(bot, ItemStack.EMPTY);
            }
        });
        d.ticks(2);
    }

    void run() throws Exception {
        d.console("kule arena kur 2 kucuk");
        d.waitFor("atölye arenası", 2400, () -> m() != null && m().arenaReady());
        d.console("kule basla");
        d.ticks(3);
        ox = d.get(() -> m().originX());
        d.run(this::build);
        d.run(() -> {
            k1.command("kule rol engineer");
            k2.command("kule rol engineer");
            k2.command("kule rol rescuer");
            m1.command("kule rol archer");
        });
        d.check("takımda her rolden bir kişi", () -> st(k1).role() == Role.ENGINEER && st(k2).role() == Role.RESCUER && st(m1).role() == Role.ARCHER);
        for (Bot bot : List.of(k1, k2, m1, m2)) {
            d.run(() -> bot.command("kule hazir"));
        }
        d.waitFor("atölyeli savaş", 700, () -> m().phase() == Phase.BATTLE);
        d.waitFor("korumalar", 400, () -> List.of(k1, k2, m1, m2).stream().allMatch(bot -> st(bot).protection() == 0));
        d.check("herkese raunt başına bir klon", () -> count(k1, ModItems.CLONE.get()) == 1 && count(m2, ModItems.CLONE.get()) == 1);
        d.check("okçu 16 ok alır", () -> count(m1, Items.ARROW) >= 16);
        home();
        shop();
        crate();
        repair();
        cover();
        cannon();
        grapple();
        watch();
        outpost();
        clones();
        control();
        truce();
        body();
        d.console("kule bitir");
        d.waitFor("bitti", 100, () -> m().phase() == Phase.ENDED);
        d.check("raunt bitince klon ve sandık kalmaz", () -> game().clones().all().isEmpty() && m().crates().isEmpty());
        d.console("kule kapat");
    }

    private void build() {
        // Onarılacak duvar
        for (int z = 28; z <= 34; z++) {
            for (int y = 1; y <= 6; y++) {
                put(p(20, y, z), Blocks.STONE_BRICKS);
            }
        }
        // Kancayla çıkılacak duvar
        for (int z = 36; z <= 40; z++) {
            for (int y = 1; y <= 7; y++) {
                put(p(30, y, z), Blocks.OAK_PLANKS);
            }
        }
        // Klonun tetikleyeceği tuzak ve bakacağı oda
        put(p(-20, 0, 10), ModBlocks.TRAP_CORE.get());
        TrapCoreBlockEntity core = (TrapCoreBlockEntity) a().getBlockEntity(p(-20, 0, 10));
        TrapPages.set(core, "tetik", Part.PROXIMITY, 2);
        TrapPages.set(core, "etki1", Part.SPIKES, 1);
        core.look = Blocks.GRASS_BLOCK.defaultBlockState();
        put(p(-22, 1, 14), Blocks.CHEST);
        for (int y = 1; y <= 3; y++) {
            put(p(-24, y, 8), Blocks.BRICKS);
            put(p(-24, y, 9), Blocks.BRICKS);
            put(p(-24, y, 10), Blocks.BRICKS);
        }
    }

    private void rich(TeamColor team, int points) {
        while (points(team) < points) {
            m().award(team, 1);
        }
    }

    private void shop() throws Exception {
        BlockPos shop = d.get(() -> Posts.pos(m().team(TeamColor.RED), PostKind.SHOP));
        d.run(() -> {
            rich(TeamColor.RED, 300);
            k1.command("kule atolye al clip");
        });
        int clips = d.get(() -> count(k1, ModItems.CLIP.get()));
        d.check("atölyeden uzakta alışveriş olmaz", () -> clips == m().rules().clipsStart);
        d.run(() -> k1.at(shop.getX() + 1, shop.getY(), shop.getZ()));
        int before = d.get(() -> points(TeamColor.RED));
        d.run(() -> {
            k1.command("kule atolye al clip");
            k1.command("kule atolye yol attack");
            k1.command("kule atolye al clip");
            k1.command("kule atolye al cannon");
            k1.command("kule atolye al cannon");
            k1.command("kule atolye al shell");
            k1.command("kule atolye al grapple");
        });
        d.check("fiyatlar, yol indirimi ve bir kezlik mallar", () -> before - points(TeamColor.RED) == 3 + 25 + 2 + 60 + 10 + 40 && count(k1, ModItems.CLIP.get()) == clips + 2
                && count(k1, ModBlocks.CANNON.get().asItem()) == 1 && count(k1, ModItems.GRAPPLE.get()) == 1);
        d.run(() -> {
            rich(TeamColor.RED, 400);
            for (Good good : Good.values()) {
                if (good.shelf() != Good.Shelf.BIG && good != Good.FAKE_CRATE) {
                    k1.command("kule atolye al " + good.key());
                }
            }
        });
        d.note("mallar: kit " + d.get(() -> count(k1, ModItems.REPAIR_KIT.get()) + ", siper " + count(k1, ModItems.COVER.get()) + ", klon " + count(k1, ModItems.CLONE.get()) + ", büyük TNT "
                + count(k1, ModBlocks.BIG_TNT.get().asItem()) + ", yavaş ok " + count(k1, Items.TIPPED_ARROW) + ", yedek " + m().team(TeamColor.RED).spares() + ", kaldırma " + st(k1).quickRevives()
                + ", puan " + points(TeamColor.RED)));
        d.check("bütün mallar verilir", () -> count(k1, ModItems.REPAIR_KIT.get()) >= 1 && count(k1, ModItems.COVER.get()) >= 1 && count(k1, ModItems.CLONE.get()) >= 1
                && count(k1, ModBlocks.BIG_TNT.get().asItem()) == 1 && count(k1, Items.TIPPED_ARROW) == 8 && m().team(TeamColor.RED).spares() == 1 && st(k1).quickRevives() == 1);
        d.check("zırh plakası adında yazdığı gibi iki tane gelir", () -> count(k1, ModItems.ARMOR_PLATE.get()) == 2);
        d.check("rakiplerin yeri kısa süre görünür", () -> game().guns().marked(TeamColor.RED, Bot.id(m1.name)));
        d.run(() -> {
            at(k1, 22, 1, 16);
            k1.places(ModBlocks.TRAP_CORE.get().asItem(), p(22, 1, 18));
        });
        d.check("atölye çekirdeği savaşta konur ve ayarlanır", () -> {
            k1.command("kule tuzak ac " + (ox + sx(22)) + " " + (G + 1) + " 18");
            k1.command("kule tuzak tak tetik proximity");
            return a().getBlockEntity(p(22, 1, 18)) instanceof TrapCoreBlockEntity core && core.node.trigger == Part.PROXIMITY;
        });
        d.check("ikinci çekirdek konmaz", () -> !k1.places(ModBlocks.TRAP_CORE.get().asItem(), p(22, 1, 22)));
        home();
    }

    private void crate() throws Exception {
        int points = d.get(() -> points(TeamColor.BLUE));
        Crate crate = d.get(() -> {
            m().rules().crateOpen = 20;
            return game().war().supplies().call(m(), null, 5);
        });
        d.ticks(8);
        BlockPos pos = d.get(() -> new BlockPos(crate.x, crate.y, crate.z));
        d.check("ikmal sandığı şeride iner", () -> a().getBlockState(pos).is(ModBlocks.CRATE.get()) && m().zoneAt(pos.getX(), pos.getY(), pos.getZ()).type() == com.cayadev.kulesavasi.core.ZoneType.STRIP);
        d.run(() -> m1.at(pos.getX() + 1, pos.getY(), pos.getZ()));
        for (int i = 0; i < 6 && d.get(() -> !m().crates().isEmpty()); i++) {
            d.run(() -> m1.use(pos, Direction.UP));
            d.ticks(5);
        }
        d.check("yanında basılı tutan açar, takımı puan alır", () -> a().getBlockState(pos).isAir() && points(TeamColor.BLUE) >= points + 10 && m().crates().isEmpty());
        Crate fake = d.get(() -> game().war().supplies().call(m(), TeamColor.RED, 5));
        d.ticks(8);
        BlockPos fakePos = d.get(() -> new BlockPos(fake.x, fake.y, fake.z));
        d.run(() -> m1.at(fake.x + 1, fake.y, fake.z));
        int now = d.get(() -> points(TeamColor.BLUE));
        for (int i = 0; i < 6 && d.get(() -> !m().crates().isEmpty()); i++) {
            d.run(() -> m1.use(fakePos, Direction.UP));
            d.ticks(5);
        }
        d.check("sahte sandık puan vermez, açanı işaretler", () -> m().crates().isEmpty() && points(TeamColor.BLUE) <= now + 1 && game().guns().marked(TeamColor.RED, Bot.id(m1.name)));
        home();
    }

    private void repair() throws Exception {
        d.run(() -> {
            for (int z = 29; z <= 33; z++) {
                for (int y = 1; y <= 5; y++) {
                    put(p(20, y, z), Blocks.AIR);
                }
            }
            put(p(20, 3, 31), Blocks.STONE_BRICKS);
            m().rules().repairTime = 40;
            at(k1, 23, 1, 31);
            at(k2, 20, 1, 30);
            hand(k1, new ItemStack(ModItems.REPAIR_KIT.get(), 2));
            k1.use(p(20, 3, 31), Direction.EAST);
        });
        d.waitFor("onarım biter", 400, () -> !game().war().repairs().working(TeamColor.RED));
        d.check("onarım kiti duvarı savaş başındaki hâline örer", () -> a().getBlockState(p(20, 5, 29)).is(Blocks.STONE_BRICKS) && a().getBlockState(p(20, 1, 33)).is(Blocks.STONE_BRICKS));
        d.check("oyuncunun olduğu yer örülmez", () -> a().getBlockState(p(20, 1, 30)).isAir() && a().getBlockState(p(20, 2, 30)).isAir());
        d.run(() -> {
            at(k2, 27, 1, 20);
            put(p(20, 4, 32), Blocks.AIR);
            k1.use(p(20, 3, 31), Direction.EAST);
            k1.player.setHealth(10);
        });
        d.ticks(5);
        d.run(() -> k1.player.setHealth(9));
        d.ticks(60);
        d.check("hasar alınca onarım durur", () -> !game().war().repairs().working(TeamColor.RED) && a().getBlockState(p(20, 1, 30)).isAir());
        home();
    }

    private void cover() throws Exception {
        d.run(() -> {
            at(k1, 0, 1, 25);
            k1.player.setYRot(-90);
            hand(k1, new ItemStack(ModItems.COVER.get(), 3));
            k1.use(p(2, 0, 25), Direction.UP);
        });
        d.check("siper 3 geniş 2 yüksek kurulur", () -> a().getBlockState(p(2, 1, 24)).is(ModBlocks.COVER.get()) && a().getBlockState(p(2, 2, 26)).is(ModBlocks.COVER.get())
                && k1.player.getMainHandItem().getCount() == 2);
        d.run(() -> {
            k1.use(p(2, 2, 25), Direction.UP);
            at(k1, 20, 1, 25);
            k1.use(p(22, 0, 25), Direction.UP);
        });
        d.check("üst üste ve kendi alanına konmaz", () -> a().getBlockState(p(2, 3, 25)).isAir() && a().getBlockState(p(22, 1, 25)).isAir() && k1.player.getMainHandItem().getCount() == 2);
        d.run(() -> Context.asSystem(() -> a().explode(null, ox + 3.5, G + 1.5, 24.5, 1.5F, net.minecraft.world.level.Level.ExplosionInteraction.TNT)));
        d.check("tek patlamada bütün siper kırılır", () -> BlockPos.betweenClosedStream(p(2, 1, 24), p(2, 2, 26)).allMatch(pos -> a().getBlockState(pos).isAir()));
        home();
    }

    private void cannon() throws Exception {
        d.run(() -> {
            at(k1, 21, 1, 30);
            k1.places(ModBlocks.CANNON.get().asItem(), p(19, 1, 30));
            hand(k1, new ItemStack(Items.TNT, 4));
            k1.use(p(19, 1, 30), Direction.UP);
        });
        d.check("top kendi alanına kurulur ve dolar", () -> a().getBlockState(p(19, 1, 30)).is(ModBlocks.CANNON.get()) && k1.player.getMainHandItem().getCount() == 3);
        d.ticks(405);
        d.run(() -> {
            hand(k1, ItemStack.EMPTY);
            k1.use(p(19, 1, 30), Direction.UP);
        });
        d.check("dolduran ateşleyemez", () -> a().getEntitiesOfClass(PrimedTnt.class, new AABB(p(19, 1, 30)).inflate(20)).isEmpty());
        d.run(() -> {
            at(k2, 21, 1, 30);
            hand(k2, ItemStack.EMPTY);
            k2.player.setYRot(90);
            k2.player.setXRot(-12);
            k2.use(p(19, 1, 30), Direction.UP);
        });
        d.check("arkadaşı baktığı yöne atar", () -> a().getEntitiesOfClass(PrimedTnt.class, new AABB(p(19, 1, 30)).inflate(20)).stream().anyMatch(tnt -> tnt.getDeltaMovement().x < -3));
        d.ticks(80);
        d.check("mermi çarpınca patlar", () -> a().getEntitiesOfClass(PrimedTnt.class, new AABB(p(0, 1, 30)).inflate(200)).isEmpty());
        home();
    }

    private void grapple() throws Exception {
        d.run(() -> {
            at(k1, 26, 1, 38);
            hand(k1, new ItemStack(ModItems.GRAPPLE.get()));
            k1.player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(p(30, 7, 38)));
            k1.player.getMainHandItem().getItem().use(a(), k1.player, InteractionHand.MAIN_HAND);
        });
        d.check("kanca tutunur, tırmanan vurulamaz", () -> {
            boolean climbing = game().war().grapples().climbing(Bot.id(k1.name));
            float before = k1.player.getHealth();
            k1.vulnerable();
            k1.player.hurtServer(a(), a().damageSources().playerAttack(m1.player), 5);
            return climbing && k1.player.getHealth() == before && k1.player.getMainHandItem().getDamageValue() == 1;
        });
        d.run(() -> {
            at(m1, 28, 1, 38);
            m1.hold(Items.DIAMOND_SWORD);
            m1.player.swing(InteractionHand.MAIN_HAND, m1.player.getMainHandItem().getAttackAnimation(), false);
        });
        d.ticks(2);
        d.check("ipi kılıç keser", () -> !game().war().grapples().climbing(Bot.id(k1.name)));
        d.run(() -> {
            at(k1, 46, 1, 25);
            k1.player.setYRot(-90);
            k1.player.setXRot(0);
            k1.player.getMainHandItem().getItem().use(a(), k1.player, InteractionHand.MAIN_HAND);
        });
        d.check("dış duvara tutunmaz", () -> !game().war().grapples().climbing(Bot.id(k1.name)));
        home();
    }

    private void watch() throws Exception {
        d.run(() -> {
            m().rules().watchHold = 20;
            m().rules().watchShow = 100;
            Vec3 point = Supplies.watchPoint(m());
            m2.player.setPos(point);
        });
        d.ticks(25);
        d.check("gözetleme noktası tutulur, rakipler görünür", () -> m().watchOwner() == TeamColor.BLUE && game().guns().marked(TeamColor.BLUE, Bot.id(k1.name)));
        d.run(() -> m().rules().watchHold = 100000);
        home();
    }

    /** Hedef Karakolu: savaş boyunca hasar verilmiş olsa da açıktır, gerçek süresiyle (30 saniye) alınır. */
    private void outpost() throws Exception {
        double[] centre = d.get(() -> m().layout().objectiveExactCenter());
        com.cayadev.kulesavasi.core.Box wing = d.get(() -> m().layout().objectiveWing());
        BlockPos edge = new BlockPos(wing.centerX(), G + 6, wing.centerZ() + 4);
        BlockPos floor = new BlockPos(wing.centerX(), G, wing.centerZ());
        d.check("karakol savaşta açık ve sahipsiz", () -> m().idleOpen() && m().objectiveOwner() == null && m().rules().idleHold == 600
                && a().getBlockState(edge).is(Blocks.DEEPSLATE_TILES) && a().getBlockState(floor).is(Blocks.CHISELED_DEEPSLATE));
        d.run(() -> {
            m2.player.setPos(centre[0], centre[1], centre[2]);
            k2.player.setPos(centre[0] + 1, centre[1], centre[2]);
        });
        d.ticks(10);
        d.check("iki takım içerideyken durur", () -> m().idleContested() && m().idleTicks() <= 1);
        d.run(() -> at(k2, 27, 1, 20));
        d.ticks(400);
        d.check("tek takım ilerletir, süre dolmadan alamaz", () -> m().idleHolder() == TeamColor.BLUE && m().objectiveOwner() == null && m().idleTicks() > 300);
        int before = d.get(() -> points(TeamColor.BLUE));
        d.waitFor("karakol alınır", 260, () -> m().objectiveOwner() == TeamColor.BLUE);
        d.check("puan gelir, çatı ve zemin takım rengine boyanır", () -> points(TeamColor.BLUE) >= before + 15
                && a().getBlockState(edge).is(Blocks.CONCRETE.blue()) && a().getBlockState(floor).is(Blocks.CONCRETE.blue()));
        home();
    }

    private void clones() throws Exception {
        d.run(() -> {
            at(k1, -10, 1, 10);
            k2.heard.clear();
            m2.heard.clear();
            at(m2, -14, 1, 4);
            k1.player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atBottomCenterOf(p(-21, 1, 11)));
            game().clones().spawn(k1.player, new ItemStack(ModItems.CLONE.get()), Vec3.atBottomCenterOf(p(-21, 1, 11)));
        });
        d.check("klon çıkar", () -> clones(k1).size() == 1);
        d.ticks(10);
        d.check("rakibe oyuncu türüyle gider, listeye girmez", () -> {
            int id = clone(k1).getId();
            boolean player = m2.heard.stream().anyMatch(packet -> packet instanceof ClientboundAddEntityPacket add && add.getId() == id && add.getType() == EntityTypes.PLAYER);
            boolean hidden = m2.heard.stream().noneMatch(packet -> packet instanceof ClientboundPlayerInfoUpdatePacket info && info.actions().contains(ClientboundPlayerInfoUpdatePacket.Action.UPDATE_LISTED)
                    && info.entries().stream().anyMatch(entry -> entry.profileId().equals(clone(k1).getUUID())));
            return player && hidden;
        });
        d.run(() -> game().clones().spawn(k1.player, new ItemStack(ModItems.CLONE.get()), k1.player.position()));
        d.check("ikinci klon için beklenir", () -> clones(k1).size() == 1 && st(k1).cloneWait() > 2000);
        TrapCoreBlockEntity core = d.get(() -> (TrapCoreBlockEntity) a().getBlockEntity(p(-20, 0, 10)));
        d.waitFor("klon tuzağa varır", 300, () -> clones(k1).isEmpty() || clone(k1).getHealth() < 20);
        d.check("klon tuzağı tetikler, dolum eksilmez", () -> core.node.charges == 3);
        d.waitFor("klon haritalar", 200, () -> game().clones().map().cells(TeamColor.RED) > 60);
        d.waitFor("klon harita hücreleri", 120, () -> game().clones().map().at(TeamColor.RED, 0, ox + sx(-22), 14) == ScoutMap.CHEST
                && game().clones().map().at(TeamColor.RED, 0, ox + sx(-24), 9) == ScoutMap.WALL);
        d.check("harita duvarı, sandığı gösterir, tuzağı sıradan zemin gibi", () -> game().clones().map().at(TeamColor.RED, 0, ox + sx(-22), 14) == ScoutMap.CHEST
                && game().clones().map().at(TeamColor.RED, 0, ox + sx(-24), 9) == ScoutMap.WALL && game().clones().map().at(TeamColor.RED, 0, ox + sx(-20), 10) <= ScoutMap.PATH
                && game().clones().map().cells(TeamColor.BLUE) == 0);
        int kills = d.get(() -> st(m2).stat(Stat.KILLS));
        int lives = d.get(() -> m().team(TeamColor.RED).lives());
        int points = d.get(() -> points(TeamColor.BLUE));
        d.run(() -> {
            CloneEntity clone = clone(k1);
            clone.setHealth(20);
            m1.player.hurtServer(a(), a().damageSources().mobAttack(clone), 0);
            StringBuilder text = new StringBuilder("klona vuruş: vuran " + st(m2).status() + ", ");
            for (int i = 0; i < 3; i++) {
                clone.damageCooldownTime = 0;
                text.append(clone.hurtServer(a(), a().damageSources().playerAttack(m2.player), 7)).append(' ').append(clone.getHealth()).append(", ");
            }
            KuleSavasi.LOGGER.info("DENEME ölçüm: {}klon {}, hak {} -> {}, öldürme {} -> {}, puan {} -> {}", text, clones(k1).size(), lives, m().team(TeamColor.RED).lives(),
                    kills, st(m2).stat(Stat.KILLS), points, points(TeamColor.BLUE));
        });
        d.check("üç kılıç vuruşuyla ölür; hak, puan ve öldürme yazılmaz", () -> clones(k1).isEmpty() && st(k1).alive() && m().team(TeamColor.RED).lives() == lives
                && st(m2).stat(Stat.KILLS) == kills && points(TeamColor.BLUE) <= points + 1);
        home();
    }

    private void control() throws Exception {
        d.run(() -> {
            game().clones().removeAll(Bot.id(k1.name));
            st(k1).cloned(0);
            at(k1, 0, 1, 20);
            at(k2, 6, 1, 6);
            at(m1, -6, 1, 6);
            game().clones().spawn(k1.player, new ItemStack(ModItems.CLONE.get()), k1.player.position());
        });
        d.ticks(3);
        d.check("klon yönetilir", () -> game().clones().order(k1.player, 1, "kontrol") && game().clones().controlling(Bot.id(k1.name)));
        Vec3 from = d.get(() -> clone(k1).position());
        for (int i = 0; i < 20; i++) {
            d.run(() -> game().clones().steer(k1.player, new SteerPayload(1, 0, 180, 0, false, false, false, false, false, false)));
            d.ticks(1);
        }
        d.check("tuşla yürür, beden yerinde kalır", () -> from.z - clone(k1).position().z > 2.5 && from.z - clone(k1).position().z < 6 && k1.player.position().distanceTo(from) < 1);
        d.run(() -> {
            k1.vulnerable();
            k1.player.hurtServer(a(), a().damageSources().playerAttack(m1.player), 2);
        });
        d.check("bedene vurulunca oyuncu döner, klon yok olur", () -> !game().clones().controlling(Bot.id(k1.name)) && clones(k1).isEmpty() && k1.player.getHealth() < 20);
        d.run(() -> {
            st(k1).cloned(0);
            game().clones().spawn(k1.player, new ItemStack(ModItems.CLONE.get()), k1.player.position());
            m().rules().cloneAuto = 30;
            st(k1).cloned(0);
            game().clones().spawn(k1.player, new ItemStack(ModItems.CLONE.get()), k1.player.position());
            st(k1).cloned(0);
            game().clones().spawn(k1.player, new ItemStack(ModItems.CLONE.get()), k1.player.position());
        });
        d.check("kişi başı en çok iki klon", () -> clones(k1).size() == 2);
        d.ticks(35);
        d.check("süresi dolan klon yok olur", () -> clones(k1).size() == 1);
        // Mermi oyuncuyu öldüremez ama klonu bitirir.
        d.run(() -> {
            at(k1, 25, 1, 20);
            ready(m1);
        });
        for (int i = 0; i < 160 && d.get(() -> !clones(k1).isEmpty()); i++) {
            d.run(() -> {
                m1.player.lookAt(EntityAnchorArgument.Anchor.EYES, clone(k1).getBoundingBox().getCenter());
                game().guns().shoot(m1.player);
            });
            d.ticks(1);
        }
        d.check("kalkan kıracak kadar mermi klonu bitirir, ödül vermez", () -> clones(k1).isEmpty() && st(m1).stat(Stat.SHIELDS) == 0);
        home();
    }

    private static void ready(Bot bot) {
        hand(bot, Guns.loaded(com.cayadev.kulesavasi.core.gun.Gun.RIFLE));
    }

    private void truce() throws Exception {
        d.run(() -> {
            at(m1, 25, 1, 22);
            hand(k1, ItemStack.EMPTY);
            PrimedTnt tnt = new PrimedTnt(a(), ox + sx(30), G + 1, 8, m1.player);
            a().addFreshEntity(tnt);
            m1.command("kule ateskes");
        });
        d.check("ateşkes oylaması açılır", () -> m().votes().size() == 1);
        d.run(() -> k1.command("kule oy evet"));
        d.ticks(8);
        d.check("ateşkes başlar, karşı alandaki üssüne döner, TNT söner", () -> m().allAtPeace() && m1.player.getX() < ox - 8
                && a().getEntitiesOfClass(PrimedTnt.class, new AABB(p(30, 1, 8)).inflate(4)).isEmpty());
        d.check("ateşkeste hasar ve karşı alanda blok kırma yok", () -> {
            at(k1, 0, 1, 20);
            at(m1, 1, 1, 20);
            k1.vulnerable();
            k1.player.hurtServer(a(), a().damageSources().playerAttack(m1.player), 5);
            return k1.player.getHealth() == 20 && !com.cayadev.kulesavasi.rules.WorldGuard.check(a(), p(20, 3, 31), com.cayadev.kulesavasi.rules.WorldGuard.actorOf(m1.player),
                    com.cayadev.kulesavasi.core.ActionType.BREAK).allowed();
        });
        d.run(() -> k1.command("kule ateskes bitir"));
        d.check("bitirmek 30 saniye önceden duyurulur", () -> m().truceOf(TeamColor.RED).left() <= 600);
        d.waitFor("ateşkes biter", 620, () -> m().truces().isEmpty());
        d.check("sonra yeniden savaşılır", () -> m().damageAllowed(Bot.id(k1.name), Bot.id(m1.name)));
        home();
    }

    /** Ayardan açılınca çıkan oyuncunun bedeni kalır. */
    private void body() throws Exception {
        d.run(() -> {
            m().rules().leaveBody = 100;
            at(m2, 0, 1, 12);
        });
        d.ticks(2);
        d.run(m2::leave);
        d.ticks(3);
        d.check("çıkanın bedeni kalır", () -> game().clones().all().stream().anyMatch(clone -> clone.entity().isBody()));
        d.run(m2::join);
        d.ticks(5);
        d.check("dönünce beden kalkar", () -> game().clones().all().isEmpty() && st(m2).alive());
        d.run(() -> m().rules().leaveBody = 0);
    }
}
