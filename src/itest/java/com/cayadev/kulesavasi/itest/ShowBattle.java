package com.cayadev.kulesavasi.itest;

import com.cayadev.kulesavasi.KuleConfig;
import com.cayadev.kulesavasi.block.ModBlocks;
import com.cayadev.kulesavasi.core.Box;
import com.cayadev.kulesavasi.core.Match;
import com.cayadev.kulesavasi.core.Phase;
import com.cayadev.kulesavasi.core.PlayerState;
import com.cayadev.kulesavasi.core.TeamColor;
import com.cayadev.kulesavasi.core.show.Clip;
import com.cayadev.kulesavasi.core.show.Tune;
import com.cayadev.kulesavasi.game.GameService;
import com.cayadev.kulesavasi.game.ImageStore;
import com.cayadev.kulesavasi.item.ModItems;
import com.cayadev.kulesavasi.rules.Context;
import com.cayadev.kulesavasi.show.ShowPayloads;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Raunt sonu gösterisi: harita, sandıklar, eşyalar, yerler ve oyun kipleri gösteriden önceki gibi kalır. */
final class ShowBattle {
    private static final int G = 40;
    private final Driver d;
    private final Bot k1;
    private final Bot k2;
    private final Bot m1;
    private final Bot m2;
    private final List<Bot> all;
    private int ox;

    /** Oyuncunun gösteriden önceki hâli. */
    private record Self(Vec3 place, float yaw, float pitch, GameType mode, List<ItemStack> items) {
        static Self of(Bot bot) {
            List<ItemStack> items = new ArrayList<>();
            for (int i = 0; i < bot.player.getInventory().getContainerSize(); i++) {
                items.add(bot.player.getInventory().getItem(i).copy());
            }
            return new Self(bot.player.position(), bot.player.getYRot(), bot.player.getXRot(), bot.player.gameMode.getGameModeForPlayer(), items);
        }

        Self with(Self things) {
            return new Self(place, yaw, pitch, mode, things.items);
        }

        String differs(Self after) {
            StringBuilder found = new StringBuilder();
            if (place.distanceTo(after.place) > .01) {
                found.append(" yer ").append(place).append(" -> ").append(after.place);
            }
            if (mode != after.mode) {
                found.append(" kip ").append(mode).append(" -> ").append(after.mode);
            }
            if (Math.abs(yaw - after.yaw) > .1 || Math.abs(pitch - after.pitch) > .1) {
                found.append(" yön ").append(yaw).append(" -> ").append(after.yaw);
            }
            for (int i = 0; i < items.size(); i++) {
                if (!ItemStack.matches(items.get(i), after.items.get(i))) {
                    found.append(" eşya ").append(i).append(": ").append(items.get(i)).append(" -> ").append(after.items.get(i));
                }
            }
            return found.toString();
        }
    }

    /** Arenanın tamamı: her bloğun durumu, her sandığın içi, yerdeki her varlık. */
    private record Map(int[] blocks, TreeMap<Long, String> chests, List<String> entities) {
        String differs(Map after) {
            int count = 0;
            for (int i = 0; i < blocks.length; i++) {
                count += blocks[i] == after.blocks[i] ? 0 : 1;
            }
            return count + " blok" + (chests.equals(after.chests) ? "" : ", sandıklar") + (entities.equals(after.entities) ? "" : ", varlıklar " + entities + " -> " + after.entities);
        }

        boolean same(Map after) {
            return Arrays.equals(blocks, after.blocks) && chests.equals(after.chests) && entities.equals(after.entities);
        }
    }

    ShowBattle(Driver d, Bot k1, Bot k2, Bot m1, Bot m2) {
        this.d = d;
        this.k1 = k1;
        this.k2 = k2;
        this.m1 = m1;
        this.m2 = m2;
        all = List.of(k1, k2, m1, m2);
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

    private static void put(int x, int y, int z, BlockState state) {
        Context.asSystem(() -> a().setBlockAndUpdate(new BlockPos(x, y, z), state));
    }

    private Map map() {
        Box box = m().layout().totalBounds().expandSides(4);
        int from = a().getMinY();
        int to = a().getMaxY();
        int[] blocks = new int[(box.maxX() - box.minX() + 1) * (box.maxZ() - box.minZ() + 1) * (to - from + 1)];
        TreeMap<Long, String> chests = new TreeMap<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int i = 0;
        for (int x = box.minX(); x <= box.maxX(); x++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                for (int y = from; y <= to; y++) {
                    BlockState state = a().getBlockState(pos.set(x, y, z));
                    blocks[i++] = Block.getId(state);
                    if (state.hasBlockEntity()) {
                        BlockEntity entity = a().getBlockEntity(pos);
                        chests.put(pos.asLong(), entity == null ? "yok" : entity.saveWithFullMetadata(a().registryAccess()).toString());
                    }
                }
            }
        }
        List<String> entities = new ArrayList<>();
        for (Entity entity : a().getEntities((Entity) null, new AABB(box.minX(), from, box.minZ(), box.maxX() + 1, to, box.maxZ() + 1), entity -> !(entity instanceof Player))) {
            entities.add(entity.getUUID() + "@" + entity.blockPosition().toShortString());
        }
        entities.sort(null);
        return new Map(blocks, chests, entities);
    }

    void run() throws Exception {
        d.run(() -> KuleConfig.SHOW_ENABLED.set(true));
        d.console("kule ayar show.bomb_seconds 10");
        d.console("kule ayar show.stage_seconds 10");
        d.console("kule ayar rounds.rounds 0");
        d.console("gamerule random_tick_speed 0");
        d.console("kule arena kur 2 kucuk");
        d.waitFor("gösteri arenası", 2400, () -> m() != null && m().arenaReady());
        rehearse();
        d.console("kule basla");
        d.ticks(3);
        ox = d.get(() -> m().originX());
        d.run(this::build);
        music();
        ready();
        first();
        votes();
        interrupted();
        crash();
        stopped();
        d.console("kule kapat");
        d.run(() -> KuleConfig.SHOW_ENABLED.set(false));
    }

    private void ready() throws Exception {
        d.waitFor("duvar", 1200, () -> !m().wallDown());
        d.run(() -> all.forEach(bot -> bot.command("kule hazir")));
        d.waitFor("savaş", 900, () -> m().phase() == Phase.BATTLE);
        d.run(() -> {
            m().rules().downed = false;
            k1.at(ox + 10, G + 1, 20);
            k2.at(ox + 12, G + 1, 20);
            m1.at(ox + 14, G + 1, 24);
            m2.at(ox + 16, G + 1, 24);
        });
    }

    private void build() {
        for (int x = 0; x < 9; x++) {
            for (int y = 1; y < 12; y++) {
                put(ox + 30 + x, G + y, 30, (x + y) % 3 == 0 ? Blocks.GLASS.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState());
            }
        }
        for (int i = 0; i < 6; i++) {
            put(ox + 30 + i, G + 1, 33, Blocks.CHEST.defaultBlockState());
            ChestBlockEntity chest = (ChestBlockEntity) a().getBlockEntity(new BlockPos(ox + 30 + i, G + 1, 33));
            chest.setItem(i, new ItemStack(Items.IRON_INGOT, 5 + i));
            chest.setItem(20, new ItemStack(Items.BREAD, i + 1));
        }
        put(ox + 34, G + 1, 36, ModBlocks.TRAP_CORE.get().defaultBlockState());
    }

    /** "Dene": yalnız isteyen görür, sonra durduğu yerdedir. */
    private void rehearse() throws Exception {
        d.run(() -> k1.player.setYRot(37));
        Self before = d.get(() -> Self.of(k1));
        int started = d.get(() -> game().show().rehearse(k1.player) ? 1 : 0);
        d.check("sahne maçtan önce tek başına denenir", started == 1);
        d.ticks(30);
        d.check("deneme yalnız isteyene açılır", () -> game().show().holds(k1.player) && !game().show().holds(k2.player) && k1.player.isSpectator());
        d.run(() -> game().show().skip());
        d.ticks(3);
        d.run(() -> game().show().skip());
        d.waitFor("deneme biter", 40, () -> !game().show().running());
        String differs = d.get(() -> before.differs(Self.of(k1)));
        d.check("denemeden sonra oyuncu yerinde:" + differs, differs.isEmpty());
        d.check("deneme maçı bozmaz", () -> m().phase() == Phase.LOBBY && m().arenaReady());
    }

    /** Kendi müziği parça parça yüklenir, ötekilere önerilir, seçilir; bozuk olan alınmaz. */
    private void music() throws Exception {
        short[] pcm = new short[Clip.RATE * 6 * 2];
        for (int i = 0; i < pcm.length / 2; i++) {
            short value = (short) (Math.sin(i * 2 * Math.PI * 330 / Clip.RATE) * 9000 * (i % 16000 < 9000 ? 1 : .2));
            pcm[i * 2] = value;
            pcm[i * 2 + 1] = value;
        }
        byte[] data = Clip.write(pcm, pcm.length / 2, 2, 120).bytes();
        String hash = ImageStore.sha256(data);
        byte[] broken = data.clone();
        broken[data.length / 2] ^= 5;
        int total = (data.length + ShowPayloads.PART - 1) / ShowPayloads.PART;
        d.run(() -> {
            for (int i = 0; i < total; i++) {
                byte[] part = Arrays.copyOfRange(broken, i * ShowPayloads.PART, Math.min(data.length, (i + 1) * ShowPayloads.PART));
                game().show().music().receive(m1.player, new ShowPayloads.Upload(hash, i, total, part));
            }
        });
        d.check("yolda bozulan müzik alınmaz", () -> game().show().music().of(Bot.id(m1.name), m1.name).hash().isEmpty());
        d.run(() -> {
            for (int i = 0; i < total; i++) {
                byte[] part = Arrays.copyOfRange(data, i * ShowPayloads.PART, Math.min(data.length, (i + 1) * ShowPayloads.PART));
                game().show().music().receive(k1.player, new ShowPayloads.Upload(hash, i, total, part));
            }
        });
        d.check("yüklenen müzik seçilmiş sayılır", () -> game().show().music().of(Bot.id(k1.name), k1.name).hash().equals(hash));
        d.run(() -> game().show().music().choose(k1.player, Tune.NEON.id()));
        d.check("hazır müziğe dönülür", () -> game().show().music().of(Bot.id(k1.name), k1.name).equals(new ShowPayloads.Music(k1.name, "neon", "")));
        d.run(() -> {
            game().show().music().choose(k1.player, "yok_boyle_muzik");
            game().show().music().choose(k1.player, Tune.OWN);
        });
        d.check("yüklenen müziğe geri dönülür, bilinmeyen ad yok sayılır", () -> game().show().music().of(Bot.id(k1.name), k1.name).hash().equals(hash));
    }

    /** Mavinin bütün haklarını bitirir. */
    private void win() throws Exception {
        for (int i = 0; i < 40 && d.get(() -> m().phase() == Phase.BATTLE); i++) {
            d.waitFor("mavinin koruması", 400, () -> List.of(m1, m2).stream().allMatch(bot -> st(bot).dead() || st(bot).protection() == 0));
            d.run(() -> {
                for (Bot bot : List.of(m1, m2)) {
                    if (m().phase() == Phase.BATTLE && st(bot).alive()) {
                        bot.vulnerable();
                        bot.player.hurtServer(a(), a().damageSources().playerAttack(k1.player), 1000);
                        bot.command("kule canlan");
                    }
                }
            });
        }
        d.check("raunt biter", () -> m().phase() == Phase.ENDED && m().winner() == TeamColor.RED);
    }

    private void first() throws Exception {
        d.run(() -> {
            for (Bot bot : all) {
                bot.wear(ModItems.HELMET.get(), EquipmentSlot.HEAD);
                bot.wear(ModItems.CHESTPLATE.get(), EquipmentSlot.CHEST);
                bot.player.getInventory().setItem(7, new ItemStack(Items.EMERALD, 3 + all.indexOf(bot)));
                bot.player.setYRot(20 * all.indexOf(bot));
            }
        });
        // Gösteri son ölümle aynı tick'te başladığından yerler hemen öncesinde alınır.
        d.waitFor("korumalar", 400, () -> all.stream().allMatch(bot -> st(bot).protection() == 0));
        Self stood1 = d.get(() -> Self.of(k1));
        Self stood2 = d.get(() -> Self.of(k2));
        win();
        d.check("gösteri son ölümle başlar", () -> game().show().running() && all.stream().allMatch(bot -> game().show().holds(bot.player)));
        // Son öldürmenin ödülü verilmiş, gösteri yeni başlamıştır: eşya bu ana, yer ve kip öncesine göre karşılaştırılır.
        Self red1 = d.get(() -> stood1.with(Self.of(k1)));
        Self red2 = d.get(() -> stood2.with(Self.of(k2)));
        Map before = d.get(this::map);
        d.note("harita " + before.blocks.length + " hücre, " + before.chests.size() + " sandık ve iş bloğu, " + before.entities.size() + " varlık");
        d.ticks(40);
        d.check("izleyenler aşağıya dokunamaz: izleyici kipinde, yukarıda", () -> all.stream().allMatch(bot -> bot.player.isSpectator() && bot.player.getY() > G + 90));
        d.check("müzik sırası MVP'nindir", () -> st(k1).roundStat(com.cayadev.kulesavasi.core.Stat.KILLS) > st(k2).roundStat(com.cayadev.kulesavasi.core.Stat.KILLS));
        d.check("kıpırdayan geri konur", () -> {
            k1.player.setPos(k1.player.position().add(20, -60, 0));
            k1.player.getInventory().setSelectedSlot(3);
            return true;
        });
        d.ticks(3);
        d.check("izleyen yerinde tutulur", () -> k1.player.getY() > G + 90);
        d.run(() -> k1.player.getInventory().setSelectedSlot(0));
        d.check("gösteri sürerken sayaç ve ölüm akışı bekler", () -> game().show().holdsClock());
        // Biri çıkar ve sahne sürerken döner, biri bitince döner.
        d.run(k2::leave);
        d.ticks(20);
        d.run(k2::join);
        d.ticks(5);
        d.check("dönen oyuncu gösteriye kaldığı yerden katılır", () -> game().show().holds(k2.player) && k2.player.isSpectator());
        Self blue1 = d.get(() -> Self.of(m1));
        d.waitFor("sahne", 400, () -> game().show().elapsed() > 205);
        d.run(() -> {
            game().show().dance(k1.player, 3);
            game().show().dance(m1.player, 3);
            m1.leave();
        });
        d.waitFor("gösteri biter", 400, () -> !game().show().running());
        d.ticks(5);
        d.run(m1::join);
        d.ticks(5);
        Map after = d.get(this::map);
        d.check("harita blok blok, sandık sandık aynı: fark " + before.differs(after), before.same(after));
        String one = d.get(() -> red1.differs(Self.of(k1)));
        String two = d.get(() -> red2.differs(Self.of(k2)));
        d.check("kazanan yerinde, eşyası ve kipi aynı:" + one, one.isEmpty());
        d.check("çıkıp dönen de yerinde:" + two, two.isEmpty());
        d.check("gösteri bittikten sonra dönen havada kalmaz", () -> !m1.player.isSpectator() && m1.player.getY() < G + 60 && blue1.items().get(7).getCount() == m1.player.getInventory().getItem(7).getCount());
        d.check("kimse izleyici kalmaz, maç bitmiş durumda", () -> all.stream().noneMatch(bot -> bot.player.isSpectator()) && m().phase() == Phase.ENDED);
    }

    /** Biten rauntta yeniden oynatma ve hep birlikte atlama. */
    private void votes() throws Exception {
        Self before = d.get(() -> Self.of(k1));
        d.console("kule gosteri oynat");
        d.ticks(5);
        d.check("yeniden oynatılır", () -> game().show().running());
        d.run(() -> List.of(k1, k2, m1).forEach(bot -> game().show().vote(bot.player)));
        d.check("biri istemezse atlanmaz", () -> game().show().elapsed() < 100);
        d.run(() -> game().show().vote(m2.player));
        d.check("herkes isterse sahne atlanır", () -> game().show().elapsed() >= 200);
        d.ticks(5);
        d.run(() -> all.forEach(bot -> game().show().vote(bot.player)));
        d.waitFor("ikinci atlama bitirir", 20, () -> !game().show().running());
        String differs = d.get(() -> before.differs(Self.of(k1)));
        d.check("atlanınca da herkes yerinde:" + differs, differs.isEmpty());
    }

    /** Kurucu gösteri sürerken yeni raunda geçerse gösteri kendiliğinden kapanır. */
    private void interrupted() throws Exception {
        d.console("kule gosteri oynat");
        d.ticks(30);
        d.console("kule yeniraunt");
        d.ticks(5);
        d.check("yeni raunda geçince gösteri kapanır", () -> !game().show().running() && m().phase() == Phase.BUILD
                && all.stream().allMatch(bot -> bot.player.isCreative() && bot.player.getY() < G + 60));
        ready();
    }

    /** Herkes gösteri sırasında düşerse maç takılmaz, dönenler yerine konur. */
    private void crash() throws Exception {
        win();
        d.ticks(20);
        d.run(() -> all.forEach(Bot::leave));
        d.ticks(5);
        d.check("izleyen kalmayınca gösteri biter", () -> !game().show().running() && m().phase() == Phase.ENDED);
        d.run(() -> all.forEach(Bot::join));
        d.ticks(5);
        d.check("hepsi yerine döner", () -> all.stream().allMatch(bot -> !bot.player.isSpectator() && bot.player.getY() < G + 60 && !bot.player.getAbilities().flying));
        d.console("kule yeniraunt");
        d.ticks(5);
        ready();
    }

    private void stopped() throws Exception {
        d.console("kule bitir");
        d.waitFor("elle bitirme", 100, () -> m().phase() == Phase.ENDED);
        d.check("elle bitirilen maçta gösteri olmaz", () -> !game().show().running());
    }
}
