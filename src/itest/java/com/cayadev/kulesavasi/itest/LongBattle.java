package com.cayadev.kulesavasi.itest;

import com.cayadev.kulesavasi.KuleConfig;
import com.cayadev.kulesavasi.block.BenchBlockEntity;
import com.cayadev.kulesavasi.block.ModBlocks;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.PostKind;
import com.cayadev.kulesavasi.core.Relic;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.game.Posts;
import com.cayadev.kulesavasi.rules.Context;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Uzun savaş: yere düşme, esir, künye, sancak, durdurma, tezgâh ve kendiliğinden süren rauntlar. */
final class LongBattle {
    private static final int G = 40;
    private final Driver d;
    private final Bot k1;
    private final Bot k2;
    private final Bot m1;
    private final Bot m2;
    private int ox;

    LongBattle(Driver d, Bot k1, Bot k2, Bot m1, Bot m2) {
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

    private void put(int x, int y, int z, Block block) {
        Context.asSystem(() -> a().setBlockAndUpdate(new BlockPos(x, y, z), block.defaultBlockState()));
    }

    private void hit(Bot attacker, Bot victim, float amount) {
        victim.vulnerable();
        victim.player.hurtServer(a(), a().damageSources().playerAttack(attacker.player), amount);
    }

    private void at(Bot bot, int x, int z) {
        bot.at(ox + x, G + 1, z);
    }

    private void near(Bot bot, BlockPos pos) {
        bot.at(pos.getX() + 1, pos.getY(), pos.getZ());
    }

    private static BlockPos post(TeamColor team, PostKind kind) {
        return Posts.pos(m().team(team), kind);
    }

    void run() throws Exception {
        d.console("kule ayar rounds.rounds 2");
        d.console("kule ayar rounds.next_round_delay 5");
        d.run(() -> k2.command("kule takim katil kirmizi"));
        d.console("kule arena kur 2 kucuk");
        d.waitFor("küçük arena", 2400, () -> m() != null && m().arenaReady());
        d.console("kule basla");
        d.ticks(3);
        ox = d.get(() -> m().originX());
        d.check("her üste tezgâh, zindan ve sancak yeri konur", () -> List.of(TeamColor.RED, TeamColor.BLUE).stream().allMatch(team -> {
            for (PostKind kind : PostKind.values()) {
                if (post(team, kind) == null || a().getBlockState(post(team, kind)).getBlock() != ModBlocks.of(kind)) {
                    return false;
                }
            }
            return true;
        }));
        BlockPos dungeon = d.get(() -> post(TeamColor.RED, PostKind.DUNGEON));
        d.run(() -> k1.at(dungeon.getX() + 2, dungeon.getY(), dungeon.getZ()));
        BlockPos other = dungeon.offset(3, 0, 2);
        d.check("ikinci zindan konmaz", () -> !k1.places(ModBlocks.DUNGEON.get().asItem(), other));
        d.check("yapımda taşınır", () -> k1.breaks(dungeon) && post(TeamColor.RED, PostKind.DUNGEON) == null && k1.places(ModBlocks.DUNGEON.get().asItem(), other)
                && other.equals(post(TeamColor.RED, PostKind.DUNGEON)));
        // Kapatılmış zindan
        d.run(() -> {
            for (int x = -2; x <= 2; x++) {
                for (int y = 0; y <= 3; y++) {
                    for (int z = -2; z <= 2; z++) {
                        if (Math.abs(x) == 2 || Math.abs(z) == 2 || y == 3) {
                            put(other.getX() + x, other.getY() + y, other.getZ() + z, Blocks.STONE);
                        }
                    }
                }
            }
        });
        d.check("gömülü zindan kontrolde bulunur", () -> com.cayadev.kulesavasi.game.Scan.team(a(), m(), TeamColor.RED).stream().anyMatch(found -> found.toString().contains("dungeon_marker")));
        d.run(() -> {
            put(other.getX() + 2, other.getY(), other.getZ(), Blocks.OAK_FENCE_GATE);
            put(other.getX() + 2, other.getY() + 1, other.getZ(), Blocks.AIR);
        });
        d.check("kapısı olan zindan geçer", () -> com.cayadev.kulesavasi.game.Scan.team(a(), m(), TeamColor.RED).isEmpty());
        d.console("kule ayar downed.revive_hearts 101");
        d.check("sınırın üstündeki kalp ayarı reddedilir", () -> setting("downed.revive_hearts") == 3);
        d.console("kule ayar downed.revive_hearts 11");
        d.console("kule ayar downed.time 86400");
        d.console("kule ayar guns.start_clips 40");
        ready();
        d.check("eski sınırın üstündeki ayarlar savaşa geçer", () -> setting("downed.revive_hearts") == 11 && m().rules().reviveHearts == 11
                && m().rules().downTime == 86400 * 20 && m().rules().clipsStart == 40);
        d.waitFor("yığından çok şarjör eksiksiz verilir", 40, () -> m1.player.getInventory().countItem(com.cayadev.kulesavasi.item.ModItems.CLIP.get()) == 40);
        d.run(() -> {
            KuleConfig.change("downed.revive_hearts", "3");
            KuleConfig.change("downed.time", "30");
            KuleConfig.change("guns.start_clips", "2");
            m().rules().reviveHearts = 3;
            m().rules().downTime = 600;
            m().rules().reviveTime = 20;
            m().rules().finishTime = 20;
            m().rules().rescueTime = 20;
            m().rules().bannerTake = 20;
            m().rules().resumeCountdown = 20;
        });
        downed();
        captive();
        tag();
        banner();
        trap();
        bench();
        pause();
        rounds();
    }

    private void ready() throws Exception {
        d.run(() -> List.of(k1, k2, m1, m2).forEach(bot -> bot.command("kule hazir")));
        d.waitFor("uzun savaş", 700, () -> m().phase() == Phase.BATTLE);
    }

    /** Herkesi şeride dizer, korumaların bitmesini bekler. */
    private void line() throws Exception {
        d.run(() -> {
            at(k1, 5, 10);
            at(k2, 5, 30);
            at(m1, -5, 10);
            at(m2, -5, 30);
            // Önceki denemeden kalan lav ve ateş sonrakini bozmasın.
            for (BlockPos pos : BlockPos.betweenClosed(ox - 10, G + 1, 5, ox - 1, G + 2, 15)) {
                if (a().getBlockState(pos).is(Blocks.LAVA)) {
                    put(pos.getX(), pos.getY(), pos.getZ(), Blocks.AIR);
                }
            }
            for (Bot bot : List.of(k1, k2, m1, m2)) {
                bot.player.clearFire();
                bot.player.resetFallDistance();
                if (st(bot).alive()) {
                    bot.player.setHealth(20);
                }
            }
        });
        d.waitFor("korumalar", 400, () -> List.of(k1, k2, m1, m2).stream().allMatch(bot -> st(bot).protection() == 0));
    }

    private static int setting(String name) {
        return (Integer) KuleConfig.settings().get(name).get();
    }

    private void downed() throws Exception {
        line();
        int lives = d.get(() -> m().team(TeamColor.BLUE).lives());
        d.run(() -> hit(k1, m1, 1000));
        d.ticks(4);
        d.check("canı biten yere düşer, hak gitmez", () -> st(m1).status() == PlayerState.Status.DOWNED && m1.player.getPose() == Pose.SWIMMING
                && !m1.player.isSpectator() && m().team(TeamColor.BLUE).lives() == lives);
        d.check("yerdeyken yürüyemez", () -> m1.player.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0);
        d.run(() -> put(ox - 5, G + 1, 10, Blocks.LAVA));
        d.ticks(30);
        d.check("yerdeyken lav ve kılıç hasar vermez", () -> {
            float before = m1.player.getHealth();
            hit(k1, m1, 8);
            return m1.player.getHealth() == before && before == 6 && st(m1).status() == PlayerState.Status.DOWNED;
        });
        d.check("yerdeyken blok koyamaz", () -> !m1.places(Items.STONE, new BlockPos(ox - 4, G + 1, 12)));
        d.run(() -> {
            for (int x = -8; x <= -2; x++) {
                for (int z = 7; z <= 13; z++) {
                    if (a().getBlockState(new BlockPos(ox + x, G + 1, z)).is(Blocks.LAVA)) {
                        put(ox + x, G + 1, z, Blocks.AIR);
                    }
                }
            }
            at(m2, -6, 10);
        });
        d.ticks(30);
        d.check("arkadaşı kaldırır, üç kalple, hak harcanmadan", () -> st(m1).alive() && m1.player.getHealth() >= 6 && m1.player.getHealth() <= 9 && m().team(TeamColor.BLUE).lives() == lives
                && m1.player.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0 && m1.player.getPose() != Pose.SWIMMING);
        d.run(() -> {
            at(m2, -5, 30);
            hit(k1, m1, 1000);
        });
        d.ticks(3);
        d.check("aynı canda ikinci düşüş ölümdür", () -> st(m1).dead() && m1.player.isSpectator());
        d.run(() -> m1.command("kule canlan"));
        d.ticks(2);
        d.check("ölen beklemeden canlanınca künyesi kaybolur", () -> st(m1).alive() && m().relics().stream().noneMatch(relic -> relic.kind() == Relic.Kind.TAG));
    }

    private void captive() throws Exception {
        line();
        d.run(() -> {
            hit(k1, m1, 1000);
            at(k1, -4, 10);
            k1.player.setShiftKeyDown(true);
        });
        d.ticks(30);
        d.check("eğilen rakip esir alır, sırtında taşır ve yavaşlar", () -> st(m1).status() == PlayerState.Status.CARRIED && m1.player.distanceTo(k1.player) < 1.5 && m1.player.isNoGravity()
                && k1.player.getAttributeValue(Attributes.MOVEMENT_SPEED) < 0.08);
        d.run(() -> k1.command("kule birak"));
        d.ticks(3);
        d.check("bırakınca yine yerde", () -> st(m1).status() == PlayerState.Status.DOWNED && !m1.player.isNoGravity());
        d.ticks(30);
        BlockPos dungeon = d.get(() -> post(TeamColor.RED, PostKind.DUNGEON));
        d.run(() -> near(k1, dungeon));
        d.ticks(5);
        d.check("zindana konur", () -> st(m1).status() == PlayerState.Status.CAPTIVE && !m1.player.isNoGravity()
                && m1.player.position().distanceTo(Vec3.atCenterOf(dungeon)) < 4.5);
        d.run(() -> m1.at(ox - 20, G + 1, 20));
        d.ticks(5);
        d.check("zindandan uzaklaşamaz", () -> m1.player.position().distanceTo(Vec3.atCenterOf(dungeon)) < 4.5);
        d.run(() -> {
            m().rules().reviveHearts = 11;
            k1.player.setShiftKeyDown(false);
            at(k1, 5, 10);
            near(m2, dungeon);
        });
        d.ticks(30);
        d.note("kurtulanın canı " + d.get(() -> m1.player.getHealth() + " + " + m1.player.getAbsorptionAmount()));
        d.check("arkadaşı zindandan kurtarır, on bir kalple", () -> st(m1).alive() && m1.player.getHealth() == 20 && m1.player.getAbsorptionAmount() == 2);
        d.run(() -> m().rules().reviveHearts = 3);
    }

    private void tag() throws Exception {
        line();
        int lives = d.get(() -> m().team(TeamColor.BLUE).lives());
        d.run(() -> hit(k1, m1, 1000));
        d.ticks(3);
        d.check("ölenden künye düşer", () -> st(m1).dead() && m().relics().stream().anyMatch(relic -> relic.kind() == Relic.Kind.TAG)
                && !a().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(new BlockPos(ox - 5, G + 1, 10)).inflate(3)).isEmpty());
        d.run(() -> at(k2, -5, 10));
        d.ticks(5);
        d.check("altın kalp ölünce gider", () -> m1.player.getAbsorptionAmount() == 0);
        d.check("rakip künyeyi alamaz", () -> m().relicsOf(k2.player.getUUID()).isEmpty());
        d.run(() -> {
            at(k2, 5, 30);
            at(m2, -5, 10);
        });
        d.ticks(5);
        d.check("arkadaşı künyeyi alır", () -> m().relicsOf(m2.player.getUUID()).size() == 1);
        d.run(() -> near(m2, post(TeamColor.BLUE, PostKind.BANNER)));
        d.ticks(5);
        d.check("üsse götürünce hak harcanmadan canlanır", () -> st(m1).alive() && !m1.player.isSpectator() && m().team(TeamColor.BLUE).lives() == lives
                && m1.player.getHealth() == 20 && m1.player.getAbsorptionAmount() == 0);
    }

    private void banner() throws Exception {
        line();
        BlockPos blue = d.get(() -> post(TeamColor.BLUE, PostKind.BANNER));
        d.run(() -> near(k1, blue));
        d.ticks(30);
        d.check("rakip sancak bekleyerek alınır, taşıyan parlar", () -> m().relicsOf(k1.player.getUUID()).size() == 1
                && k1.player.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING) && !a().getBlockState(blue).getValue(com.cayadev.kulesavasi.block.BannerStandBlock.FILLED));
        d.run(() -> near(k1, post(TeamColor.RED, PostKind.BANNER)));
        d.ticks(5);
        d.check("götürülen sancak bir süre yok", () -> m().banner(TeamColor.BLUE).state() == Relic.State.AWAY && st(k1).stat(com.cayadev.kulesavasi.core.Stat.BANNERS) == 1);
    }

    private void trap() throws Exception {
        line();
        d.run(() -> {
            m2.at(ox + 41, G + 1, 25);
            m2.vulnerable();
            m2.player.hurtServer(a(), a().damageSources().lava(), 1000);
        });
        d.ticks(3);
        d.note("tuzakta: " + d.get(() -> st(m2).status() + " " + st(m2).trapped() + " " + st(m2).left() + " " + st(m2).downedBy() + " " + m().zoneAt(m2.player.getBlockX(), m2.player.getBlockY(), m2.player.getBlockZ())));
        d.check("rakip kulede kendi kendine düşen üç dakika bekler", () -> st(m2).status() == PlayerState.Status.DOWNED && st(m2).trapped() && st(m2).left() > 3000);
        int lives = d.get(() -> m().team(TeamColor.BLUE).lives());
        d.run(() -> m2.command("kule vazgec"));
        d.ticks(3);
        d.check("vazgeçen bir hakla üssünde canlanır", () -> st(m2).alive() && m2.player.getX() < ox - 8 && m().team(TeamColor.BLUE).lives() == lives - 1);
    }

    private void bench() throws Exception {
        int[] before = new int[1];
        d.run(() -> {
            BenchBlockEntity bench = (BenchBlockEntity) a().getBlockEntity(post(TeamColor.RED, PostKind.BENCH));
            ItemStack helmet = new ItemStack(Items.DIAMOND_HELMET);
            helmet.setDamageValue(100);
            before[0] = 100;
            bench.setItem(0, helmet);
        });
        d.ticks(80);
        d.check("tezgâh zırhı yavaşça onarır", () -> {
            int now = ((BenchBlockEntity) a().getBlockEntity(post(TeamColor.RED, PostKind.BENCH))).getItem(0).getDamageValue();
            return now < before[0] && now > before[0] - 10;
        });
        d.run(() -> ((BenchBlockEntity) a().getBlockEntity(post(TeamColor.RED, PostKind.BENCH))).clearContent());
        d.check("savaşta tezgâh kırılmaz", () -> !k1.breaks(post(TeamColor.RED, PostKind.BENCH)));
    }

    private void pause() throws Exception {
        line();
        d.run(() -> {
            PrimedTnt tnt = new PrimedTnt(a(), ox + 0.5, G + 30, 40.5, k1.player);
            tnt.setFuse(60);
            a().addFreshEntity(tnt);
            k1.command("kule durdur");
            m1.command("kule oy evet");
        });
        d.check("iki takım isterse maç durur", () -> m().paused());
        d.ticks(2);
        long clock = d.get(() -> m().clock());
        double height = d.get(this::tntHeight);
        d.run(() -> at(k1, 5, 14));
        d.ticks(80);
        d.check("durunca TNT, süreler ve oyuncular donar", () -> m().clock() == clock && tntHeight() == height && height > 0
                && Math.abs(k1.player.getZ() - 10.5) < 0.5 && !k1.places(Items.STONE, new BlockPos(ox + 5, G + 1, 12)));
        d.check("durunca hasar geçmez", () -> {
            float health = m1.player.getHealth();
            hit(k1, m1, 5);
            return m1.player.getHealth() == health;
        });
        d.run(() -> k1.command("kule devam"));
        d.ticks(40);
        d.check("bir takım yetmez", () -> m().paused());
        d.run(() -> m1.command("kule devam"));
        d.ticks(30);
        d.check("iki takım hazır olunca sayılıp sürer", () -> !m().paused());
        d.ticks(80);
        d.check("TNT kaldığı yerden sürüp patlar", () -> tntHeight() == 0);
    }

    private double tntHeight() {
        return a().getEntitiesOfClass(PrimedTnt.class, new AABB(ox - 10, G - 5, 30, ox + 10, G + 60, 50)).stream().mapToDouble(PrimedTnt::getY).max().orElse(0);
    }

    /** Mavinin bütün haklarını bitirir. */
    private void finish() throws Exception {
        line();
        d.run(() -> m().rules().downed = false);
        for (int i = 0; i < 30 && d.get(() -> m().phase() == Phase.BATTLE); i++) {
            d.waitFor("mavinin koruması", 200, () -> List.of(m1, m2).stream().allMatch(bot -> st(bot).dead() || st(bot).protection() == 0));
            d.run(() -> {
                for (Bot bot : List.of(m1, m2)) {
                    if (m().phase() == Phase.BATTLE && st(bot).alive()) {
                        hit(k1, bot, 1000);
                        bot.command("kule canlan");
                    }
                }
            });
        }
    }

    private void rounds() throws Exception {
        finish();
        d.check("raunt biter, kazanan yazılır", () -> m().phase() == Phase.ENDED && m().winner() == TeamColor.RED && m().team(TeamColor.RED).wins() == 1 && m().nextRoundLeft() > 0);
        d.waitFor("kendiliğinden tamir", 300, () -> m().phase() == Phase.BUILD && m().round() == 2);
        d.waitFor("duvar", 1200, () -> !m().wallDown());
        d.check("tamirde herkes ayakta, yaratıcı modda", () -> List.of(k1, k2, m1, m2).stream().allMatch(bot -> bot.player.isCreative() && st(bot).alive()));
        ready();
        d.check("havuz yeniden dolar", () -> m().team(TeamColor.BLUE).lives() == 4 && m().banner(TeamColor.BLUE).state() == Relic.State.HOME);
        finish();
        d.check("son raunttan sonra tamire geçilmez", () -> m().phase() == Phase.ENDED && m().finalRound() && m().nextRoundLeft() < 0);
        d.console("kule kapat");
        d.console("kule ayar rounds.rounds 0");
        d.console("kule ayar rounds.next_round_delay 20");
        d.ticks(3);
        d.check("maçtan sonra kimsede kısıt kalmaz", () -> k1.player.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.09 && k1.player.getForcedPose() == null && !d.server.tickRateManager().isFrozen());
    }
}
