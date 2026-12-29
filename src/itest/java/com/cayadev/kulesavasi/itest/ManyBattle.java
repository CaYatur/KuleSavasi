package com.cayadev.kulesavasi.itest;

import com.cayadev.kulesavasi.KuleConfig;
import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.block.ModBlocks;
import com.cayadev.kulesavasi.core.Box;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.TeamState;
import com.cayadev.kulesavasi.core.ZoneType;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.game.Museum;
import com.cayadev.kulesavasi.rules.Context;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Sekiz tek kişilik takımın raundu, dışarıdan izleyen ve arşivlenen kulenin ayrı dünyada gezilmesi. */
final class ManyBattle {
    private static final int G = 40;
    private final Driver d;
    private final List<Bot> bots = new ArrayList<>();
    private final Bot guest;

    ManyBattle(Driver d, Bot k1, Bot k2, Bot m1, Bot m2) {
        this.d = d;
        bots.addAll(List.of(k1, k2, m1, m2));
        for (int i = 5; i <= 8; i++) {
            bots.add(new Bot(d.server, "tek" + i));
        }
        this.guest = new Bot(d.server, "misafir");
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

    private static ServerLevel museum() {
        return GameService.get().server().getLevel(KuleSavasi.MUSEUM);
    }

    private static TeamState team(Bot bot) {
        return m().team(m().player(Bot.id(bot.name)).team());
    }

    private static Box area(Bot bot) {
        return m().layout().area(team(bot).slot());
    }

    void run() throws Exception {
        d.run(() -> {
            bots.subList(4, 8).forEach(Bot::join);
            guest.join();
            // Lobi dünyasında doğan bir sümük misafiri öldürüp denemeyi bozabiliyordu.
            guest.player.getAbilities().invulnerable = true;
            guest.player.getInventory().setItem(4, new ItemStack(Items.GOLD_INGOT, 9));
        });
        d.ticks(5);
        for (int i = 0; i < 8; i++) {
            Bot bot = bots.get(i);
            TeamColor color = TeamColor.values()[i];
            d.console("kule takim kur Tek" + color.key() + " " + color.key());
            d.run(() -> {
                bot.command("kule takim ayril");
                bot.command("kule takim katil " + color.key());
            });
        }
        d.run(() -> KuleConfig.LIVES_PER_PLAYER.set(0));
        d.slowest = 0;
        d.console("kule arena kur 8 orta");
        d.waitFor("sekizli arena", 4800, () -> m() != null && m().arenaReady());
        long slowest = d.slowest;
        d.check("sekiz takımlı arena kurulurken sunucu donmaz (" + slowest / 1_000_000 + " ms)", slowest < 1_000_000_000L);
        d.console("kule basla");
        d.ticks(3);
        d.check("sekiz takım kendi alanında yapımda", () -> m().phase() == Phase.BUILD && m().teams().size() == 8
                && bots.stream().allMatch(bot -> area(bot).containsColumn(bot.player.getBlockX(), bot.player.getBlockZ())));
        int ox = d.get(() -> m().originX());
        d.check("duvarlar ve ortadaki tarafsız bölme", () -> !a().getBlockState(new BlockPos(ox + 79, G + 1, 20)).isAir()
                && !a().getBlockState(new BlockPos(ox + 20, G + 1, -33)).isAir()
                && m().zoneAt(ox + 24, G + 1, 24).type() == ZoneType.STRIP);
        // Her takım kendi alanına bir işaret bırakır; kırmızınınki tuzaklı ve sandıklı.
        d.run(() -> Context.asSystem(() -> {
            for (Bot bot : bots) {
                Box area = area(bot);
                for (int y = 1; y <= 12; y++) {
                    a().setBlockAndUpdate(new BlockPos(area.centerX() + 6, G + y, area.centerZ() + 6), Blocks.QUARTZ_BRICKS.defaultBlockState());
                }
            }
            BlockPos corner = corner(bots.getFirst());
            a().setBlockAndUpdate(corner.offset(-8, 1, -8), Blocks.CHEST.defaultBlockState());
            ((ChestBlockEntity) a().getBlockEntity(corner.offset(-8, 1, -8))).setItem(0, new ItemStack(Items.DIAMOND, 3));
            a().setBlockAndUpdate(corner.offset(-9, 0, -8), ModBlocks.TRAP_CORE.get().defaultBlockState());
            a().setBlockAndUpdate(corner.offset(-10, 1, -8), Blocks.OAK_DOOR.defaultBlockState());
        }));
        d.ticks(60);
        d.check("yapımda hiçbir takıma başkasının alanı gitmez", () -> bots.stream().allMatch(viewer -> bots.stream().allMatch(other -> {
            Box area = area(other);
            BlockState seen = viewer.sees(area.centerX() + 6, G + 5, area.centerZ() + 6);
            return other == viewer ? seen != null && seen.is(Blocks.QUARTZ_BRICKS) : seen == null;
        })));
        d.run(() -> bots.forEach(bot -> bot.command("kule hazir")));
        d.waitFor("sekizli savaş", 900, () -> m().phase() == Phase.BATTLE);
        d.waitFor("korumalar", 400, () -> bots.stream().allMatch(bot -> m().player(Bot.id(bot.name)).protection() == 0));
        outsider(ox);
        String match = d.get(() -> m().id());
        for (int i = 1; i < 8; i++) {
            Bot victim = bots.get(i);
            Bot killer = bots.get(i - 1);
            d.run(() -> {
                killer.at(ox + 24, G + 1, 22);
                victim.at(ox + 24, G + 1, 24);
                victim.vulnerable();
                victim.player.hurtServer(a(), a().damageSources().playerAttack(bots.getFirst().player), 1000);
            });
            d.ticks(2);
            int left = 8 - i;
            d.check(i + ". takım elenir", () -> team(victim).eliminated() && m().teams().stream().filter(one -> !one.eliminated()).count() == left);
        }
        d.waitFor("sekiz takımlı raunt biter", 100, () -> m().phase() == Phase.ENDED);
        d.check("son kalan kazanır", () -> m().winner() == TeamColor.RED);
        d.check("dışarıdan izleyen eşyasıyla dışarı alınır", () -> guest.player.level() != a() && guest.player.getInventory().getItem(4).getCount() == 9);
        BlockPos corner = d.get(() -> corner(bots.getFirst()));
        d.waitFor("arşiv", 600, () -> game().backups().archived().contains(match + "-r1-son"));
        d.check("maçtaki oyuncu arşive giremez", () -> !game().museum().visit(bots.getFirst().player, match + "-r1-bas", "").isEmpty());
        d.console("kule kapat");
        d.ticks(5);
        tour(match, corner);
        d.run(() -> {
            KuleConfig.LIVES_PER_PLAYER.set(2);
            bots.subList(4, 8).forEach(Bot::leave);
            guest.leave();
        });
    }

    private static BlockPos corner(Bot bot) {
        Box area = area(bot);
        return new BlockPos(area.centerX(), G, area.centerZ());
    }

    private void outsider(int ox) throws Exception {
        d.run(() -> guest.command("kule izle"));
        d.ticks(2);
        d.check("izin çıkmadan kimse izleyemez", () -> m().votes().size() == 1 && guest.player.level() != a());
        d.run(() -> bots.forEach(bot -> bot.command("kule oy evet")));
        d.ticks(40);
        d.check("bütün takımlar isteyince şeritte hayalet olur", () -> guest.player.level() == a() && guest.player.isSpectator()
                && m().zoneAt(guest.player.getBlockX(), guest.player.getBlockY(), guest.player.getBlockZ()).type() == ZoneType.STRIP);
        d.check("izleyene hiçbir takımın alanı gitmez, şerit gider", () -> bots.stream().allMatch(bot -> guest.sees(area(bot).centerX() + 6, G + 5, area(bot).centerZ() + 6) == null)
                && guest.sees(ox - 10, G, 24) != null);
        d.run(() -> {
            Box first = area(bots.getFirst());
            guest.at(first.centerX(), G + 10, first.centerZ());
        });
        d.ticks(3);
        d.check("takım alanına giremez", () -> m().zoneAt(guest.player.getBlockX(), guest.player.getBlockY(), guest.player.getBlockZ()).type() == ZoneType.STRIP);
    }

    private void tour(String match, BlockPos corner) throws Exception {
        d.run(() -> {
            KuleSavasi.LOGGER.info("DENEME ölçüm: misafir canı {}, yeri {} {}", guest.player.getHealth(), guest.player.level().dimension().identifier(), guest.player.position());
            guest.command("kule sayfa arsiv");
        });
        String problem = d.get(() -> game().museum().visit(guest.player, match + "-r1-bas", "kirmizi"));
        d.check("arşiv açılır " + problem, problem.isEmpty());
        d.slowest = 0;
        d.waitFor("arşiv kurulur", 2400, () -> Museum.is(guest.player.level()));
        d.note("arşivdeki sekiz takımlı arena kurulurken en uzun tick " + d.slowest / 1_000_000 + " ms");
        d.check("arşivlenen kule ayrı dünyada durur", () -> museum().getBlockState(corner.offset(6, 7, 6)).is(Blocks.QUARTZ_BRICKS)
                && museum().getBlockEntity(corner.offset(-8, 1, -8)) instanceof ChestBlockEntity chest && chest.getItem(0).getCount() == 3
                && museum().getBlockState(corner.offset(-9, 0, -8)).is(ModBlocks.TRAP_CORE.get()));
        d.check("orta duvar gezerken açıktır", () -> museum().getBlockState(new BlockPos(corner.getX() + 24 + 31, G + 2, corner.getZ())).isAir()
                && museum().getBlockState(new BlockPos(corner.getX(), G + 2, corner.getZ() + 24 + 31)).isAir());
        d.check("gezen seçtiği kulede, eşyasız ve uçabilir", () -> Math.abs(guest.player.getX() - corner.getX()) < 3 && Math.abs(guest.player.getZ() - corner.getZ()) < 3
                && guest.player.getInventory().isEmpty() && guest.player.getAbilities().mayfly && guest.player.getAbilities().invulnerable);
        d.check("arşivde blok kırılmaz, konmaz; kapı açılır", () -> {
            guest.at(corner.getX() + 5, G + 1, corner.getZ() + 4);
            guest.player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            boolean broken = guest.breaks(corner.offset(6, 2, 6));
            boolean placed = guest.places(Items.STONE, corner.offset(5, 1, 7));
            guest.player.setGameMode(net.minecraft.world.level.GameType.ADVENTURE);
            return !broken && !placed && com.cayadev.kulesavasi.rules.WorldGuard.check(museum(), corner.offset(-10, 1, -8),
                    com.cayadev.kulesavasi.rules.WorldGuard.actorOf(guest.player), com.cayadev.kulesavasi.core.ActionType.INTERACT).allowed()
                    && !com.cayadev.kulesavasi.rules.WorldGuard.check(museum(), corner.offset(-8, 1, -8),
                    com.cayadev.kulesavasi.rules.WorldGuard.actorOf(guest.player), com.cayadev.kulesavasi.core.ActionType.INTERACT).allowed();
        });
        // Yürüyerek kapının önüne gider, uzaklaşınca geri alınır.
        d.run(() -> guest.at(corner.getX() + 900, G + 5, corner.getZ()));
        d.ticks(3);
        d.check("arenanın çevresinden uzaklaşılmaz", () -> Math.abs(guest.player.getX() - corner.getX()) < 300);
        d.run(() -> {
            guest.leave();
            guest.join();
        });
        d.ticks(5);
        d.check("arşivde çıkan oyuncu arşive döner", () -> Museum.is(guest.player.level()));
        // Dışarıda bekleyen balçık oyuncuyu öldürüp denemeyi yanıltmasın.
        d.run(() -> {
            java.util.List<net.minecraft.world.entity.Entity> mobs = new java.util.ArrayList<>();
            d.server.overworld().getAllEntities().forEach(mobs::add);
            mobs.stream().filter(net.minecraft.world.entity.Mob.class::isInstance).forEach(net.minecraft.world.entity.Entity::discard);
        });
        d.run(() -> guest.command("kule arsiv cik"));
        d.ticks(3);
        d.check("çıkınca eşyası ve yeri geri gelir", () -> !Museum.is(guest.player.level()) && guest.player.getInventory().getItem(4).is(Items.GOLD_INGOT)
                && guest.player.getInventory().getItem(4).getCount() == 9 && !guest.player.getAbilities().mayfly);
        d.check("asıl arena olduğu gibi durur", () -> a().getBlockState(corner.offset(6, 7, 6)).is(Blocks.QUARTZ_BRICKS));
    }
}
