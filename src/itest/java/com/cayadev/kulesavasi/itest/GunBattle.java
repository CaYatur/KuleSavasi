package com.cayadev.kulesavasi.itest;

import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.PostKind;
import com.cayadev.kulesavasi.core.Stat;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.gun.BulletShield;
import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.game.Posts;
import com.cayadev.kulesavasi.gun.GunItem;
import com.cayadev.kulesavasi.gun.Guns;
import com.cayadev.kulesavasi.item.ModItems;
import com.cayadev.kulesavasi.rules.Context;
import java.util.List;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/** Silah dağıtımı, atış, mermi kalkanı, doldurma, özel atışlar ve mermi rafı. */
final class GunBattle {
    private static final int G = 40;
    private final Driver d;
    private final Bot k1;
    private final Bot k2;
    private final Bot m1;
    private final Bot m2;
    private int ox;

    GunBattle(Driver d, Bot k1, Bot k2, Bot m1, Bot m2) {
        this.d = d;
        this.k1 = k1;
        this.k2 = k2;
        this.m1 = m1;
        this.m2 = m2;
    }

    private static Match m() {
        return GameService.get().match();
    }

    private static PlayerState st(Bot bot) {
        return m().player(Bot.id(bot.name));
    }

    private static double shield(Bot bot) {
        return GameService.get().guns().shield(Bot.id(bot.name)).points();
    }

    private static int clips(Bot bot) {
        return bot.player.getInventory().countItem(ModItems.CLIP.get());
    }

    private static boolean has(Bot bot, Gun gun) {
        return bot.player.getInventory().countItem(ModItems.gun(gun)) == 1;
    }

    private void aim(Bot from, Bot to) {
        from.player.lookAt(EntityAnchorArgument.Anchor.EYES, to.player.getBoundingBox().getCenter());
    }

    private void fire(Bot bot) {
        com.cayadev.kulesavasi.game.GameService.get().guns().shoot(bot.player);
    }

    /** Kalkan kırılana kadar basılı tutar; geçen tick sayısını döner. */
    private int breakShield(Bot from, Bot to, int limit) throws Exception {
        int before = d.get(() -> st(from).stat(Stat.SHIELDS));
        for (int i = 0; i < limit; i++) {
            d.run(() -> {
                aim(from, to);
                fire(from);
            });
            d.ticks(1);
            if (d.get(() -> st(from).stat(Stat.SHIELDS)) > before) {
                return i;
            }
        }
        return -1;
    }

    private void ready(Bot bot, Gun gun, double x, double z) {
        bot.at(ox + x, G + 1, z);
        bot.player.setItemInHand(InteractionHand.MAIN_HAND, Guns.loaded(gun));
        bot.player.setShiftKeyDown(false);
        bot.player.setHealth(20);
    }

    void run() throws Exception {
        d.console("kule arena kur 2 kucuk");
        d.waitFor("silah arenası", 2400, () -> m() != null && m().arenaReady());
        d.console("kule basla");
        d.ticks(3);
        ox = d.get(() -> m().originX());
        d.run(() -> {
            k1.command("kule silah sniper");
            k2.command("kule silah sniper");
            m1.command("kule silah shotgun");
            k1.hold(ModItems.gun(Gun.SNIPER));
        });
        d.check("takımda tek nişancı olur", () -> st(k1).gun() == Gun.SNIPER && st(k2).gun() == Gun.RIFLE && st(m1).gun() == Gun.SHOTGUN);
        d.ticks(25);
        d.check("yapımda silah üstte durmaz", () -> !Guns.isGear(k1.player.getMainHandItem()));
        for (Bot bot : List.of(k1, k2, m1, m2)) {
            d.run(() -> bot.command("kule hazir"));
        }
        d.waitFor("silahlı savaş", 700, () -> m().phase() == Phase.BATTLE);
        for (Bot bot : List.of(k1, k2, m1, m2)) {
            d.note("silah dağıtımı " + bot.name + ": " + d.get(() -> bot.player.getInventory().getNonEquipmentItems().stream().filter(stack -> !stack.isEmpty()).map(ItemStack::toString).toList()));
        }
        d.check("herkese tabanca, seçtiği silah ve iki şarjör", () -> has(k1, Gun.PISTOL) && has(k1, Gun.SNIPER) && has(k2, Gun.RIFLE) && has(m1, Gun.SHOTGUN)
                && List.of(k1, k2, m1, m2).stream().allMatch(bot -> clips(bot) == 2));
        d.run(() -> {
            m().rules().downed = false;
            m().rules().dogTags = false;
            m().rules().clipEvery = 40;
        });
        d.waitFor("korumalar", 400, () -> List.of(k1, k2, m1, m2).stream().allMatch(bot -> st(bot).protection() == 0));
        shooting();
        shields();
        everyBulletCounts();
        armorWear();
        switching();
        reloads();
        specials();
        rack();
        d.console("kule bitir");
        d.waitFor("bitti", 100, () -> m().phase() == Phase.ENDED);
        d.console("kule kapat");
    }

    private void shooting() throws Exception {
        d.run(() -> {
            m2.at(ox - 25, G + 1, 40);
            k2.at(ox + 25, G + 1, 40);
            ready(k1, Gun.PISTOL, 3, 20);
            ready(m1, Gun.PISTOL, -3, 20);
        });
        d.ticks(15);
        d.run(() -> {
            aim(k1, m1);
            fire(k1);
        });
        int expectedAfter1 = Gun.PISTOL.clip(); // 15+1 -> 15
        d.check("mermi kalkanı azaltır, cana dokunmaz", () -> shield(m1) < BulletShield.FULL - 10 && shield(m1) > BulletShield.FULL - 30 && m1.player.getHealth() == 20 && GunItem.loaded(k1.player.getMainHandItem()) == expectedAfter1);
        d.run(() -> fire(k1));
        d.check("atış aralığından önce ateş etmez", () -> GunItem.loaded(k1.player.getMainHandItem()) == expectedAfter1);
        d.run(() -> {
            for (int y = 1; y <= 3; y++) {
                for (int z = 18; z <= 22; z++) {
                    BlockPos pos = new BlockPos(ox, G + y, z);
                    Context.asSystem(() -> GameService.get().arena().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
                }
            }
        });
        d.ticks(10);
        // Erken basılan atış yutulmaz: silahın sırası gelince bir kez atılır.
        d.check("erken basılan atış sırası gelince atılır", () -> GunItem.loaded(k1.player.getMainHandItem()) == expectedAfter1 - 1);
        double before = d.get(() -> shield(m1));
        d.run(() -> {
            aim(k1, m1);
            fire(k1);
        });
        d.check("mermi taş duvarı geçmez ve kırmaz", () -> shield(m1) == before && GameService.get().arena().getBlockState(new BlockPos(ox, G + 2, 20)).is(Blocks.STONE)
                && GunItem.loaded(k1.player.getMainHandItem()) == expectedAfter1 - 2);
        d.run(() -> {
            for (int y = 1; y <= 3; y++) {
                for (int z = 18; z <= 22; z++) {
                    BlockPos pos = new BlockPos(ox, G + y, z);
                    Context.asSystem(() -> GameService.get().arena().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
                }
            }
            k2.at(ox, G + 1, 20);
        });
        d.ticks(15);
        d.run(() -> {
            aim(k1, m1);
            fire(k1);
        });
        d.check("arkadaşı merminin önünü kesmez, zarar görmez", () -> shield(m1) < before - 10 && shield(k2) == BulletShield.FULL);
        d.run(() -> k2.at(ox + 25, G + 1, 40));
    }

    private void shields() throws Exception {
        d.run(() -> ready(k1, Gun.RIFLE, 3, 20));
        d.waitFor("kalkan dolar", 500, () -> shield(m1) == BulletShield.FULL);
        int ticks = breakShield(k1, m1, 200);
        d.note("tüfekle kalkan " + ticks + " tickte kırıldı");
        d.check("tüfek dolu kalkanı kırar", ticks >= 3 && ticks <= 100);
        d.check("kırılınca can gider, silah dolar, takım görür", () -> m1.player.getHealth() < 20 && GunItem.loaded(k1.player.getMainHandItem()) >= Gun.RIFLE.clip()
                && GameService.get().guns().marked(TeamColor.RED, Bot.id(m1.name)) && !GameService.get().guns().marked(TeamColor.BLUE, Bot.id(m1.name)));
        d.run(() -> {
            m1.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLDEN_APPLE));
            m1.player.startUsingItem(InteractionHand.MAIN_HAND);
        });
        d.check("kalkanı yeni kırılan altın elma yiyemez", () -> !m1.player.isUsingItem());
        float health = d.get(() -> m1.player.getHealth());
        for (int i = 0; i < 20; i++) {
            d.run(() -> {
                aim(k1, m1);
                fire(k1);
            });
            d.ticks(1);
            if (d.get(() -> m1.player.getHealth() < health || !st(m1).alive())) {
                break;
            }
        }
        d.check("kırık kalkanda mermi öldürücü can hasarı verir", () -> m1.player.getHealth() < health || !st(m1).alive());
        d.run(() -> {
            if (!st(m1).alive()) {
                m1.command(st(m1).dead() ? "kule canlan" : "kule vazgec");
            }
            m1.player.setHealth(20);
        });
        d.waitFor("elma serbest", 100, () -> !GameService.get().guns().stunned(m(), Bot.id(m1.name)));
        d.run(() -> {
            m1.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLDEN_APPLE));
            m1.player.startUsingItem(InteractionHand.MAIN_HAND);
        });
        d.check("dört saniye sonra elma yenir", () -> m1.player.isUsingItem());
        d.run(() -> m1.player.stopUsingItem());
        d.waitFor("kalkan 20 saniye sonra dolar", 420, () -> shield(m1) == BulletShield.FULL);
        d.run(() -> {
            m1.at(ox - 3, G + 1, 20);
            m1.player.setHealth(3);
        });
        int again = breakShield(k1, m1, 200);
        d.check("mermi kalkan sonrası öldürebilir", () -> again > 0 && (!st(m1).alive() || m1.player.getHealth() < 3));
        d.run(() -> {
            if (!st(m1).alive()) {
                m1.command(st(m1).dead() ? "kule canlan" : "kule vazgec");
            }
            m1.player.setHealth(20);
        });
        d.waitFor("m1 yeniden doğma koruması", 400, () -> st(m1).alive() && st(m1).protection() == 0);
    }

    /** Takım seti giyen birinde: kırılan kalkan her parçadan yüzde 1 götürür, tek tek mermiler götürmez, zırh yine korur. */
    private void armorWear() throws Exception {
        List<net.minecraft.world.entity.EquipmentSlot> slots = List.of(net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
                net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET);
        d.run(() -> {
            if (!st(m1).alive()) {
                m1.command(st(m1).dead() ? "kule canlan" : "kule vazgec");
            }
        });
        d.waitFor("zırh denemesi için hazır", 700, () -> st(m1).alive() && st(m1).protection() == 0 && shield(m1) == BulletShield.FULL);
        d.run(() -> {
            ready(k1, Gun.RIFLE, 3, 20);
            ready(m1, Gun.PISTOL, -3, 20);
            m1.wear(ModItems.HELMET.get(), slots.get(0));
            m1.wear(ModItems.CHESTPLATE.get(), slots.get(1));
            m1.wear(ModItems.LEGGINGS.get(), slots.get(2));
            m1.wear(ModItems.BOOTS.get(), slots.get(3));
            GameService.get().guns().setAds(k1.player, true);
        });
        breakShield(k1, m1, 200);
        List<Integer> once = d.get(() -> slots.stream().map(slot -> m1.player.getItemBySlot(slot).getDamageValue()).toList());
        d.note("kırılan kalkandan sonra yıpranma: " + once);
        d.check("kırılan kalkan her parçayı yüzde 1 yıpratır", () -> slots.stream().allMatch(slot -> {
            ItemStack piece = m1.player.getItemBySlot(slot);
            return piece.getDamageValue() == com.cayadev.kulesavasi.core.gun.ArmorWear.points(piece.getMaxDamage(), 0.01);
        }));
        float health = d.get(() -> {
            m1.player.setHealth(20);
            return m1.player.getHealth();
        });
        int rounds = d.get(() -> GunItem.loaded(k1.player.getMainHandItem()));
        for (int i = 0; i < 20; i++) {
            d.run(() -> {
                aim(k1, m1);
                fire(k1);
            });
            d.ticks(1);
        }
        int fired = rounds - d.get(() -> GunItem.loaded(k1.player.getMainHandItem()));
        float lost = health - d.get(() -> m1.player.getHealth());
        d.note("zırhlıya " + fired + " mermi " + lost + " can götürdü");
        d.check("cana işleyen mermiler zırhı yıpratmaz", () -> fired >= 8 && slots.stream().map(slot -> m1.player.getItemBySlot(slot).getDamageValue()).toList().equals(once));
        d.check("zırh merminin hasarını yine azaltır", lost > 0 && lost < fired * 0.8F);
        d.run(() -> {
            slots.forEach(slot -> m1.player.setItemSlot(slot, ItemStack.EMPTY));
            m1.player.setHealth(20);
        });
        // Roket: bir patlama parça başına en çok yüzde 1
        d.run(() -> {
            m1.wear(ModItems.HELMET.get(), slots.get(0));
            m1.vulnerable();
            com.cayadev.kulesavasi.gun.RpgRocketEntity rocket = com.cayadev.kulesavasi.gun.RpgRocketEntity.spawn(k1.player.level(), k1.player);
            m1.player.hurtServer(k1.player.level(), k1.player.level().damageSources().explosion(rocket, k1.player), 18);
            m1.vulnerable();
            m1.player.setHealth(20);
            m1.player.hurtServer(k1.player.level(), k1.player.level().damageSources().explosion(rocket, k1.player), 18);
            rocket.discard();
        });
        d.check("bir roket miğferi en çok yüzde 1 yıpratır", () -> m1.player.getItemBySlot(slots.get(0)).getDamageValue() == 4);
        d.run(() -> {
            m1.player.setItemSlot(slots.get(0), ItemStack.EMPTY);
            m1.player.setHealth(20);
        });
    }

    /** Kalkan kırıkken taramanın her mermisi işler, darbe sonrası koruma yutmaz. */
    private void everyBulletCounts() throws Exception {
        d.run(() -> {
            ready(k1, Gun.RIFLE, 3, 20);
            ready(m1, Gun.PISTOL, -3, 20);
            GameService.get().guns().setAds(k1.player, true);
        });
        d.waitFor("kalkan yeniden dolu", 700, () -> shield(m1) == BulletShield.FULL && m1.player.getHealth() == 20);
        breakShield(k1, m1, 200);
        float health = d.get(() -> m1.player.getHealth());
        int rounds = d.get(() -> GunItem.loaded(k1.player.getMainHandItem()));
        for (int i = 0; i < 18; i++) {
            d.run(() -> {
                aim(k1, m1);
                fire(k1);
            });
            d.ticks(1);
        }
        int fired = rounds - d.get(() -> GunItem.loaded(k1.player.getMainHandItem()));
        float lost = health - d.get(() -> m1.player.getHealth());
        d.note("18 tickte " + fired + " mermi, " + lost + " can");
        d.check("tüfek dakikada 660 atar", () -> fired >= 9 && fired <= 12);
        // Zırh mermi başına 1 canın çoğunu yer; darbe korumasına takılsaydı 18 tickte yalnız iki mermi işlerdi.
        d.check("kalkandan sonra her mermi can götürür", () -> lost >= fired * 0.25F);
        d.run(() -> {
            GameService.get().guns().setAds(k1.player, false);
            if (!st(m1).alive()) {
                m1.command(st(m1).dead() ? "kule canlan" : "kule vazgec");
            }
            m1.player.setHealth(20);
        });
        d.waitFor("m1 ayakta", 400, () -> st(m1).alive() && st(m1).protection() == 0);
    }

    /** Ağır silahtan sonra tabancaya geçen beklemez, pompalı yarım doldurma bedava değildir. */
    private void switching() throws Exception {
        d.run(() -> {
            ready(k1, Gun.SNIPER, 3, 20);
            fire(k1);
            k1.player.setItemInHand(InteractionHand.MAIN_HAND, Guns.loaded(Gun.PISTOL));
            fire(k1);
        });
        d.check("nişancıdan tabancaya geçince hemen ateş eder", () -> GunItem.loaded(k1.player.getMainHandItem()) == Gun.PISTOL.clip());
        d.run(() -> {
            ready(k1, Gun.SHOTGUN, 3, 20);
            GunItem.setState(k1.player.getMainHandItem(), GunItem.state(k1.player.getMainHandItem()).withAmmo(2, false));
        });
        int boxes = d.get(() -> clips(k1));
        d.run(() -> GameService.get().guns().reload(k1.player));
        d.waitFor("iki fişek", 60, () -> GunItem.loaded(k1.player.getMainHandItem()) == 4);
        d.run(() -> fire(k1));
        d.check("yarıda kesilen pompalı doldurması bir şarjör harcar", () -> clips(k1) == boxes - 1 && GunItem.loaded(k1.player.getMainHandItem()) == 3);
    }

    private void reloads() throws Exception {
        // Bir önceki silahın atış arası bitsin.
        d.ticks(45);
        d.run(() -> {
            ready(k1, Gun.PISTOL, 3, 20);
            GunItem.setState(k1.player.getMainHandItem(), GunItem.state(k1.player.getMainHandItem()).withAmmo(0, false));
            fire(k1);
        });
        int before = d.get(() -> clips(k1));
        d.ticks(14);
        d.check("boş silah hemen dolmaz", () -> GunItem.loaded(k1.player.getMainHandItem()) == 0);
        d.ticks(26);
        d.note("dolum: " + before + " -> " + d.get(() -> clips(k1) + ", " + GunItem.loaded(k1.player.getMainHandItem())));
        d.check("boş silah bir şarjörle dolar", () -> GunItem.loaded(k1.player.getMainHandItem()) == Gun.PISTOL.clip() && clips(k1) == before - 1);
    }

    private void specials() throws Exception {
        d.run(() -> {
            ready(k1, Gun.PISTOL, 5, 20);
            k1.player.setYRot(0);
            GameService.get().guns().special(k1.player);
        });
        d.check("tabancanın özel atışı ileri atar", () -> k1.player.getDeltaMovement().z > 1);
        d.run(() -> {
            k1.player.setDeltaMovement(0, 0, 0);
            GameService.get().guns().special(k1.player);
        });
        d.check("özel atış 25 saniye bekler", () -> k1.player.getDeltaMovement().z == 0);
        d.run(() -> ready(m1, Gun.SHOTGUN, -3, 20));
        d.run(() -> ready(k1, Gun.PISTOL, 3, 20));
        d.waitFor("kırmızının kalkanı", 500, () -> shield(k1) == BulletShield.FULL);
        int ticks = breakShield(m1, k1, 140);
        d.note("pompalı " + ticks + " tickte kırdı");
        d.check("pompalı yakında hızla kırar", ticks >= 10 && ticks <= 84);
        d.run(() -> {
            ready(k1, Gun.SNIPER, 20, 20);
            ready(m1, Gun.PISTOL, -20, 20);
        });
        d.waitFor("mavinin kalkanı", 500, () -> shield(m1) == BulletShield.FULL);
        d.run(() -> {
            GameService.get().guns().setAds(k1.player, true);
            GameService.get().guns().special(k1.player);
        });
        d.ticks(15);
        d.run(() -> {
            aim(k1, m1);
            fire(k1);
        });
        d.ticks(110);
        d.check("nişancının özel atışı 10 saniye işaretler", () -> shield(m1) < 50 && GameService.get().guns().marked(TeamColor.RED, Bot.id(m1.name)));
        d.run(() -> GameService.get().guns().setAds(k1.player, false));
    }

    private void rack() throws Exception {
        BlockPos rack = d.get(() -> Posts.pos(m().team(TeamColor.RED), PostKind.AMMO));
        d.waitFor("raf dolar", 200, () -> st(k2).rack() == 3 && st(m2).rack() == 3);
        int before = d.get(() -> clips(k2));
        d.run(() -> {
            k2.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            k2.at(rack.getX() + 1.5, rack.getY(), rack.getZ() + 0.5);
            k2.use(rack, Direction.UP);
            m2.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            m2.at(rack.getX() - 0.5, rack.getY(), rack.getZ() + 0.5);
            m2.use(rack, Direction.UP);
        });
        d.check("raf kişi başı en çok üç şarjör verir, rakibe vermez", () -> clips(k2) == before + 3 && st(m2).rack() == 3);
        int kills = d.get(() -> clips(k1));
        d.run(() -> {
            m().rules().clipEvery = 6000;
            k1.at(ox - 24, G + 1, 40);
            m2.at(ox - 25, G + 1, 40);
            m2.vulnerable();
            m2.player.hurtServer(GameService.get().arena(), GameService.get().arena().damageSources().playerAttack(k1.player), 1000);
        });
        d.ticks(3);
        d.check("rakip öldüren bir şarjör kazanır", () -> st(m2).dead() && clips(k1) == kills + 1);
    }
}
