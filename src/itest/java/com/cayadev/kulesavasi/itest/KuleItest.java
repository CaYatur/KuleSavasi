package com.cayadev.kulesavasi.itest;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.game.ModAttachments;
import com.cayadev.kulesavasi.item.ModItems;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Team;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/** Sahte oyuncularla baştan sona maç: "mac" yarıda çöker, "devam" kaldığı yerden sürdürür. */
@Mod("kulesavasi_itest")
public final class KuleItest {
    private static final int G = 40;

    private Driver d;
    private Bot k1;
    private Bot k2;
    private Bot m1;
    private Bot m2;

    public KuleItest() {
        String part = System.getProperty("kulesavasi.itest", "");
        if (Set.of("mac", "devam", "savas", "cok", "komut", "gosteri", "istemci", "vitrin").contains(part)) {
            NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> {
                d = new Driver(event.getServer());
                NeoForge.EVENT_BUS.register(d);
                k1 = new Bot(event.getServer(), "kirmizi1");
                k2 = new Bot(event.getServer(), "kirmizi2");
                m1 = new Bot(event.getServer(), "mavi1");
                m2 = new Bot(event.getServer(), "mavi2");
                // Gösteri raunt sonu akışını yarım dakika uzatır; kendi denemesi dışında kapalıdır.
                com.cayadev.kulesavasi.KuleConfig.SHOW_ENABLED.set(false);
                d.start(switch (part) {
                    case "mac" -> driver -> match();
                    case "devam" -> driver -> resume();
                    case "savas" -> driver -> battles(true);
                    case "cok" -> driver -> battles(false);
                    case "komut" -> driver -> new CommandBattle(d, k1, k2, m1, m2).run();
                    case "gosteri" -> driver -> show();
                    case "vitrin" -> driver -> new Showcase(d).run();
                    default -> driver -> client();
                });
            });
        }
    }

    private Match m() {
        return GameService.get().match();
    }

    private ServerLevel a() {
        return GameService.get().arena();
    }

    private Block block(int x, int y, int z) {
        return a().getBlockState(new BlockPos(x, y, z)).getBlock();
    }

    /** Kurallara takılmadan blok koyar. */
    private void put(int x, int y, int z, BlockState state) {
        com.cayadev.kulesavasi.rules.Context.asSystem(() -> a().setBlockAndUpdate(new BlockPos(x, y, z), state));
    }

    private static BlockPos p(int x, int y, int z) {
        return new BlockPos(x, y, z);
    }

    private void show() throws Exception {
        d.run(() -> List.of(k1, k2, m1, m2).forEach(Bot::join));
        d.ticks(5);
        d.run(() -> {
            k1.command("kule takim katil kirmizi");
            k2.command("kule takim katil kirmizi");
            m1.command("kule takim katil mavi");
            m2.command("kule takim katil mavi");
        });
        new ShowBattle(d, k1, k2, m1, m2).run();
    }

    private void match() throws Exception {
        d.run(() -> List.of(k1, k2, m1, m2).forEach(Bot::join));
        d.ticks(5);
        freePlay();
        d.run(() -> {
            k1.player.getInventory().setItem(3, new ItemStack(Items.DIAMOND, 7));
            k1.command("kule arena kur 2");
        });
        d.check("yetkisiz oyuncu arena kuramaz", () -> m() == null);
        d.run(() -> {
            k1.command("kule takim katil kirmizi");
            k2.command("kule takim katil red");
            m1.command("kule takim katil mavi");
            m2.command("kule takim katil mavi");
        });
        d.check("takımlar dolu", () -> GameService.get().state().roster().find("mavi").members().size() == 2);

        d.slowest = 0;
        long started = System.nanoTime();
        d.console("kule arena kur 2 orta");
        d.waitFor("arena", 2400, () -> m() != null && m().arenaReady());
        d.note("arena " + (System.nanoTime() - started) / 1_000_000 + " ms'de kuruldu, en uzun tick " + d.slowest / 1_000_000 + " ms");
        d.check("arena geometrisi", () -> block(83, 104, 40) == Blocks.BEDROCK && block(-84, -60, -1) == Blocks.BEDROCK && block(30, 104, 83) == Blocks.BEDROCK
                && block(0, 136, 82) != Blocks.AIR && block(-1, 41, 0) != Blocks.AIR && block(1, 41, 10) == Blocks.AIR
                && block(50, G, 30) == Blocks.GRASS_BLOCK && block(50, -60, 30) == Blocks.STONE && block(50, -61, 30) == Blocks.BEDROCK
                && block(32, G, 40) == Blocks.CONCRETE.red() && block(-33, G, 40) == Blocks.CONCRETE.blue());

        d.run(() -> k1.command("kule basla"));
        d.check("yetkisiz oyuncu başlatamaz", () -> m().phase() == Phase.LOBBY);
        d.console("kule basla");
        d.ticks(3);
        d.check("yapım başladı", () -> m().phase() == Phase.BUILD);
        d.check("oyuncular kendi alanında, yaratıcı modda, eşyasız", () -> k1.player.level() == a() && k1.player.isCreative() && k1.player.getX() > 16
                && m1.player.getX() < -17 && k1.player.getInventory().isEmpty() && k1.player.hasData(ModAttachments.OUTSIDE));
        hiding();
        buildRules();
        bans();
        restoring();
        toBattle();
        veil();
        fairPlay();
        battleRules();
        fight();
        secondRound();
        explosions();

        // Çökmeden önceki durum
        d.run(() -> {
            k1.at(30, G + 1, 30);
            k1.player.getInventory().setItem(5, new ItemStack(Items.EMERALD, 11));
            k1.player.setHealth(13);
            m1.player.hurtServer(a(), a().damageSources().playerAttack(k1.player), 1000);
        });
        d.ticks(3);
        d.check("çökmeden önce mavi1 ölü", () -> !m().player(Bot.id("mavi1")).alive());
        d.run(() -> d.server.saveEverything(true, true, true));
        d.finish(true);
    }

    /**
     * Maç kurulmadan, dünyada silah denemesi. 0.10.0'da burada başlayan doldurma hiç bitmiyordu; o andan sonra oyuncunun
     * bütün atışları sayılmıyor, duvarda iz çıkmıyor, cam kırılmıyor, ancak çıkıp girince düzeliyordu.
     */
    private void freePlay() throws Exception {
        d.check("denemede maç yok", () -> m() == null);
        d.run(() -> k1.player.getInventory().clearContent());
        d.console("give kirmizi1 kulesavasi:gun_hm9");
        d.check("/give yeni kimlikle silah verir", () -> k1.player.getInventory().countItem(ModItems.gun(com.cayadev.kulesavasi.core.gun.Gun.HM9)) == 1);
        // 0.10.2 öncesinin kimlikleri (OldIds)
        d.console("give kirmizi1 kulesavasi:gun_mp5[kulesavasi:gun_state={loaded:5,optic:\"acog_2x\"}]");
        d.check("/give eski kimliği de anlar, nişangâhı korur", () -> k1.player.getInventory().countItem(ModItems.gun(com.cayadev.kulesavasi.core.gun.Gun.HM9)) == 2
                && java.util.stream.IntStream.range(0, 36).mapToObj(k1.player.getInventory()::getItem)
                .anyMatch(stack -> com.cayadev.kulesavasi.gun.GunItem.of(stack) != null && com.cayadev.kulesavasi.gun.GunItem.state(stack).optic()
                        == com.cayadev.kulesavasi.core.gun.Attachment.Optic.SCOPE_2X && com.cayadev.kulesavasi.gun.GunItem.state(stack).loaded() == 5));
        d.run(() -> k1.player.getInventory().clearContent());
        BlockPos feet = d.get(() -> k1.player.blockPosition().atY(150));
        BlockPos glass = feet.offset(0, 1, 4);
        d.run(() -> {
            ServerLevel world = k1.player.level();
            for (int x = -2; x <= 2; x++) {
                for (int y = -1; y <= 3; y++) {
                    world.setBlockAndUpdate(feet.offset(x, y, 7), Blocks.STONE.defaultBlockState());
                }
            }
            world.setBlockAndUpdate(feet.below(), Blocks.STONE.defaultBlockState());
            k1.at(feet.getX(), feet.getY(), feet.getZ());
            k1.player.getInventory().setItem(8, new ItemStack(ModItems.INFINITE_AMMO.get()));
            k1.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, com.cayadev.kulesavasi.gun.Guns.loaded(com.cayadev.kulesavasi.core.gun.Gun.BARON));
        });
        d.ticks(3);
        fireAt(glass);
        d.check("maç yokken silah ateş eder", () -> rounds() == 7);
        d.run(() -> GameService.get().guns().reload(k1.player));
        d.ticks(50);
        d.check("sınırsız cephanede yarım şarjör dolar", () -> rounds() == 8);
        for (int i = 0; i < 9; i++) {
            fireAt(glass);
            d.ticks(6);
        }
        d.check("şarjör boşalır", () -> rounds() == 0);
        d.ticks(60);
        d.check("boş silah kendiliğinden dolar", () -> rounds() == 7);
        d.run(() -> {
            k1.player.level().setBlockAndUpdate(glass, Blocks.GLASS.defaultBlockState());
            k1.heard.clear();
        });
        fireAt(glass);
        d.ticks(6);
        fireAt(glass);
        d.ticks(2);
        d.check("doldurduktan sonra cam kırılır", () -> k1.player.level().getBlockState(glass).isAir());
        d.check("doldurduktan sonra duvarda iz çıkar", () -> k1.heard.stream().anyMatch(packet -> packet instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket custom
                && custom.payload() instanceof com.cayadev.kulesavasi.net.CombatEventPayload event && event.kind() == com.cayadev.kulesavasi.net.CombatEventPayload.KIND_BULLET_HOLE));
        // Doldururken silah değiştirmek de kilitlemez.
        d.run(() -> {
            GameService.get().guns().reload(k1.player);
            k1.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, com.cayadev.kulesavasi.gun.Guns.loaded(com.cayadev.kulesavasi.core.gun.Gun.RIFLE));
        });
        int before = d.get(this::rounds);
        fireAt(glass);
        d.check("doldururken değişen silah hemen atar", () -> rounds() == before - 1);
        d.run(() -> k1.player.getInventory().clearContent());
    }

    private int rounds() {
        return com.cayadev.kulesavasi.gun.GunItem.loaded(k1.player.getMainHandItem());
    }

    private void fireAt(BlockPos target) {
        d.run(() -> {
            k1.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(target));
            GameService.get().guns().shoot(k1.player);
        });
    }

    /** Yapımda rakibin bilgisayarına hiçbir şey gitmez. */
    private void hiding() throws Exception {
        d.ticks(80);
        d.check("rakip alanın parçası gönderilmez", () -> k1.sees(-46, G, 40) == null && k1.sees(-33, G, 40) == null && m1.sees(46, G, 40) == null && m1.sees(82, G, 5) == null);
        d.check("kendi alanı ve şerit gönderilir", () -> k1.sees(46, G, 40) != null && k1.sees(5, G, 40) != null && m1.sees(-46, G, 40) != null);
        d.run(() -> {
            for (Bot bot : List.of(k1, k2, m1, m2)) {
                bot.heard.clear();
            }
            put(-46, G + 1, 30, Blocks.GOLD_BLOCK.defaultBlockState());
            a().playSound(null, p(-46, G + 1, 30), net.minecraft.sounds.SoundEvents.ANVIL_LAND, net.minecraft.sounds.SoundSource.BLOCKS, 4, 1);
            a().sendParticles(net.minecraft.core.particles.ParticleTypes.FLAME, -46, G + 2, 30, 5, 0, 0, 0, 0);
        });
        d.ticks(30);
        d.check("rakip taraftan ses, parçacık ve oyuncu gelmez", () -> k1.heard.stream().noneMatch(KuleItest.this::fromBlue) && m1.heard.stream().anyMatch(KuleItest.this::fromBlue));
    }

    private boolean fromBlue(net.minecraft.network.protocol.Packet<?> packet) {
        return packet instanceof net.minecraft.network.protocol.game.ClientboundSoundPacket sound && sound.getX() < -32
                || packet instanceof net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket particles && particles.x() < -32
                || packet instanceof net.minecraft.network.protocol.game.ClientboundAddEntityPacket entity && entity.getX() < -32;
    }

    private void bans() throws Exception {
        d.run(() -> {
            var inventory = k1.player.getInventory();
            List<net.minecraft.world.item.Item> items = List.of(Items.ENDER_PEARL, Items.CHORUS_FRUIT, Items.ELYTRA, Items.TOTEM_OF_UNDYING, Items.MACE, Items.BEDROCK,
                    Items.END_CRYSTAL, Items.DIAMOND_CHESTPLATE, Items.ENCHANTED_GOLDEN_APPLE);
            for (int i = 0; i < items.size(); i++) {
                inventory.setItem(i, new ItemStack(items.get(i)));
            }
            inventory.setItem(10, new ItemStack(Items.GOLDEN_APPLE, 5));
            ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
            sword.enchant(a().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                    .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS), 200);
            inventory.setItem(11, sword);
        });
        d.ticks(8);
        d.check("yasak eşyalar envanterden alınır, altın elma kalır", () -> {
            for (int i = 0; i < 9; i++) {
                if (!k1.player.getInventory().getItem(i).isEmpty()) {
                    return false;
                }
            }
            return k1.player.getInventory().getItem(10).getCount() == 5 && k1.player.getInventory().getItem(11).isEmpty();
        });
        d.run(() -> k1.at(25, G + 1, 25));
        d.check("katman kayası konmaz", () -> !k1.places(Items.BEDROCK, p(26, G + 1, 25)));
        d.check("end kristali, ender incisi ve wither dünyaya giremez", () -> !a().addFreshEntity(new net.minecraft.world.entity.boss.enderdragon.EndCrystal(a(), 25, G + 2, 25))
                && a().getEntitiesOfClass(net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl.class, new AABB(p(25, G, 25)).inflate(20)).isEmpty());
        // Sandıktaki kutunun içinde elytra
        d.run(() -> {
            put(45, G + 1, 45, Blocks.CHEST.defaultBlockState());
            ItemStack box = new ItemStack(Items.SHULKER_BOX);
            box.set(DataComponents.CONTAINER, net.minecraft.world.item.component.ItemContainerContents.fromItems(List.of(new ItemStack(Items.ELYTRA))));
            ((ChestBlockEntity) a().getBlockEntity(p(45, G + 1, 45))).setItem(4, box);
            List.of(k1, k2, m1, m2).forEach(bot -> bot.command("kule hazir"));
        });
        d.ticks(5);
        d.check("kontrol kutunun içindeki yasak eşyayı bulur, yalnız o takım yapıma döner", () -> m().phase() == Phase.BUILD && !m().teamReady(TeamColor.RED) && m().teamReady(TeamColor.BLUE));
        d.run(() -> {
            m1.command("kule hazir iptal");
            m2.command("kule hazir iptal");
        });
        smuggling();
        // Sorulan eşya
        d.run(() -> k1.command("kule sor minecraft:mace"));
        d.check("yasak eşya rakibe sorulur", () -> m().votes().size() == 1);
        d.run(() -> m2.command("kule oy evet"));
        d.run(() -> k1.player.getInventory().setItem(0, new ItemStack(Items.MACE)));
        d.ticks(8);
        d.check("kabul edilince bu maçta serbest", () -> m().askedItems().contains("minecraft:mace") && k1.player.getInventory().getItem(0).is(Items.MACE));
        d.run(() -> {
            m().askedItems().clear();
            k1.player.getInventory().clearContent();
        });
        d.console("kule yasak mace ac");
        d.run(() -> k1.player.getInventory().setItem(0, new ItemStack(Items.MACE)));
        d.ticks(8);
        d.check("topuz ayardan açılınca çalışır", () -> k1.player.getInventory().getItem(0).is(Items.MACE));
        d.console("kule yasak mace kapat");
        d.ticks(8);
        d.check("kapatılınca alınır", () -> k1.player.getInventory().getItem(0).isEmpty());
    }

    private int onGround(net.minecraft.world.item.Item item) {
        return a().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(p(30, G + 1, 30)).inflate(24), one -> one.getItem().is(item)).size();
    }

    private void toss(net.minecraft.world.item.ItemStack stack) {
        var item = new net.minecraft.world.entity.item.ItemEntity(a(), 30.5, G + 1.5, 30.5, stack);
        item.setThrower(k1.player);
        item.setPickUpDelay(600);
        a().addFreshEntity(item);
    }

    /** Yasaklı eşyayı envanter dışında saklama yolları. */
    private void smuggling() throws Exception {
        d.run(() -> {
            k1.at(30, G + 1, 30);
            toss(new ItemStack(Items.MACE));
            toss(new ItemStack(ModItems.gun(com.cayadev.kulesavasi.core.gun.Gun.RIFLE)));
            toss(new ItemStack(Items.TOTEM_OF_UNDYING));
            toss(new ItemStack(Items.DIAMOND, 3));
        });
        d.ticks(2);
        d.check("yere atılan yasaklı eşya kaybolur, elmas kalır", () -> onGround(Items.MACE) == 0 && onGround(ModItems.gun(com.cayadev.kulesavasi.core.gun.Gun.RIFLE)) == 0
                && onGround(Items.TOTEM_OF_UNDYING) == 0 && onGround(Items.DIAMOND) == 1);
        d.run(() -> {
            ItemStack box = new ItemStack(Items.SHULKER_BOX);
            box.set(DataComponents.CONTAINER, net.minecraft.world.item.component.ItemContainerContents.fromItems(List.of(new ItemStack(Items.ELYTRA), new ItemStack(Items.EMERALD, 5))));
            toss(box);
        });
        d.ticks(2);
        d.check("yerdeki kutunun yalnız yasak içeriği çıkar", () -> {
            var found = a().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(p(30, G + 1, 30)).inflate(24), one -> one.getItem().is(Items.SHULKER_BOX));
            String inside = found.isEmpty() ? "" : ItemStack.CODEC.encodeStart(a().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), found.getFirst().getItem()).result().orElseThrow().toString();
            return found.size() == 1 && inside.contains("emerald") && !inside.contains("elytra");
        });
        // Sınırsız Cephane deneme eşyasıdır: yaratıcı menüden alınsa da maçta durmaz ve etki etmez.
        d.run(() -> k1.player.getInventory().setItem(7, new ItemStack(ModItems.INFINITE_AMMO.get())));
        d.check("sınırsız cephane maçta etkisizdir", () -> !com.cayadev.kulesavasi.gun.Guns.hasInfiniteAmmo(k1.player));
        d.ticks(8);
        d.check("sınırsız cephane yaratıcı oyuncudan da alınır", () -> k1.player.isCreative() && k1.player.getInventory().getItem(7).isEmpty());
        // Kural maç içinde değişirse yerde kalan da silinir ve alınamaz.
        d.console("kule yasak mace ac");
        d.run(() -> toss(new ItemStack(Items.MACE)));
        d.ticks(2);
        d.check("izinliyken yerde durur", () -> onGround(Items.MACE) == 1);
        d.console("kule yasak mace kapat");
        d.run(() -> {
            var item = a().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(p(30, G + 1, 30)).inflate(24), one -> one.getItem().is(Items.MACE)).getFirst();
            item.setNoPickUpDelay();
            k1.player.getInventory().clearContent();
            item.playerTouch(k1.player);
        });
        d.check("yasaklanan eşya yerden alınamaz", () -> onGround(Items.MACE) == 0 && k1.player.getInventory().countItem(Items.MACE) == 0);
        // Hazır kontrolünden sonra saklanan
        d.run(() -> {
            put(41, G + 1, 41, Blocks.BARREL.defaultBlockState());
            put(43, G + 1, 41, Blocks.DROPPER.defaultBlockState());
            ItemStack bundle = new ItemStack(Items.BUNDLE);
            var barrel = (net.minecraft.world.Container) a().getBlockEntity(p(41, G + 1, 41));
            barrel.setItem(0, new ItemStack(Items.MACE));
            barrel.setItem(1, new ItemStack(Items.GOLDEN_APPLE, 4));
            barrel.setItem(2, bundle);
            // Raf sınırını delecek savaş malları
            barrel.setItem(5, new ItemStack(ModItems.CLIP.get(), 16));
            barrel.setItem(6, new ItemStack(ModItems.RK7_ROCKET.get()));
            barrel.setItem(7, new ItemStack(ModItems.FRAG_GRENADE.get()));
            barrel.setItem(8, new ItemStack(ModItems.gun(com.cayadev.kulesavasi.core.gun.Gun.SNIPER)));
            ((net.minecraft.world.Container) a().getBlockEntity(p(43, G + 1, 41))).setItem(3, new ItemStack(ModItems.INFINITE_AMMO.get()));
            var stand = new net.minecraft.world.entity.decoration.ArmorStand(a(), 45.5, G + 1, 41.5);
            stand.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
            stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            a().addFreshEntity(stand);
            k1.player.getEnderChestInventory().setItem(5, new ItemStack(Items.TOTEM_OF_UNDYING));
            k1.player.getEnderChestInventory().setItem(6, new ItemStack(Items.EMERALD));
        });
        d.ticks(8);
        d.check("ender sandığındaki yasaklı eşya çıkar, zümrüt kalır", () -> k1.player.getEnderChestInventory().getItem(5).isEmpty() && k1.player.getEnderChestInventory().getItem(6).is(Items.EMERALD));
        d.run(() -> com.cayadev.kulesavasi.rules.Sweep.stored(a(), m(), m().team(TeamColor.RED)));
        d.check("fıçı, düşenek ve askıdaki yasaklı eşya çıkar, izinli kalır", () -> {
            var barrel = (net.minecraft.world.Container) a().getBlockEntity(p(41, G + 1, 41));
            var stands = a().getEntitiesOfClass(net.minecraft.world.entity.decoration.ArmorStand.class, new AABB(p(45, G + 1, 41)).inflate(2));
            for (int i = 5; i <= 8; i++) {
                if (!barrel.getItem(i).isEmpty()) {
                    return false;
                }
            }
            return barrel.getItem(0).isEmpty() && barrel.getItem(1).getCount() == 4 && barrel.getItem(2).is(Items.BUNDLE)
                    && ((net.minecraft.world.Container) a().getBlockEntity(p(43, G + 1, 41))).getItem(3).isEmpty()
                    && stands.size() == 1 && stands.getFirst().getItemBySlot(EquipmentSlot.CHEST).isEmpty() && stands.getFirst().getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET);
        });
        d.run(() -> {
            put(41, G + 1, 41, Blocks.AIR.defaultBlockState());
            put(43, G + 1, 41, Blocks.AIR.defaultBlockState());
            for (var one : a().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new AABB(p(38, G + 1, 38)).inflate(24), one -> !(one instanceof net.minecraft.world.entity.player.Player))) {
                if (one instanceof net.minecraft.world.entity.item.ItemEntity || one instanceof net.minecraft.world.entity.decoration.ArmorStand) {
                    one.discard();
                }
            }
            k1.player.getInventory().clearContent();
            k1.player.getEnderChestInventory().clearContent();
        });
    }

    private String newest(String reason) {
        return GameService.get().backupsOfMatch().stream().filter(index -> index.reason.equals(reason)).findFirst().map(index -> index.name).orElse("");
    }

    private void restoring() throws Exception {
        d.run(() -> {
            // Kutuyu temizle, işaret koy
            ChestBlockEntity chest = (ChestBlockEntity) a().getBlockEntity(p(45, G + 1, 45));
            chest.setItem(4, new ItemStack(Items.BREAD, 7));
            put(46, G + 5, 46, Blocks.OBSIDIAN.defaultBlockState());
            put(47, -30, 47, Blocks.OAK_SIGN.defaultBlockState());
            put(-40, G + 5, 40, Blocks.OBSIDIAN.defaultBlockState());
        });
        d.slowest = 0;
        d.console("kule yedek al");
        d.waitFor("yedek", 400, () -> !newest("elle").isEmpty());
        d.note("yedek anındaki en uzun tick " + d.slowest / 1_000_000 + " ms");
        String name = d.get(() -> newest("elle"));
        d.run(() -> {
            ((ChestBlockEntity) a().getBlockEntity(p(45, G + 1, 45))).clearContent();
            put(46, G + 5, 46, Blocks.AIR.defaultBlockState());
            put(47, -30, 47, Blocks.STONE.defaultBlockState());
            put(48, G + 1, 48, Blocks.TNT.defaultBlockState());
            put(-40, G + 5, 40, Blocks.AIR.defaultBlockState());
        });
        d.console("kule yedek yukle " + name + " kirmizi");
        d.check("geri yükleme bütün takımlara sorulur", () -> m().votes().size() == 1 && m().votes().getFirst().asked().size() == 2);
        d.run(() -> k1.command("kule oy evet"));
        d.check("bir takım yetmez", () -> m().votes().size() == 1 && !GameService.get().backups().busy());
        d.run(() -> m1.command("kule oy evet"));
        d.waitFor("geri yükleme", 1200, () -> !GameService.get().backups().busy() && block(46, G + 5, 46) == Blocks.OBSIDIAN);
        d.check("takım alanı blokları ve sandığıyla geri gelir", () -> block(47, -30, 47) == Blocks.OAK_SIGN && block(48, G + 1, 48) == Blocks.AIR
                && a().getBlockEntity(p(45, G + 1, 45)) instanceof ChestBlockEntity chest && chest.getItem(4).getCount() == 7);
        d.check("öteki takımın alanına dokunulmaz", () -> block(-40, G + 5, 40) == Blocks.AIR);
        d.check("geri yüklemeden önceki hâl de yedeklenir", () -> !newest("geri-yukleme-oncesi").isEmpty());
        d.run(() -> {
            k1.at(33, G + 1, 33);
            k1.player.getInventory().setItem(2, new ItemStack(Items.APPLE, 3));
        });
        d.console("kule yedek yukle " + newestNow("geri-yukleme-oncesi"));
        d.run(() -> List.of(k1, m1).forEach(bot -> bot.command("kule oy evet")));
        d.waitFor("bütün arena", 1200, () -> !GameService.get().backups().busy() && block(48, G + 1, 48) == Blocks.TNT);
        d.check("bütün arena geri gelince oyuncular da o ana döner", () -> k1.player.getInventory().getItem(2).isEmpty() && k1.player.distanceToSqr(33.5, G + 1, 33.5) > 4
                && m().phase() == Phase.BUILD && k1.player.isCreative());
        d.run(() -> put(48, G + 1, 48, Blocks.AIR.defaultBlockState()));
    }

    private String newestNow(String reason) {
        return d.get(() -> newest(reason));
    }

    private void veil() throws Exception {
        d.waitFor("rakip alan görünür", 200, () -> k1.sees(-30, G, 40) != null && m1.sees(30, G, 40) != null);
        d.run(() -> {
            for (int x = -52; x <= -48; x++) {
                for (int y = 1; y <= 5; y++) {
                    for (int z = 48; z <= 52; z++) {
                        put(x, G + y, z, Blocks.OBSIDIAN.defaultBlockState());
                    }
                }
            }
            put(-50, G + 3, 50, Blocks.DIAMOND_BLOCK.defaultBlockState());
        });
        d.ticks(5);
        d.check("kapalı blok rakibe taş görünür, sahibine gerçeği", () -> k1.sees(-50, G + 3, 50).is(Blocks.STONE) && m1.sees(-50, G + 3, 50).is(Blocks.DIAMOND_BLOCK)
                && k1.sees(-52, G + 3, 50).is(Blocks.OBSIDIAN));
        d.run(() -> {
            k1.view.remove(net.minecraft.world.level.ChunkPos.pack(-50 >> 4, 50 >> 4));
            k1.player.connection.chunkSender.markChunkPendingToSend(a().getChunk(-50 >> 4, 50 >> 4));
        });
        d.waitFor("parça yeniden gelir", 100, () -> k1.sees(-50, G + 3, 50) != null);
        d.check("parça bütün gelince de kapalı blok taş görünür", () -> k1.sees(-50, G + 3, 50).is(Blocks.STONE) && k1.sees(-52, G + 3, 50).is(Blocks.OBSIDIAN));
        d.run(() -> {
            put(-52, G + 3, 50, Blocks.AIR.defaultBlockState());
            put(-51, G + 3, 50, Blocks.AIR.defaultBlockState());
        });
        d.ticks(5);
        d.check("önü açılınca gerçeği gelir", () -> k1.sees(-50, G + 3, 50).is(Blocks.DIAMOND_BLOCK) && k1.sees(-51, G + 3, 50).isAir());
        d.note("kapalı blok gizleme: " + com.cayadev.kulesavasi.game.Veil.prepared + " parça, parça başına "
                + com.cayadev.kulesavasi.game.Veil.spent / Math.max(1, com.cayadev.kulesavasi.game.Veil.prepared) / 1000 + " mikrosaniye");
    }

    private void fairPlay() throws Exception {
        d.run(() -> {
            d.server.getPlayerList().op(new net.minecraft.server.players.NameAndId(k2.profile));
            k2.command("gamemode creative");
            k2.command("give @s minecraft:diamond 5");
            k2.command("minecraft:tp @s -30 60 40");
        });
        d.ticks(2);
        d.check("savaşta yetkili oyuncu da hile komutu kullanamaz", () -> !k2.player.isCreative() && k2.player.getInventory().countItem(Items.DIAMOND) == 0 && k2.player.getX() > 16);
        int before = d.get(() -> GameService.get().log().entries().size());
        d.console("give kirmizi2 minecraft:apple 1");
        d.check("konsol komutu herkesin gördüğü kayda geçer", () -> GameService.get().log().entries().size() == before + 1
                && GameService.get().log().entries().getLast().team() == null && k2.player.getInventory().countItem(Items.APPLE) == 1);
        d.run(() -> {
            k2.player.getInventory().clearContent();
            d.server.getPlayerList().deop(new net.minecraft.server.players.NameAndId(k2.profile));
        });
        d.check("ihlali yalnız kendi takımı görür", () -> GameService.get().log().visible(TeamColor.RED, false).stream().anyMatch(entry -> entry.kind() == com.cayadev.kulesavasi.game.MatchLog.Kind.VIOLATION)
                && GameService.get().log().visible(TeamColor.BLUE, false).stream().noneMatch(entry -> entry.kind() == com.cayadev.kulesavasi.game.MatchLog.Kind.VIOLATION && entry.team() == TeamColor.RED));
        d.console("kule yasak mace ac");
        d.check("savaşta yasaklar kilitli", () -> GameService.get().state().bans().banned("minecraft:mace"));
        d.run(() -> {
            put(5, G + 1, 5, Blocks.RESPAWN_ANCHOR.defaultBlockState().setValue(net.minecraft.world.level.block.RespawnAnchorBlock.CHARGE, 4));
            put(6, G + 1, 5, Blocks.DIRT.defaultBlockState());
            k1.at(5, G + 1, 7);
            k1.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            k1.use(p(5, G + 1, 5), Direction.UP);
        });
        d.ticks(3);
        d.check("canlanma çapası patlamaz", () -> block(6, G + 1, 5) == Blocks.DIRT);
        d.run(() -> k1.at(40, G + 2, 20));
        d.ticks(2);
    }

    private void buildRules() throws Exception {
        d.run(() -> {
            k1.at(36, G + 1, 40);
            m1.at(-36, G + 1, 40);
        });
        d.check("kendi alanına koyar", () -> k1.places(Items.STONE, p(34, G + 1, 40)));
        d.check("kendi alanında kırar", () -> k1.breaks(p(34, G + 1, 40)));
        d.check("yapımda şeride koyamaz", () -> !k1.places(Items.STONE, p(31, G + 1, 40)));
        d.check("yapımda şeridi kazamaz", () -> !k1.breaks(p(31, G, 40)));
        d.check("orta duvarı kıramaz", () -> !k1.breaks(p(0, G + 1, 40)));
        d.check("dış duvarı kıramaz", () -> !k1.breaks(p(83, G + 1, 40)));
        d.check("tabanı kıramaz", () -> !k1.breaks(p(46, -61, 40)));
        d.check("en üst sıraya koyar, üstüne koyamaz", () -> {
            put(36, 103, 40, Blocks.STONE.defaultBlockState());
            return k1.places(Items.STONE, p(36, 104, 40)) && !k1.places(Items.STONE, p(36, 105, 40));
        });
        d.check("başlangıç sandığı yapımda kırılmaz", () -> {
            int[] c = m().player(k1.player.getUUID()).kitChest();
            return block(c[0], c[1], c[2]) == Blocks.CHEST && !k1.breaks(p(c[0], c[1], c[2])) && block(c[0], c[1], c[2]) == Blocks.CHEST;
        });
        // 0.8.0: yapımda yalnızca rakip alan, uçuş tavanı üstü ve boşluk engellenir
        for (int[] spot : new int[][] {{-46, G + 1, 40}, {46, 132, 40}, {46, -65, 40}}) {
            d.run(() -> k1.at(36, G + 1, 40));
            d.ticks(2);
            d.run(() -> k1.at(spot[0], spot[1], spot[2]));
            d.ticks(2);
            d.check("yapımda yasak yere geçen geri alınır " + spot[0] + "," + spot[1] + "," + spot[2],
                    () -> Math.abs(k1.player.getX() - 36.5) < 1 && Math.abs(k1.player.getZ() - 40.5) < 1);
        }
        // Su kendi alanından çıkmaz
        d.run(() -> put(33, G + 1, 60, Blocks.WATER.defaultBlockState()));
        // Piston şeride itemez
        d.run(() -> {
            put(33, G + 1, 50, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.WEST));
            put(32, G + 1, 50, Blocks.GOLD_BLOCK.defaultBlockState());
            put(34, G + 1, 50, Blocks.REDSTONE_BLOCK.defaultBlockState());
        });
        // TNT yalnız kendi alanını kırar
        d.run(() -> tnt(k1, 32.5, G + 1, 70.5, 10));
        d.ticks(60);
        d.check("yapımda su şeride akmaz", () -> block(32, G + 1, 60) == Blocks.WATER && block(31, G + 1, 60) == Blocks.AIR);
        d.check("yapımda piston şeride itmez", () -> block(32, G + 1, 50) == Blocks.GOLD_BLOCK && block(31, G + 1, 50) == Blocks.AIR);
        d.check("yapımda TNT yalnız kendi alanını kırar", () -> block(33, G, 70) == Blocks.AIR && block(31, G, 70) == Blocks.GRASS_BLOCK && block(30, G, 70) == Blocks.GRASS_BLOCK);
        d.run(() -> {
            k1.at(40, G + 1, 20);
            k1.command("kule sandik");
            k1.command("kule dogus");
        });
        d.check("sandık taşınır, eskisi kalkar", () -> block(40, G + 1, 20) == Blocks.CHEST);
        d.check("doğma yeri seçilir", () -> m().team(TeamColor.RED).spawn()[0] == 40);
    }

    private void toBattle() throws Exception {
        d.run(() -> List.of(k1, k2, m1).forEach(bot -> bot.command("kule hazir")));
        d.check("bir kişi eksikken başlamaz", () -> m().phase() == Phase.BUILD);
        d.run(() -> m2.command("kule hazir"));
        d.check("herkes hazır, geri sayım", () -> m().phase() == Phase.COUNTDOWN);
        d.ticks(20);
        d.run(() -> m2.command("kule hazir iptal"));
        d.check("vazgeçince yapım sürer", () -> m().phase() == Phase.BUILD);
        d.run(() -> {
            k1.hold(Items.NETHERITE_SWORD);
            m2.command("kule hazir");
        });
        d.waitFor("savaş", 500, () -> m().phase() == Phase.BATTLE);
        d.check("orta duvar tamamen indi", () -> {
            for (int y = 41; y <= 136; y++) {
                for (int z = 0; z <= 82; z++) {
                    if (block(0, y, z) != Blocks.AIR || block(-1, y, z) != Blocks.AIR) {
                        return false;
                    }
                }
            }
            return true;
        });
    }

    private void battleRules() throws Exception {
        d.run(() -> {
            k1.wear(ModItems.HELMET.get(), EquipmentSlot.HEAD);
            k1.player.getInventory().setItem(20, new ItemStack(ModItems.BOOTS.get()));
        });
        d.ticks(12);
        d.check("dağıtılan takım seti savaşta alınmaz", () -> ModItems.isTeamArmor(k1.player.getItemBySlot(EquipmentSlot.HEAD)) && k1.player.getInventory().getItem(20).is(ModItems.BOOTS.get()));
        d.run(() -> k1.player.getInventory().clearContent());
        d.check("savaşta hayatta kalma modu ve boş envanter", () -> k1.player.gameMode.getGameModeForPlayer() == GameType.SURVIVAL && k1.player.getInventory().isEmpty());
        d.check("seçilen yerde, sandığın üstünde doğar", () -> k1.player.distanceToSqr(40.5, G + 2, 20.5) < 4);
        d.check("sandık dolu", () -> {
            int[] c = m().player(k1.player.getUUID()).kitChest();
            if (!(a().getBlockEntity(p(c[0], c[1], c[2])) instanceof ChestBlockEntity chest)) {
                return false;
            }
            int apples = 0;
            int helmets = 0;
            for (int i = 0; i < 27; i++) {
                ItemStack stack = chest.getItem(i);
                if (stack.isEmpty()) {
                    return false;
                }
                apples += stack.is(Items.GOLDEN_APPLE) ? stack.getCount() : 0;
                helmets += stack.is(ModItems.HELMET.get()) && stack.get(DataComponents.DYED_COLOR).rgb() == TeamColor.RED.rgb() ? 1 : 0;
            }
            return apples == 192 && helmets == 2;
        });
        d.check("takım seti elmasla aynı dayanıklılıkta", () -> new ItemStack(ModItems.CHESTPLATE.get()).getMaxDamage() == new ItemStack(Items.DIAMOND_CHESTPLATE).getMaxDamage());
        d.run(() -> {
            ItemStack stolen = new ItemStack(ModItems.CHESTPLATE.get());
            ModItems.paint(stolen, TeamColor.BLUE);
            k1.player.setItemSlot(EquipmentSlot.CHEST, stolen);
        });
        d.ticks(2);
        d.check("rakip seti giyince kendi rengine döner", () -> k1.player.getItemBySlot(EquipmentSlot.CHEST).get(DataComponents.DYED_COLOR).rgb() == TeamColor.RED.rgb());
        d.check("isimler yalnız kendi takımına görünür", () -> k1.player.getTeam() != null && k1.player.getTeam().getNameTagVisibility() == Team.Visibility.HIDE_FOR_OTHER_TEAMS
                && k1.player.getTeam() == k2.player.getTeam() && k1.player.getTeam() != m1.player.getTeam());

        d.run(() -> {
            put(-33, G + 1, 40, Blocks.STONE.defaultBlockState());
            put(-34, G + 1, 42, Blocks.CHEST.defaultBlockState());
            put(-34, G + 1, 44, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
            put(-34, G + 1, 46, Blocks.TNT.defaultBlockState());
            put(-34, G + 1, 47, Blocks.LAVA.defaultBlockState());
            k1.at(-29, G + 1, 44);
            k1.player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        });
        d.check("dördüncü bloğa köprü kurar", () -> k1.places(Items.STONE, p(-29, G + 1, 41)));
        d.check("tampona koyamaz", () -> !k1.places(Items.STONE, p(-30, G + 1, 41)) && !k1.places(Items.STONE, p(-32, G + 1, 41)));
        d.check("tamponu kazamaz", () -> !k1.breaks(p(-30, G, 41)));
        d.check("rakip alana koyamaz", () -> !k1.places(Items.STONE, p(-33, G + 1, 41)));
        d.check("rakip bloğu kıramaz", () -> !k1.breaks(p(-33, G + 1, 40)));
        d.check("şeritte kazar", () -> k1.breaks(p(-29, G, 43)));
        d.check("kendi tamponuna sahibi koyar", () -> {
            m1.at(-34, G + 1, 41);
            return m1.places(Items.STONE, p(-31, G + 1, 41)) && m1.breaks(p(-31, G + 1, 41));
        });
        d.check("rakip sandığı açar", () -> {
            k1.at(-32, G + 1, 42);
            k1.hold(Items.STONE);
            k1.use(p(-34, G + 1, 42), Direction.UP);
            boolean open = k1.player.containerMenu instanceof ChestMenu;
            k1.player.closeContainer();
            return open && block(-34, G + 2, 42) == Blocks.AIR;
        });
        d.check("rakip şalteri çevirir", () -> {
            k1.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            k1.use(p(-34, G + 1, 44), Direction.UP);
            return a().getBlockState(p(-34, G + 1, 44)).getValue(LeverBlock.POWERED);
        });
        d.check("rakip alanda çakmak TNT yakar", () -> {
            k1.hold(Items.FLINT_AND_STEEL);
            k1.use(p(-34, G + 1, 46), Direction.UP);
            List<PrimedTnt> primed = a().getEntitiesOfClass(PrimedTnt.class, new AABB(p(-34, G, 46)).inflate(5));
            boolean ok = block(-34, G + 1, 46) == Blocks.AIR && !primed.isEmpty();
            primed.forEach(net.minecraft.world.entity.Entity::discard);
            a().setBlockAndUpdate(p(-34, G + 1, 46), Blocks.TNT.defaultBlockState());
            return ok;
        });
        d.check("rakip alanda çakmak ateş yakmaz", () -> {
            k1.use(p(-33, G, 39), Direction.UP);
            return block(-33, G + 1, 39) == Blocks.AIR;
        });
        d.check("rakip alana su dökülmez", () -> {
            k1.at(-31, G + 1, 38);
            k1.useLooking(Items.WATER_BUCKET, p(-33, G, 38));
            return block(-33, G + 1, 38) == Blocks.AIR && k1.player.getMainHandItem().is(Items.WATER_BUCKET);
        });
        d.check("rakip alandan boş kovayla lav alınır", () -> {
            k1.at(-32, G + 1, 47);
            k1.useLooking(Items.BUCKET, p(-34, G + 1, 47));
            return block(-34, G + 1, 47) == Blocks.AIR && k1.player.getMainHandItem().is(Items.LAVA_BUCKET);
        });
        // Düzenekler
        d.run(() -> {
            put(-29, G + 1, 10, Blocks.WATER.defaultBlockState());
            put(-30, G + 1, 10, Blocks.AIR.defaultBlockState());
            put(-30, G + 1, 11, Blocks.TORCH.defaultBlockState());
            put(-28, G + 1, 20, Blocks.STICKY_PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.WEST));
            put(-29, G + 1, 20, Blocks.GOLD_BLOCK.defaultBlockState());
            put(-27, G + 1, 20, Blocks.REDSTONE_BLOCK.defaultBlockState());
            put(-33, G + 1, 25, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST));
            put(-32, G + 1, 25, Blocks.GOLD_BLOCK.defaultBlockState());
            put(-34, G + 1, 25, Blocks.REDSTONE_BLOCK.defaultBlockState());
            for (int[] spot : new int[][] {{-29, 30}, {-33, 54}}) {
                put(spot[0], G + 1, spot[1], Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, spot[0] == -29 ? Direction.WEST : Direction.EAST));
                ((DispenserBlockEntity) a().getBlockEntity(p(spot[0], G + 1, spot[1]))).setItem(0, new ItemStack(Items.WATER_BUCKET));
                put(spot[0], G + 2, spot[1], Blocks.REDSTONE_BLOCK.defaultBlockState());
            }
        });
        d.ticks(60);
        d.check("şeritteki su tampona akmaz", () -> block(-28, G + 1, 10) == Blocks.WATER && block(-30, G + 1, 10) == Blocks.AIR && block(-30, G + 1, 11) == Blocks.TORCH);
        d.check("şeritteki piston tampona itmez", () -> block(-29, G + 1, 20) == Blocks.GOLD_BLOCK && block(-30, G + 1, 20) == Blocks.AIR);
        d.check("sahibin pistonu kendi tamponuna iter", () -> block(-31, G + 1, 25) == Blocks.GOLD_BLOCK);
        d.check("şeritteki fırlatıcı tampona su dökmez", () -> block(-30, G + 1, 30) == Blocks.AIR);
        d.check("sahibin fırlatıcısı kendi tamponuna döker", () -> block(-32, G + 1, 54) == Blocks.WATER);
        // Rakibin çevirdiği şalter, alan sahibinin redstone'unu çalıştırır ve TNT çoğalmaz
        d.run(() -> {
            put(-35, G + 1, 44, Blocks.TNT.defaultBlockState());
            put(-34, G + 1, 44, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
            k1.at(-32, G + 1, 44);
            k1.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            k1.use(p(-34, G + 1, 44), Direction.UP);
        });
        d.check("şalterle yanan TNT bir tane ve blok kalkar", () -> block(-35, G + 1, 44) == Blocks.AIR
                && a().getEntitiesOfClass(PrimedTnt.class, new AABB(p(-35, G, 44)).inflate(6)).size() == 1);
        d.run(() -> {
            a().getEntitiesOfClass(PrimedTnt.class, new AABB(p(-35, G, 44)).inflate(6)).forEach(net.minecraft.world.entity.Entity::discard);
            k1.at(36, G + 1, 20);
            // Uzaktan etki
            for (int y = 1; y <= 3; y++) {
                for (int z = 58; z <= 62; z++) {
                    put(-36, G + y, z, Blocks.STONE_BRICKS.defaultBlockState());
                    put(-38, G + y, z, Blocks.OBSIDIAN.defaultBlockState());
                }
            }
            tnt(k1, -34.5, G + 1, 60.5, 20);
        });
        d.ticks(30);
        d.check("dışarıdan atılan TNT rakip kuleyi kırar, obsidyeni kırmaz", () -> block(-36, G + 1, 60) == Blocks.AIR && block(-38, G + 1, 60) == Blocks.OBSIDIAN);
        // 0.8.0: dış duvarın üstüne çıkılabilir ama oraya blok konamaz
        d.run(() -> k1.at(84, G + 70, 40));
        d.ticks(2);
        d.check("dış duvarın üstüne blok konamaz", () -> !k1.places(Items.STONE, p(84, G + 70, 40)));
    }

    private void tnt(Bot owner, double x, double y, double z, int fuse) {
        PrimedTnt tnt = new PrimedTnt(a(), x, y, z, owner.player);
        tnt.setDeltaMovement(Vec3.ZERO);
        tnt.setFuse(fuse);
        a().addFreshEntity(tnt);
    }

    private void hit(Bot attacker, Bot victim, float amount) {
        victim.vulnerable();
        victim.player.hurtServer(a(), a().damageSources().playerAttack(attacker.player), amount);
    }

    private void fight() throws Exception {
        d.run(() -> {
            // Burada doğrudan ölüm denenir; yere düşme LongBattle içindedir.
            m().rules().downed = false;
            m().rules().dogTags = false;
            k1.at(5, G + 1, 60);
            k2.at(6, G + 1, 60);
            m1.at(4, G + 1, 60);
            m2.at(3, G + 1, 60);
        });
        d.ticks(2);
        d.check("takım arkadaşına hasar geçmez", () -> {
            float before = k1.player.getHealth();
            hit(k2, k1, 4);
            return k1.player.getHealth() == before;
        });
        d.check("rakibe hasar geçer", () -> {
            float before = m1.player.getHealth();
            hit(k1, m1, 4);
            return m1.player.getHealth() < before;
        });
        int lives = d.get(() -> m().team(TeamColor.BLUE).lives());
        d.check("hak sayısı kalabalık takımın iki katı", lives == 4);
        d.run(() -> {
            m1.player.getInventory().setItem(4, new ItemStack(Items.GOLD_INGOT, 5));
            m1.player.getInventory().setItem(EquipmentSlot.HEAD.getIndex(36), new ItemStack(Items.LEATHER_HELMET));
            hit(k1, m1, 1000);
        });
        d.ticks(3);
        d.check("ölen izleyici olur, eşyası üstünde kalır, öldürme yazılır", () -> !m().player(m1.player.getUUID()).alive() && m1.player.isSpectator()
                && m1.player.getInventory().getItem(4).is(Items.GOLD_INGOT) && m().player(k1.player.getUUID()).kills() == 1);
        d.check("arkadaşının gözünden bakar", () -> m1.player.getCamera() == m2.player);
        d.run(() -> m1.player.setCamera(k1.player));
        d.ticks(2);
        d.check("rakibi izleyemez", () -> m1.player.getCamera() == m2.player);
        d.run(() -> {
            m1.player.setCamera(m1.player);
            m1.at(40, G + 5, 40);
        });
        d.ticks(3);
        d.check("serbest kamera yok", () -> m1.player.getCamera() == m2.player && m1.player.distanceTo(m2.player) < 3);
        d.check("ölü blok koyamaz", () -> !m1.places(Items.STONE, p(5, G + 1, 65)));
        d.run(() -> m1.command("kule canlan"));
        d.ticks(2);
        d.check("canlanınca kendi alanında, eşyasıyla, bir hak azalır", () -> m1.player.gameMode.getGameModeForPlayer() == GameType.SURVIVAL && m1.player.getX() < -17
                && m1.player.getInventory().getItem(4).is(Items.GOLD_INGOT) && m().team(TeamColor.BLUE).lives() == lives - 1 && m1.player.getCamera() == m1.player);
        d.check("canlanan korunur", () -> {
            float before = m1.player.getHealth();
            hit(k1, m1, 6);
            return m1.player.getHealth() == before;
        });
        // Çıkma ve dönme
        d.run(() -> {
            k2.at(8, G + 1, 65);
            k2.player.getInventory().setItem(7, new ItemStack(Items.APPLE, 9));
            k2.player.setHealth(11);
        });
        d.ticks(2);
        d.run(k2::leave);
        d.ticks(5);
        d.run(k2::join);
        d.ticks(2);
        d.check("dönen aynı yerde, aynı can ve eşyayla", () -> k2.player.level() == a() && k2.player.distanceToSqr(8.5, G + 1, 65.5) < 1
                && Math.abs(k2.player.getHealth() - 11) < 1.5 && k2.player.getInventory().getItem(7).getCount() == 9
                && k2.player.gameMode.getGameModeForPlayer() == GameType.SURVIVAL);
        d.run(() -> {
            k2.leave();
            put(8, G + 1, 65, Blocks.STONE.defaultBlockState());
            put(8, G + 2, 65, Blocks.STONE.defaultBlockState());
            k2.join();
        });
        d.ticks(2);
        d.check("yeri doluysa kendi üssünde başlar", () -> k2.player.getX() > 16);
        // Hakları bitir
        d.run(m2::leave);
        for (int i = 0; i < 20 && d.get(() -> m().team(TeamColor.BLUE).lives()) > 0; i++) {
            d.waitFor("koruma bitsin", 200, () -> m().player(m1.player.getUUID()).protection() == 0);
            d.run(() -> {
                hit(k1, m1, 1000);
                m1.command("kule canlan");
            });
        }
        d.waitFor("koruma bitsin", 200, () -> m().player(m1.player.getUUID()).protection() == 0);
        d.run(() -> hit(k1, m1, 1000));
        d.ticks(3);
        d.check("hak bitince canlanılamaz", () -> {
            m1.command("kule canlan");
            return !m().player(m1.player.getUUID()).alive();
        });
        d.check("arkadaşı yokken kendi üssünde sabit", () -> m1.player.getCamera() == m1.player && m1.player.getX() < -17);
        d.run(() -> m1.at(40, G + 5, 40));
        d.ticks(2);
        d.check("üsten uzaklaşamaz", () -> m1.player.getX() < -17);
        d.check("son yaşayanı çevrimdışı takım elenmez", () -> m().phase() == Phase.BATTLE);
        d.run(m2::join);
        d.ticks(70);
        d.run(() -> hit(k1, m2, 1000));
        d.ticks(3);
        d.check("maç biter, kırmızı kazanır", () -> m().phase() == Phase.ENDED && m().winner() == TeamColor.RED);
        d.check("maç bitince kimse izleyici kalmaz", () -> !m1.player.isSpectator() && !m2.player.isSpectator());
    }

    private void secondRound() throws Exception {
        BlockPos box = p(50, G + 1, 60);
        List<ItemStack> held = new java.util.ArrayList<>();
        d.run(() -> {
            var inventory = k1.player.getInventory();
            inventory.setItem(8, new ItemStack(Items.IRON_INGOT, 3));
            var gun = com.cayadev.kulesavasi.core.gun.Gun.BARON;
            ItemStack baron = com.cayadev.kulesavasi.gun.Guns.loaded(gun);
            com.cayadev.kulesavasi.gun.GunItem.setState(baron, com.cayadev.kulesavasi.gun.GunItem.state(baron).consumeRound(gun).consumeRound(gun)
                    .withOptic(com.cayadev.kulesavasi.core.gun.Attachment.Optic.RED_DOT));
            inventory.setItem(10, baron);
            inventory.setItem(11, new ItemStack(ModItems.FRAG_GRENADE.get(), 4));
            inventory.setItem(12, new ItemStack(ModItems.CLIP.get(), 7));
            inventory.setItem(13, new ItemStack(ModItems.RK7_ROCKET.get(), 2));
            inventory.setItem(14, new ItemStack(ModItems.CLONE.get()));
            ItemStack crate = new ItemStack(Items.SHULKER_BOX);
            crate.set(DataComponents.CONTAINER, net.minecraft.world.item.component.ItemContainerContents.fromItems(
                    List.of(new ItemStack(ModItems.MOLOTOV.get(), 2), new ItemStack(Items.BREAD, 5))));
            inventory.setItem(15, crate);
            ItemStack helmet = new ItemStack(ModItems.HELMET.get());
            helmet.setDamageValue(120);
            k1.player.setItemSlot(EquipmentSlot.HEAD, helmet);
            k1.player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(ModItems.ARMOR_PLATE.get(), 3));
            put(box.getX(), box.getY(), box.getZ(), Blocks.BARREL.defaultBlockState());
            var barrel = (net.minecraft.world.Container) a().getBlockEntity(box);
            barrel.setItem(3, com.cayadev.kulesavasi.gun.Guns.loaded(com.cayadev.kulesavasi.core.gun.Gun.HM9));
            barrel.setItem(4, new ItemStack(ModItems.CHESTPLATE.get()));
            barrel.setItem(5, new ItemStack(Items.BREAD, 9));
        });
        // Set takım rengine boyanır; karşılaştırma ondan sonraki hâlle yapılır.
        d.ticks(12);
        d.run(() -> {
            for (int i = 0; i < k1.player.getInventory().getContainerSize(); i++) {
                held.add(k1.player.getInventory().getItem(i).copy());
            }
        });
        com.cayadev.kulesavasi.core.ArenaLayout layout = d.get(() -> m().layout());
        BlockPos post = new BlockPos(layout.objectiveWing().centerX(), G, layout.objectiveWing().centerZ());
        BlockPos tower = new BlockPos(layout.watchWing().centerX(), G, layout.watchWing().centerZ());
        d.run(() -> {
            com.cayadev.kulesavasi.game.ArenaBuilder.paintObjectiveBunker(a(), layout, TeamColor.RED);
            com.cayadev.kulesavasi.game.ArenaBuilder.paintWatchtower(a(), layout, TeamColor.BLUE);
            put(post.getX() - 4, G + 1, post.getZ() - 2, Blocks.AIR.defaultBlockState());
            put(post.getX(), G + 2, post.getZ() + 1, Blocks.DIRT.defaultBlockState());
            put(tower.getX(), G + 3, tower.getZ() + 2, Blocks.AIR.defaultBlockState());
        });
        d.check("karakol ve kule boyandı", () -> block(post.getX(), G, post.getZ()) == Blocks.CONCRETE.red() && block(tower.getX(), G + 8, tower.getZ() + 3) == Blocks.CONCRETE.blue());
        d.console("kule yeniraunt");
        d.waitFor("duvar geri", 1200, () -> !m().wallDown());
        d.check("yeni rauntta karakol boyasız ve sağlam", () -> block(post.getX(), G, post.getZ()) == Blocks.CHISELED_DEEPSLATE && block(post.getX(), G + 6, post.getZ() + 4) == Blocks.DEEPSLATE_TILES
                && block(post.getX() - 4, G + 1, post.getZ() - 2) == Blocks.DEEPSLATE_BRICKS && block(post.getX(), G + 2, post.getZ() + 1) == Blocks.AIR);
        d.check("yeni rauntta gözetleme kulesi boyasız ve sağlam", () -> block(tower.getX(), G + 8, tower.getZ() + 3) == Blocks.POLISHED_DEEPSLATE
                && block(tower.getX(), G + 3, tower.getZ() + 2) == Blocks.LADDER);
        d.check("yeni rauntta duvar geri gelir, yaratıcı mod", () -> m().phase() == Phase.BUILD && block(0, G + 1, 40) == Blocks.REINFORCED_DEEPSLATE && block(0, 100, 40) != Blocks.AIR
                && k1.player.isCreative() && k1.player.getInventory().isEmpty() && k1.player.getX() > 16);
        d.check("kule yerinde kalır", () -> block(-38, G + 1, 60) == Blocks.OBSIDIAN);
        d.check("tamirde sandıktaki savaş eşyası saklanır, ekmek yerinde kalır", () -> {
            var barrel = (net.minecraft.world.Container) a().getBlockEntity(box);
            return barrel.getItem(3).isEmpty() && barrel.getItem(4).isEmpty() && barrel.getItem(5).getCount() == 9 && m().depot().size() >= 2;
        });
        d.run(() -> List.of(k1, k2, m1, m2).forEach(bot -> bot.command("kule hazir")));
        // Hazır kontrolünden sonra yaratıcı menüden sandığa konan kopyalar
        d.run(() -> {
            var barrel = (net.minecraft.world.Container) a().getBlockEntity(box);
            barrel.setItem(7, new ItemStack(ModItems.CHESTPLATE.get()));
            barrel.setItem(8, new ItemStack(ModItems.FRAG_GRENADE.get(), 16));
        });
        d.waitFor("ikinci savaş", 500, () -> m().phase() == Phase.BATTLE);
        d.run(() -> {
            m().rules().downed = false;
            m().rules().dogTags = false;
        });
        d.check("savaş eşyası geri gelir", () -> k1.player.getInventory().getItem(8).is(Items.IRON_INGOT));
        for (int i = 0; i < held.size(); i++) {
            int slot = i;
            if (!held.get(i).isEmpty() && !d.get(() -> ItemStack.matches(held.get(slot), k1.player.getInventory().getItem(slot)))) {
                d.note("göz " + slot + ": " + held.get(slot) + " -> " + d.get(() -> k1.player.getInventory().getItem(slot).toString()));
            }
        }
        d.check("raunt değişince üstündeki hiçbir şey kaybolmaz: silah, mermi, eklenti, bomba, zırh, yan el, kutu", () -> {
            for (int i = 0; i < held.size(); i++) {
                if (!held.get(i).isEmpty() && !ItemStack.matches(held.get(i), k1.player.getInventory().getItem(i))) {
                    return false;
                }
            }
            return true;
        });
        d.check("elde olan silah, şarjör ve klon ikinci kez verilmez", () -> {
            for (var item : List.of(ModItems.CLONE.get(), ModItems.CLIP.get(), ModItems.gun(com.cayadev.kulesavasi.core.gun.Gun.PISTOL),
                    ModItems.gun(m().player(Bot.id("kirmizi1")).gun()))) {
                int before = held.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
                if (k1.player.getInventory().countItem(item) != Math.max(before, m().rules().guns ? 1 : before)) {
                    return false;
                }
            }
            return true;
        });
        d.check("sandıktaki silah ve zırh yerine gelir, kopyalar silinir", () -> {
            var barrel = (net.minecraft.world.Container) a().getBlockEntity(box);
            return com.cayadev.kulesavasi.gun.GunItem.of(barrel.getItem(3)) == com.cayadev.kulesavasi.core.gun.Gun.HM9 && barrel.getItem(4).is(ModItems.CHESTPLATE.get())
                    && barrel.getItem(5).getCount() == 9 && barrel.getItem(7).isEmpty() && barrel.getItem(8).isEmpty() && m().depot().isEmpty();
        });
        d.run(() -> {
            for (int i = 10; i <= 15; i++) {
                k1.player.getInventory().setItem(i, ItemStack.EMPTY);
            }
            k1.player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            k1.player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            put(box.getX(), box.getY(), box.getZ(), Blocks.AIR.defaultBlockState());
        });
    }

    private void explosions() throws Exception {
        d.run(() -> {
            for (int x = -40; x < -30; x++) {
                for (int z = 5; z < 15; z++) {
                    for (int y = 1; y <= 20; y++) {
                        put(x, G + y, z, Blocks.STONE_BRICKS.defaultBlockState());
                    }
                }
            }
            for (Bot bot : List.of(k1, k2, m1, m2)) {
                bot.at(bot == k1 || bot == k2 ? 60 : -60, G + 1, 75);
            }
        });
        d.ticks(40);
        d.slowest = 0;
        d.spent = 0;
        d.run(() -> {
            for (int i = 0; i < 200; i++) {
                tnt(k1, -40.5 + i % 10, G + 21 + i / 100, 5.5 + i / 10 % 10, 20);
            }
        });
        d.ticks(60);
        d.note("200 TNT aynı anda: en uzun tick " + d.slowest / 1_000_000 + " ms, 60 tick ortalaması " + d.spent / 60 / 1_000_000 + " ms");
        d.check("200 TNT'den sonra sunucu ayakta", () -> m().phase() == Phase.BATTLE);
    }

    // --- Çökmeden sonra

    private void resume() throws Exception {
        d.ticks(5);
        d.check("maç çökmeden sonra kaldığı yerde", () -> m() != null && m().phase() == Phase.BATTLE && m().round() == 2 && !m().player(Bot.id("mavi1")).alive());
        d.check("orta duvar inik kaldı", () -> block(0, 60, 40) == Blocks.AIR);
        d.check("kule çökmeden sonra yerinde", () -> block(-38, G + 1, 60) == Blocks.OBSIDIAN);
        d.check("savaşların başı ve sonu arşivde", () -> {
            List<String> names = archived();
            String id = m().id();
            return names.containsAll(List.of(id + "-r1-bas", id + "-r1-son", id + "-r2-bas"));
        });
        d.check("yarım kalan yedek listeyi bozmaz", () -> {
            int count = GameService.get().backupsOfMatch().size();
            try {
                java.nio.file.Path folder = GameService.get().backups().store().backups();
                java.nio.file.Files.writeString(folder.resolve("yarim.json"), "{\"version\":1,\"name\":\"yarim\",\"chu");
                java.nio.file.Files.writeString(folder.resolve("yarim2.json.yeni"), "{");
            } catch (java.io.IOException e) {
                return false;
            }
            return count > 3 && GameService.get().backupsOfMatch().size() == count;
        });
        d.check("maç kaydı çökmeden sonra okunur", () -> GameService.get().log().entries().size() > 10);
        d.run(() -> List.of(k1, k2, m1, m2).forEach(Bot::join));
        d.ticks(3);
        d.check("oyuncu aynı yerde, aynı can ve eşyayla", () -> k1.player.level() == a() && k1.player.distanceToSqr(30.5, G + 1, 30.5) < 2
                && Math.abs(k1.player.getHealth() - 13) < 1.5 && k1.player.getInventory().getItem(5).getCount() == 11);
        d.check("ölü oyuncu izlemeye döner", () -> m1.player.isSpectator() && m1.player.getCamera() == m2.player);
        d.run(() -> k1.command("kule bitir"));
        d.check("yetkisiz oyuncu maçı bitiremez", () -> m().phase() == Phase.BATTLE);
        d.console("kule bitir");
        d.console("kule kapat");
        d.ticks(3);
        d.check("maç kapanınca herkes eski yerinde ve eski eşyasıyla", () -> m() == null && k1.player.level() == d.server.overworld()
                && k1.player.getInventory().getItem(3).is(Items.DIAMOND) && k1.player.getInventory().getItem(3).getCount() == 7
                && k1.player.getInventory().getItem(5).isEmpty() && k1.player.gameMode.getGameModeForPlayer() == GameType.SURVIVAL && !m1.player.isSpectator());
        regions();
        d.console("kule yedek dosya");
        d.check("dosya kopyası arenayı ve durumu içerir", () -> {
            try (var files = java.nio.file.Files.walk(com.cayadev.kulesavasi.game.Backup.folder(d.server))) {
                List<String> names = files.map(path -> path.getFileName().toString()).toList();
                return names.contains("durum.json") && names.stream().anyMatch(name -> name.endsWith(".mca")) && names.contains(Bot.id("kirmizi1") + ".dat");
            } catch (java.io.IOException e) {
                return false;
            }
        });
        fourTeams();
        new LongBattle(d, k1, k2, m1, m2).run();
        new TrapBattle(d, k1, k2, m1, m2).run();
    }

    /** Silahlar, atölye ve klon, sekiz takım ve arşiv; kendi dünyasında. */
    private void battles(boolean all) throws Exception {
        d.run(() -> {
            List.of(k1, k2, m1, m2).forEach(Bot::join);
            k1.command("kule takim katil kirmizi");
            k2.command("kule takim katil kirmizi");
            m1.command("kule takim katil mavi");
            m2.command("kule takim katil mavi");
        });
        d.ticks(5);
        if (all) {
            new GunBattle(d, k1, k2, m1, m2).run();
            new WarBattle(d, k1, k2, m1, m2).run();
        }
        new ManyBattle(d, k1, k2, m1, m2).run();
    }

    private List<String> archived() {
        try (var files = java.nio.file.Files.list(GameService.get().backups().store().archive())) {
            return files.map(path -> path.getFileName().toString().replace(".json", "")).toList();
        } catch (java.io.IOException e) {
            return List.of();
        }
    }

    /** Eski eklentinin işi: iki köşeyle bölge. */
    private void regions() throws Exception {
        ServerLevel world = d.server.overworld();
        int y = d.get(() -> k1.player.blockPosition().getY());
        d.run(() -> {
            for (int x = 190; x < 230; x++) {
                for (int z = 190; z < 230; z++) {
                    world.setBlockAndUpdate(p(x, y - 1, z), Blocks.STONE.defaultBlockState());
                }
            }
            d.server.getPlayerList().op(new net.minecraft.server.players.NameAndId(k2.profile));
            k2.at(200, y, 200);
            k2.command("kule bolge sec 1");
            k2.at(210, y + 5, 210);
            k2.command("kule bolge sec 2");
            k2.command("kule bolge kur us mavi");
            k1.command("kule bolge kur kacak kirmizi");
        });
        d.check("yetkili bölge kurar, yetkisiz kuramaz", () -> GameService.get().state().regions().regions().size() == 1);
        d.check("bölgede sahibi koyar", () -> {
            m1.at(205, y, 203);
            return m1.places(Items.STONE, p(205, y, 205));
        });
        d.check("bölgede ve tamponunda rakip koyamaz ve kıramaz", () -> {
            k1.at(203, y, 198);
            return !k1.places(Items.STONE, p(203, y, 201)) && !k1.places(Items.STONE, p(203, y, 197)) && !k1.breaks(p(205, y, 205)) && !k1.breaks(p(203, y - 1, 197));
        });
        d.check("tamponun dışında serbest", () -> k1.places(Items.STONE, p(203, y, 196)) && k1.breaks(p(203, y, 196)));
        d.run(() -> k2.command("kule bolge devret us kirmizi"));
        d.check("devredilen bölgede yeni sahibi koyar", () -> k1.places(Items.STONE, p(203, y, 201)));
        d.run(() -> k2.command("kule bolge sil us"));
        d.check("silinen bölge korunmaz", () -> m1.breaks(p(203, y, 201)));
    }

    private void fourTeams() throws Exception {
        d.console("kule takim kur Yesil yesil");
        d.run(() -> k2.command("kule takim katil yesil"));
        d.console("kule arena kur 4 orta");
        d.waitFor("dört takımlı arena", 2400, () -> m() != null && m().arenaReady());
        d.console("kule basla");
        d.ticks(3);
        int ox = d.get(() -> m().originX());
        d.check("yeni arena eskisinin üstüne kurulmaz", ox > 0);
        d.check("üç takım ayrı bölmelerde", () -> m().phase() == Phase.BUILD && m().teams().size() == 3
                && k1.player.getX() > ox && k1.player.getZ() > 0 && m1.player.getX() < ox && m1.player.getZ() < 0 && k2.player.getX() < ox && k2.player.getZ() > 0);
        d.check("artı duvar", () -> block(ox + 40, 100, 0) != Blocks.AIR && block(ox, 100, -50) != Blocks.AIR);
        d.run(() -> List.of(k1, k2, m1, m2).forEach(bot -> bot.command("kule hazir")));
        d.waitFor("üç takımlı savaş", 600, () -> m().phase() == Phase.BATTLE);
        d.check("artı duvar indi", () -> block(ox + 40, 100, 0) == Blocks.AIR && block(ox, 41, -50) == Blocks.AIR);
        d.console("kule bitir");
        d.console("kule kapat");
    }

    // --- Gerçek istemcinin karşısındaki taraf

    private net.minecraft.server.level.ServerPlayer guest() {
        return d.server.getPlayerList().getPlayerByName("Deneme");
    }

    private void signal(String text) {
        d.run(() -> guest().sendSystemMessage(net.minecraft.network.chat.Component.literal("DENEME:" + text)));
    }

    private volatile boolean over;
    private volatile boolean show;

    private void client() throws Exception {
        for (String color : List.of("yesil", "sari", "mor", "turkuaz", "turuncu", "gri")) {
            d.console("kule takim kur Takim" + color + " " + color);
        }
        d.waitFor("istemci", 3600, () -> guest() != null);
        d.run(() -> {
            // Karanlıkta kalan çimenin kendiliğinden toprağa dönmesi, haritanın gösteriden sonra aynı kaldığı denetimini bozmasın.
            d.server.getCommands().performPrefixedCommand(d.server.createCommandSourceStack(), "gamerule random_tick_speed 0");
            d.server.getPlayerList().op(guest().nameAndId());
            List.of(k2, m1).forEach(Bot::join);
            k2.command("kule takim katil kirmizi");
            m1.command("kule takim katil mavi");
        });
        d.ticks(40);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.ServerChatEvent event) -> {
            if (event.getRawText().equals("DENEME-BITIR")) {
                over = true;
            }
            if (event.getRawText().equals("DENEME-GOSTERI")) {
                show = true;
            }
            if (event.getRawText().startsWith("DENEME-ESYA ")) {
                String[] parts = event.getRawText().split(" ");
                event.getPlayer().getInventory().setItem(Integer.parseInt(parts[1]),
                        new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(parts[2]))));
            }
            if (event.getRawText().startsWith("DENEME-ETKI ")) {
                com.cayadev.kulesavasi.net.ScreenPayload.Kind kind = com.cayadev.kulesavasi.net.ScreenPayload.Kind.valueOf(event.getRawText().substring(12));
                com.cayadev.kulesavasi.net.ScreenPayload.send(event.getPlayer(), kind, 30);
                event.getPlayer().sendSystemMessage(net.minecraft.network.chat.Component.literal("DENEME:etki-" + kind.key()));
            }
        });
        signal("basla");
        d.waitFor("yapım", 6000, () -> m() != null && m().phase() == Phase.BUILD);
        d.run(() -> List.of(k2, m1).forEach(bot -> bot.command("kule hazir")));
        d.waitFor("savaş", 6000, () -> m().phase() == Phase.BATTLE);
        d.run(() -> {
            guest().teleportTo(a(), 8.5, G + 1, 40.5, Set.of(), 90, 0, true);
            k2.at(4, G + 1, 39);
            m1.at(4, G + 1, 41);
            k2.player.setYRot(-90);
            m1.player.setYRot(-90);
        });
        d.ticks(20);
        signal("dizildi");
        d.ticks(100);
        d.run(() -> {
            for (Bot bot : List.of(k2, m1)) {
                bot.wear(ModItems.HELMET.get(), EquipmentSlot.HEAD);
                bot.wear(ModItems.CHESTPLATE.get(), EquipmentSlot.CHEST);
                bot.wear(ModItems.LEGGINGS.get(), EquipmentSlot.LEGS);
                bot.wear(ModItems.BOOTS.get(), EquipmentSlot.FEET);
            }
        });
        d.ticks(20);
        signal("giyindi");
        d.ticks(100);
        d.waitFor("koruma bitsin", 400, () -> m().player(guest().getUUID()).protection() == 0);
        d.run(() -> guest().hurtServer(a(), a().damageSources().playerAttack(m1.player), 1000));
        d.ticks(20);
        signal("yerde");
        d.ticks(80);
        // Rakip yanında bekleyip bitirir.
        d.run(() -> {
            k2.at(guest().getX() + 12, guest().getY(), guest().getZ());
            m1.at(guest().getX() + 0.5, guest().getY(), guest().getZ() - 0.5);
        });
        d.waitFor("gösteri isteği", 12000, () -> show || over || guest() == null);
        if (show) {
            d.run(() -> {
                com.cayadev.kulesavasi.KuleConfig.SHOW_ENABLED.set(true);
                m().rules().downed = false;
            });
            for (int i = 0; i < 60 && d.get(() -> m().phase() == Phase.BATTLE); i++) {
                d.waitFor("rakibin koruması", 400, () -> m().player(m1.player.getUUID()).dead() || m().player(m1.player.getUUID()).protection() == 0);
                d.run(() -> {
                    m1.vulnerable();
                    m1.player.hurtServer(a(), a().damageSources().playerAttack(guest()), 1000);
                    m1.command("kule canlan");
                });
            }
            d.check("istemcili raunt gösteriyle biter", () -> m().phase() == Phase.ENDED && GameService.get().show().running());
            d.waitFor("gösteri biter", 1600, () -> !GameService.get().show().running());
        }
        // Maç kapanır, istemci aynı arenayı arşivde gezer.
        d.waitFor("arşiv isteği", 6000, () -> over || guest() == null);
        String match = d.get(() -> m().id());
        d.console("kule bitir");
        d.waitFor("arşiv", 1200, () -> GameService.get().backups().archived().contains(match + "-r1-son"));
        d.console("kule kapat");
        d.ticks(40);
        signal("arsiv-" + match + "-r1-son");
        d.waitFor("istemci çıksın", 6000, () -> guest() == null);
        d.check("istemci sonuna kadar oynadı", true);
    }
}
