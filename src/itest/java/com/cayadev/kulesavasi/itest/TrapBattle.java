package com.cayadev.kulesavasi.itest;

import com.cayadev.kulesavasi.block.ModBlocks;
import com.cayadev.kulesavasi.core.Blast;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.PostKind;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.trap.Part;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.game.Posts;
import com.cayadev.kulesavasi.rules.Context;
import com.cayadev.kulesavasi.trap.TrapCoreBlock;
import com.cayadev.kulesavasi.trap.TrapCoreBlockEntity;
import com.cayadev.kulesavasi.trap.TrapPages;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Plandaki sekiz örnek tuzak, denge kuralları, deneme kipi, jeneratör ve yeni patlayıcılar. */
final class TrapBattle {
    private static final int G = 40;
    private final Driver d;
    private final Bot k1;
    private final Bot k2;
    private final Bot m1;
    private final Bot m2;
    private int ox;

    TrapBattle(Driver d, Bot k1, Bot k2, Bot m1, Bot m2) {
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

    private static PlayerState st(Bot bot) {
        return m().player(Bot.id(bot.name));
    }

    private static int sx(int x) {
        return x >= 16 ? x + 16 : x <= -17 ? x - 16 : x;
    }

    private BlockPos p(int x, int y, int z) {
        return new BlockPos(ox + sx(x), G + y, z);
    }

    private static void put(BlockPos pos, BlockState state) {
        Context.asSystem(() -> a().setBlockAndUpdate(pos, state));
    }

    private static void put(BlockPos pos, Block block) {
        put(pos, block.defaultBlockState());
    }

    private void at(Bot bot, int x, int y, int z) {
        bot.at(ox + sx(x), G + y, z);
    }

    private static TrapCoreBlockEntity core(BlockPos pos) {
        return (TrapCoreBlockEntity) a().getBlockEntity(pos);
    }

    /** Parçalar sırayla: Part, sonra istenirse sayısı. */
    private TrapCoreBlockEntity core(BlockPos pos, Object... parts) {
        put(pos, ModBlocks.TRAP_CORE.get());
        TrapCoreBlockEntity core = core(pos);
        core.owner = Bot.id(k1.name);
        core.ownerName = k1.name;
        int effects = 0;
        int links = 0;
        for (int i = 0; i < parts.length; i++) {
            Part part = (Part) parts[i];
            int value = i + 1 < parts.length && parts[i + 1] instanceof Integer number ? number : part.start();
            String slot = part.kind() == Part.Kind.TRIGGER ? "tetik" : part.kind() == Part.Kind.COVER ? "kaplama"
                    : part.kind() == Part.Kind.LINK ? "bag" + ++links : "etki" + ++effects;
            TrapPages.set(core, slot, part, value);
            if (i + 1 < parts.length && parts[i + 1] instanceof Integer) {
                i++;
            }
        }
        return core;
    }

    private static void wire(TrapCoreBlockEntity from, TrapCoreBlockEntity to) {
        from.node.wires.add(to.getBlockPos().asLong());
    }

    void run() throws Exception {
        d.console("kule arena kur 2 kucuk");
        d.waitFor("tuzak arenası", 2400, () -> m() != null && m().arenaReady());
        d.console("kule basla");
        d.ticks(3);
        ox = d.get(() -> m().originX());
        trial();
        d.run(this::build);
        for (Bot bot : List.of(k1, k2, m1, m2)) {
            d.run(() -> bot.command("kule hazir"));
        }
        d.waitFor("tuzaklı savaş", 700, () -> m().phase() == Phase.BATTLE);
        d.run(() -> {
            m().rules().trapRecharge = 20;
            m().rules().generatorFix = 20;
            m().rules().downed = false;
            m().rules().dogTags = false;
        });
        d.waitFor("korumalar", 400, () -> List.of(k1, k2, m1, m2).stream().allMatch(bot -> st(bot).protection() == 0));
        hidden();
        examples();
        balance();
        generator();
        blasts();
        many();
        d.console("kule bitir");
        d.waitFor("bitti", 100, () -> m().phase() == Phase.ENDED);
        d.console("kule yeniraunt");
        d.waitFor("tamir", 1200, () -> m().phase() == Phase.BUILD && !m().wallDown());
        d.run(() -> {
            put(p(20, 1, 10), Blocks.AIR);
            k1.command("kule tuzak yenile");
        });
        d.check("tamirde tek düğmeyle bütün tuzaklar geri gelir", () -> a().getBlockEntity(p(20, 1, 10)) instanceof TrapCoreBlockEntity core && core.node.trigger == Part.CHEST_OPEN
                && core.node.charges == 3 && core.node.wires.size() == 1);
        d.console("kule bitir");
        d.console("kule kapat");
    }

    /** Deneme bitince alan birebir eski hâline döner. */
    private void trial() throws Exception {
        Map<BlockPos, BlockState> before = new HashMap<>();
        d.run(() -> {
            for (BlockPos pos : BlockPos.betweenClosed(p(28, 0, 8), p(36, 5, 16))) {
                put(pos.immutable(), pos.getY() == G + 1 ? Blocks.STONE_BRICKS : pos.getY() == G ? Blocks.DIRT : Blocks.AIR);
            }
            put(p(30, 2, 10), Blocks.CHEST);
            ((net.minecraft.world.level.block.entity.ChestBlockEntity) a().getBlockEntity(p(30, 2, 10))).setItem(3, new ItemStack(net.minecraft.world.item.Items.DIAMOND, 5));
            TrapCoreBlockEntity core = core(p(32, 1, 12), Part.PROXIMITY, Part.PITFALL, 1, Part.LAVA, 3, Part.CHARGE);
            core.charge = "minecraft:tnt";
            core.chargeCount = 2;
            core.point = p(32, 2, 13);
            for (BlockPos pos : BlockPos.betweenClosed(p(20, -6, 1), p(42, 12, 24))) {
                before.put(pos.immutable(), a().getBlockState(pos));
            }
            k1.at(ox + sx(32), G + 2, 12);
            k1.command("kule tuzak ac " + (ox + sx(32)) + " " + (G + 1) + " 12");
            k1.command("kule tuzak dene");
        });
        d.check("deneme başlar, kukla konur", () -> GameService.get().traps().trial().running()
                && !a().getEntitiesOfClass(net.minecraft.world.entity.decoration.Mannequin.class, new AABB(p(32, 2, 12)).inflate(3)).isEmpty());
        d.ticks(12);
        d.check("denemede etkiler gerçekten çalışır", () -> a().getBlockState(p(31, 1, 12)).isAir());
        d.waitFor("deneme biter", 1200, () -> !GameService.get().traps().trial().running());
        d.ticks(5);
        d.check("denemeden sonra alan birebir aynı", () -> before.entrySet().stream().allMatch(entry -> a().getBlockState(entry.getKey()) == entry.getValue())
                && a().getBlockEntity(p(30, 2, 10)) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest && chest.getItem(3).getCount() == 5
                && core(p(32, 1, 12)).chargeCount == 2
                && a().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new AABB(p(32, 2, 12)).inflate(12), entity -> !(entity instanceof net.minecraft.world.entity.player.Player)).isEmpty());
        d.run(() -> put(p(32, 1, 12), Blocks.STONE_BRICKS));
    }

    private void build() {
        // 1. Yem sandığı: z 10 çevresi, açıklık (24, 1..2, 10)
        put(p(18, 1, 10), Blocks.CHEST);
        for (int z = 8; z <= 12; z++) {
            for (int y = 1; y <= 3; y++) {
                put(p(24, y, z), z == 10 && y < 3 ? Blocks.AIR : Blocks.STONE_BRICKS);
            }
        }
        TrapCoreBlockEntity bait = core(p(20, 1, 10), Part.CHEST_OPEN, Part.WALL_CLOSE, 3);
        bait.target = p(18, 1, 10);
        bait.point = p(24, 1, 10);
        bait.look = Blocks.OBSIDIAN.defaultBlockState();
        TrapCoreBlockEntity fog = core(p(20, 1, 12), Part.DELAY, 2, Part.FOG, 2, Part.ARROWS, 3);
        fog.point = p(18, 2, 12);
        wire(bait, fog);
        // 2. İkinci kişi: (30, 3, 20) çevresinde yüksek zemin
        for (int x = 27; x <= 33; x++) {
            for (int z = 17; z <= 23; z++) {
                put(p(x, 3, z), Blocks.OAK_PLANKS);
            }
        }
        core(p(30, 3, 20), Part.SECOND, Part.PITFALL, 1);
        // 3. Sessiz koridor
        core(p(30, 0, 30), Part.SPRINT, 3, Part.SNARE, 1, Part.MARK, 2);
        // 4. Fırlatma kuyusu
        TrapCoreBlockEntity laser = core(p(18, 1, 30), Part.LASER, Part.LAUNCH);
        laser.target = p(18, 1, 34);
        TrapCoreBlockEntity web = core(p(18, 5, 32), Part.WEB, 1);
        wire(laser, web);
        // 5. Kaygan yol
        core(p(38, 0, 30), Part.PROXIMITY, 2, Part.ICE, 2, Part.REDSTONE_OUT, 3);
        put(p(38, -1, 30), Blocks.REDSTONE_LAMP);
        // 6. Kaçış tuzağı
        put(p(30, 1, 40), Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST));
        put(p(30, 2, 40), Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST).setValue(DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
        TrapCoreBlockEntity escape = core(p(34, 0, 40), Part.RETURNING, Part.ONE_WAY, 3, Part.CEILING, 2);
        escape.target = p(30, 1, 40);
        escape.point = p(34, 4, 40);
        // 7. Hayalet
        TrapCoreBlockEntity ghost = core(p(20, 2, 45), Part.LOOK, Part.GHOST, 2);
        ghost.point = p(22, 1, 47);
        TrapCoreBlockEntity lava = core(p(18, 0, 47), Part.SWING, Part.LAVA, 3);
        lava.point = p(16, 1, 48);
        wire(ghost, lava);
        // 8. Kumar odası
        TrapCoreBlockEntity gamble = core(p(38, 0, 45), Part.PRESSURE, Part.RANDOM);
        List<Part> prizes = List.of(Part.SHOCK, Part.FREEZE, Part.DARKNESS, Part.LEVITATE);
        for (int i = 0; i < 4; i++) {
            wire(gamble, core(p(36 + i, -1, 47), prizes.get(i)));
        }
        // Denge ve kaplama
        core(p(24, 0, 25), Part.PROXIMITY, 2, Part.SPIKES, 2);
        core(p(24, 1, 36), Part.FALSE_WALL);
        Context.asSystem(() -> k1.command("kule tuzak ac " + (ox + sx(24)) + " " + (G + 1) + " 36"));
        k1.command("kule tuzak tak kaplama false_wall");
        // Yük: mavinin alanında 256 çekirdek
        for (int i = 0; i < 256; i++) {
            core(p(-12 - i % 16, 0, 2 + i / 16), Part.PROXIMITY, 1, Part.SHAKE);
        }
    }

    private void hidden() throws Exception {
        d.run(() -> {
            at(m1, 15, 1, 40);
            at(k1, 25, 1, 36);
        });
        d.waitFor("çekirdekli parça gelir", 200, () -> m1.sees(ox + sx(20), G + 1, 10) != null && k1.sees(ox + sx(20), G + 1, 10) != null);
        d.check("rakip çekirdeği kaplaması olarak görür, takımı gerçeğini", () -> m1.sees(ox + sx(20), G + 1, 10).is(Blocks.OBSIDIAN) && k1.sees(ox + sx(20), G + 1, 10).is(ModBlocks.TRAP_CORE.get()));
        d.check("rakibe giden hiçbir parçada kırmızının çekirdeği yok", () -> {
            for (var entry : m1.view.entrySet()) {
                var pos = entry.getValue().getPos();
                for (int i = 0; i < 256; i++) {
                    int x = pos.getMinBlockX() + (i & 15);
                    for (int y = G - 3; x > ox && y < G + 8; y++) {
                        BlockState state = m1.sees(x, y, pos.getMinBlockZ() + (i >> 4));
                        if (state != null && (state.is(ModBlocks.TRAP_CORE.get()) || state.is(ModBlocks.TRAP_TOP.get()))) {
                            return false;
                        }
                    }
                }
            }
            return true;
        });
        d.note("sahte duvar: rakip " + m1.sees(ox + sx(24), G + 1, 36) + ", sunucu " + d.get(() -> a().getBlockState(p(24, 1, 36)) + " " + core(p(24, 1, 36)).cover));
        d.check("sahte duvar rakipte geçilebilir ikiz, sunucuda boşluk", () -> m1.sees(ox + sx(24), G + 1, 36).is(ModBlocks.FALSE_BLOCK.get())
                && a().getBlockState(p(24, 1, 36)).getCollisionShape(a(), p(24, 1, 36)).isEmpty());
    }

    private void examples() throws Exception {
        d.run(() -> {
            at(m1, 17, 1, 11);
            m1.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
        d.ticks(2);
        d.run(() -> m1.use(p(18, 1, 10), Direction.UP));
        d.ticks(4);
        d.check("1. yem sandığı: açılınca açıklık kapanır", () -> a().getBlockState(p(24, 1, 10)).is(Blocks.OBSIDIAN) && a().getBlockState(p(24, 2, 10)).is(Blocks.OBSIDIAN));
        d.ticks(30);
        d.check("1. yem sandığı: bir saniye sonra sis ve ok", () -> m1.player.hasEffect(MobEffects.BLINDNESS));
        d.ticks(50);
        d.check("1. yem sandığı: duvar kendiliğinden açılır", () -> a().getBlockState(p(24, 1, 10)).isAir());

        d.run(() -> {
            m1.player.closeContainer();
            at(m1, 29, 4, 20);
        });
        d.ticks(5);
        d.check("2. ikinci kişi: birinci geçer", () -> a().getBlockState(p(29, 3, 20)).is(Blocks.OAK_PLANKS));
        d.run(() -> {
            at(m1, 40, 1, 20);
            at(m2, 29, 4, 20);
        });
        d.ticks(5);
        d.check("2. ikinci kişi: ikincide zemin çöker", () -> a().getBlockState(p(29, 3, 20)).isAir());
        d.run(() -> at(m2, 41, 1, 20));
        d.ticks(30);
        d.note("zemin: " + d.get(() -> a().getBlockState(p(29, 3, 20)) + ", çekirdek " + a().getBlockState(p(30, 3, 20)) + ", dolum " + core(p(30, 3, 20)).node.charges
                + ", komşu " + a().getBlockState(p(31, 3, 21)) + ", m2 " + m2.player.position() + " m1 " + m1.player.position()));
        d.check("2. ikinci kişi: zemin geri gelir", () -> a().getBlockState(p(29, 3, 20)).is(Blocks.OAK_PLANKS));

        d.run(() -> at(m1, 30, 1, 30));
        d.ticks(5);
        d.check("3. sessiz koridor: koşmayan geçer", () -> m1.player.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.05);
        d.run(() -> m1.player.setSprinting(true));
        d.ticks(4);
        d.check("3. sessiz koridor: koşan tutulur ve işaretlenir", () -> m1.player.getAttributeValue(Attributes.MOVEMENT_SPEED) < 0.01
                && GameService.get().traps().effects().marks(m(), TeamColor.RED).size() == 1 && GameService.get().traps().effects().marks(m(), TeamColor.BLUE).isEmpty());
        d.run(() -> m1.player.setSprinting(false));

        d.run(() -> at(m2, 18, 1, 32));
        d.ticks(4);
        d.check("4. fırlatma kuyusu: tel kesilince fırlar, tavandaki ağ tutar", () -> core(p(18, 1, 30)).node.charges == 2 && core(p(18, 5, 32)).node.charges == 2
                && m2.player.getAttributeValue(Attributes.MOVEMENT_SPEED) < 0.03);

        d.run(() -> at(m1, 38, 1, 31));
        d.ticks(5);
        d.check("5. kaygan yol: zemin buz olur, redstone güç verir", () -> a().getBlockState(p(37, 0, 31)).is(Blocks.BLUE_ICE)
                && a().getBlockState(p(38, -1, 30)).getValue(RedstoneLampBlock.LIT));
        d.ticks(70);
        d.check("5. kaygan yol: ikisi de eski hâline döner", () -> !a().getBlockState(p(37, 0, 31)).is(Blocks.BLUE_ICE) && !a().getBlockState(p(38, 0, 30)).getValue(TrapCoreBlock.POWERED));

        d.run(() -> at(m2, 32, 1, 40));
        d.ticks(4);
        d.run(() -> at(m2, 39, 1, 40));
        d.ticks(4);
        d.check("6. kaçış: ilk geçişte sessiz", () -> core(p(34, 0, 40)).node.charges == 3);
        float health = d.get(() -> m2.player.getHealth());
        d.run(() -> at(m2, 35, 1, 40));
        d.ticks(60);
        d.check("6. kaçış: dönerken tavan iner, kapı ters yönden açılmaz", () -> core(p(34, 0, 40)).node.charges == 2);
        d.check("6. kaçış: tavan altındakine hasar verir veya iner", () -> m2.player.getHealth() < health || a().getBlockState(p(34, 3, 40)).is(Blocks.SMOOTH_STONE) || st(m2).dead());

        d.run(() -> {
            at(m1, 20, 1, 40);
            m1.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, net.minecraft.world.phys.Vec3.atCenterOf(p(20, 2, 45)));
        });
        d.ticks(30);
        d.check("7. hayalet: bakınca siluet görünür", () -> !a().getEntitiesOfClass(net.minecraft.world.entity.decoration.Mannequin.class, new AABB(p(22, 1, 47)).inflate(2)).isEmpty());
        d.run(() -> {
            at(m1, 19, 1, 46);
            m1.player.swing(InteractionHand.MAIN_HAND, m1.player.getMainHandItem().getInteractAnimation(), false);
        });
        d.ticks(5);
        d.check("7. hayalet: kılıç sallayınca lav akar", () -> a().getBlockState(p(16, 1, 48)).is(Blocks.LAVA));

        d.run(() -> {
            for (BlockPos pos : BlockPos.betweenClosed(p(8, 0, 42), p(24, 3, 54))) {
                if (!a().getFluidState(pos).isEmpty()) {
                    put(pos.immutable(), Blocks.AIR);
                }
            }
            m1.player.clearFire();
            m1.player.setHealth(20);
            at(m1, 38, 1, 45);
        });
        d.ticks(5);
        d.check("8. kumar odası: dört çekirdekten yalnız biri çalışır", () -> {
            int ran = 0;
            for (int i = 0; i < 4; i++) {
                ran += 3 - core(p(36 + i, -1, 47)).node.charges;
            }
            return ran == 1;
        });
        d.run(() -> at(m1, 5, 1, 25));
        d.ticks(80);
        standUp();
    }

    /** Örneklerde ölen veya yanan sonraki denemeyi bozmasın. */
    private void standUp() throws Exception {
        d.run(() -> {
            for (Bot bot : List.of(m1, m2)) {
                if (st(bot).dead()) {
                    bot.command("kule canlan");
                }
                bot.player.clearFire();
                bot.player.removeAllEffects();
                bot.player.setHealth(20);
            }
            at(m1, 5, 1, 25);
            at(m2, -5, 1, 25);
        });
        d.waitFor("ayakta ve korumasız", 300, () -> st(m1).alive() && st(m1).protection() == 0);
    }

    private void balance() throws Exception {
        float[] taken = new float[4];
        d.note("m1 " + d.get(() -> st(m1).status() + " " + m1.player.getHealth() + " " + st(m1).protection() + ", diken dolum " + core(p(24, 0, 25)).node.charges));
        for (int i = 0; i < 3; i++) {
            int turn = i;
            d.run(() -> {
                m1.player.setHealth(20);
                at(m1, 24, 1, 26);
            });
            d.ticks(3);
            d.run(() -> {
                taken[turn] = 20 - m1.player.getHealth();
                at(m1, 5, 1, 25);
            });
            d.ticks(30);
        }
        d.note("dikenin verdiği hasar: " + taken[0] + ", " + taken[1] + ", " + taken[2]);
        d.check("aynı tuzak ikinci kez yarı, üçüncüde etkisiz", () -> taken[0] > 3 && taken[1] > 1 && taken[1] < taken[0] * 0.7 && taken[2] == 0);
        int kills = d.get(() -> m().player(Bot.id(k1.name)).stat(com.cayadev.kulesavasi.core.Stat.TRAPS));
        d.run(() -> {
            GameService.get().traps().refill(m(), core(p(24, 0, 25)));
            m1.player.setHealth(1);
            at(m1, 24, 1, 26);
        });
        d.ticks(4);
        d.check("tuzakta ölen, kurana ve doğru takıma yazılır", () -> st(m1).dead() && m().player(Bot.id(k1.name)).stat(com.cayadev.kulesavasi.core.Stat.TRAPS) == kills + 1
                && m().trapScores().size() == 1);
        d.run(() -> m1.command("kule canlan"));
        d.waitFor("koruma", 300, () -> st(m1).protection() == 0);
    }

    private void generator() throws Exception {
        d.run(() -> {
            m().rules().generatorBreak = 20;
            // Yanında arkadaşı duran jeneratör bozulmaz.
            at(k1, 45, 1, 45);
            at(k2, 47, 1, 45);
        });
        BlockPos generator = d.get(() -> Posts.pos(m().team(TeamColor.RED), PostKind.GENERATOR));
        d.run(() -> {
            m1.at(generator.getX() + 1, generator.getY(), generator.getZ());
            GameService.get().field().completeSabotage(m1.player, generator);
        });
        d.ticks(4);
        d.check("rakip jeneratörü bozar", () -> !m().generatorWorks(TeamColor.RED) && m().team(TeamColor.RED).generatorDown() > 3000);
        int charges = d.get(() -> core(p(24, 0, 25)).node.charges);
        d.run(() -> {
            m1.player.setHealth(20);
            at(m1, 24, 1, 26);
        });
        d.ticks(4);
        d.check("bozukken parçalar çalışmaz", () -> core(p(24, 0, 25)).node.charges == charges && m1.player.getHealth() == 20);
        d.run(() -> {
            at(m1, 5, 1, 25);
            k1.at(generator.getX() + 1, generator.getY(), generator.getZ());
        });
        d.ticks(26);
        d.check("sahibi onarır", () -> m().generatorWorks(TeamColor.RED));
        d.run(() -> {
            at(k1, 25, 1, 36);
            m1.at(generator.getX() + 1, generator.getY(), generator.getZ());
        });
        d.ticks(30);
        d.check("hemen yeniden bozulamaz", () -> m().generatorWorks(TeamColor.RED));
        d.run(() -> at(m1, 5, 1, 25));
    }

    private void light(BlockPos pos) {
        k1.at(pos.getX() + 1, pos.getY(), pos.getZ());
        k1.hold(net.minecraft.world.item.Items.FLINT_AND_STEEL);
        k1.use(pos, Direction.UP);
    }

    private void blasts() throws Exception {
        d.run(() -> {
            for (int x = -3; x <= 3; x++) {
                put(p(x, 1, 12), Blocks.STONE_BRICKS);
                put(p(x, 1, 8), Blocks.DIRT);
            }
            put(p(0, 1, 10), ModBlocks.BIG_TNT.get());
            light(p(0, 1, 10));
            at(k1, 25, 1, 36);
        });
        d.check("yeni patlayıcı çakmakla yanar", () -> a().getBlockState(p(0, 1, 10)).isAir() && !a().getEntitiesOfClass(PrimedTnt.class, new AABB(p(0, 1, 10)).inflate(2)).isEmpty());
        d.ticks(90);
        d.check("büyük TNT toprağı kırar, taş tuğlayı kırmaz, eşya düşürmez", () -> a().getBlockState(p(0, 1, 8)).isAir() && a().getBlockState(p(0, 1, 12)).is(Blocks.STONE_BRICKS)
                && a().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(p(0, 1, 10)).inflate(8)).isEmpty());
        // 0.8.0: özel TNT patlatma sınırı yok; yalnızca kapalı olan delici TNT yanmaz
        d.run(() -> {
            put(p(3, 1, 15), ModBlocks.BREACH_TNT.get());
            light(p(3, 1, 15));
            put(p(5, 1, 20), ModBlocks.SMOKE_TNT.get());
            light(p(5, 1, 20));
            put(p(5, 1, 38), ModBlocks.FIRE_TNT.get());
            light(p(5, 1, 38));
            at(k1, 25, 1, 36);
            at(m1, 6, 1, 20);
            m1.player.setHealth(20);
        });
        d.check("delici patlayıcı da sınır olmadan yanar", () -> a().getBlockState(p(3, 1, 15)).isAir());
        d.ticks(90);
        d.check("sis TNT'si körlük vermeden hacimsel sis bulutu açar", () -> com.cayadev.kulesavasi.trap.Blasts.activeSmokeCount() > 0 && !m1.player.hasEffect(MobEffects.BLINDNESS));
        d.run(() -> {
            at(m1, 5, 1, 38);
            m1.vulnerable();
        });
        d.ticks(15);
        d.check("ateş TNT'si yakar", () -> m1.player.isOnFire() && m1.player.getHealth() < 20);
        d.run(() -> {
            at(m1, 5, 1, 25);
            m1.player.clearFire();
            m1.player.setHealth(20);
        });
    }

    private void many() throws Exception {
        d.run(() -> {
            at(k1, -13, 1, 3);
            at(k2, -20, 1, 10);
        });
        d.ticks(5);
        d.slowest = 0;
        d.spent = 0;
        d.ticks(100);
        d.note("256 çekirdek, iki rakip içinde: en uzun tick " + d.slowest / 1_000_000 + " ms, ortalama " + d.spent / 100 / 1_000 + " mikrosaniye");
        d.check("256 çekirdekle ortalama tick 25 ms altında", d.spent / 100 < 25_000_000L);
    }
}
