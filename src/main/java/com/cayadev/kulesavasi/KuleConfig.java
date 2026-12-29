package com.cayadev.kulesavasi;

import com.cayadev.kulesavasi.core.ArenaSettings;
import com.cayadev.kulesavasi.core.MatchOptions;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.cayadev.kulesavasi.core.Rules;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.ObjIntConsumer;
import java.util.Map;
import java.util.TreeMap;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Bütün sayılar buradan değişir. Süreler saniyedir. Maç başlayınca o maçın sayıları sabitlenir. */
public final class KuleConfig {
    /** Sürelerin üst sınırı, saniye. Üst sınırlar yalnız oyunu veya sunucuyu bozacak yerde dardır. */
    private static final int DAY = 86400;
    private static final int HOUR = 3600;
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();
    /** /kule ayar ile okunup değiştirilebilen sayılar ve seçenekler: "bölüm.ad" ile. */
    private static final Map<String, ModConfigSpec.ConfigValue<?>> SETTINGS = new TreeMap<>();

    private static final ModConfigSpec.IntValue BATTLE_COUNTDOWN;
    private static final ModConfigSpec.IntValue WALL_FALL;
    private static final ModConfigSpec.BooleanValue FRIENDLY_FIRE;
    private static final ModConfigSpec.IntValue AREA_LENGTH;
    private static final ModConfigSpec.IntValue AREA_WIDTH;
    private static final ModConfigSpec.IntValue STRIP_WIDTH;
    private static final ModConfigSpec.IntValue OUTER_WALL;
    private static final ModConfigSpec.IntValue MIDDLE_WALL;
    private static final ModConfigSpec.IntValue FLIGHT_CEILING;
    private static final ModConfigSpec.IntValue UNDERGROUND;
    public static final ModConfigSpec.IntValue BUFFER;
    public static final ModConfigSpec.IntValue BUILD_MILLIS;
    public static final ModConfigSpec.IntValue LIVES_PER_PLAYER;
    private static final ModConfigSpec.IntValue SPAWN_PROTECTION;
    private static final ModConfigSpec.IntValue RETURN_PROTECTION;
    private static final ModConfigSpec.IntValue AUTO_RESPAWN;
    public static final ModConfigSpec.BooleanValue IRON_SET;
    public static final ModConfigSpec.BooleanValue HIDE_CHUNKS;
    public static final ModConfigSpec.BooleanValue CUSTOM_IMAGES;
    public static final ModConfigSpec.BooleanValue SHOW_WAR_HUD;
    public static final ModConfigSpec.IntValue AIM_SENSITIVITY;
    public static final ModConfigSpec.BooleanValue HIDE_CLOSED;
    public static final ModConfigSpec.IntValue BACKUP_INTERVAL;
    public static final ModConfigSpec.IntValue BACKUP_KEEP;
    public static final ModConfigSpec.IntValue VOTE_TIME;
    public static final ModConfigSpec.IntValue BENCH_TIME;
    public static final ModConfigSpec.BooleanValue ASK_PAUSE;
    public static final ModConfigSpec.BooleanValue SHOW_ENABLED;
    public static final ModConfigSpec.IntValue SHOW_BOMB;
    public static final ModConfigSpec.IntValue SHOW_STAGE;
    public static final ModConfigSpec.BooleanValue SHOW_CUSTOM_MUSIC;
    public static final ModConfigSpec.IntValue SHOW_MUSIC_VOLUME;
    public static final ModConfigSpec.BooleanValue SHOW_MUTE_OTHERS;
    public static final ModConfigSpec.BooleanValue SHOW_SOFT_FLASH;
    /** Maçın kurallarına kopyalanan ayarlar. */
    private static final List<Consumer<Rules>> RULES = new ArrayList<>();
    public static final ModConfigSpec.ConfigValue<List<? extends String>> KIT;

    static {
        B.push("match");
        BATTLE_COUNTDOWN = B.comment("Bütün takımlar hazır olunca geri sayım").defineInRange("battle_countdown", 10, 3, HOUR);
        WALL_FALL = B.comment("Orta duvarın inişi ve donanımın dağıtılması").defineInRange("wall_fall", 5, 2, 600);
        FRIENDLY_FIRE = B.comment("Takım arkadaşına hasar").define("friendly_fire", false);
        B.pop().push("arena");
        // Arena ölçüleri dünyanın yüksekliğine ve arenalar arası uzaklığa bağlıdır, ArenaSettings.problem ile aynı kalmalı.
        AREA_LENGTH = B.comment("Takım alanının orta duvara dik uzunluğu (orta boy)").defineInRange("area_length", 51, 9, 256);
        AREA_WIDTH = B.comment("Takım alanının orta duvar boyunca genişliği (orta boy)").defineInRange("area_width", 83, 9, 256);
        STRIP_WIDTH = B.comment("Boş şerit. 31 (veya 15) değeri takım alanlarını oyunun 16'lık parçalarına oturtur").defineInRange("strip_width", 31, 4, 64);
        OUTER_WALL = B.defineInRange("outer_wall_height", 64, 8, 255);
        MIDDLE_WALL = B.defineInRange("middle_wall_height", 96, 8, 255);
        FLIGHT_CEILING = B.comment("Yapımda uçuş tavanı, orta duvardan alçak olmalı").defineInRange("build_flight_ceiling", 90, 8, 254);
        UNDERGROUND = B.defineInRange("underground_depth", 100, 5, ArenaSettings.MAX_UNDERGROUND);
        BUFFER = B.comment("Rakibin blok koyamadığı tampon").defineInRange("buffer", 3, 0, 16);
        BUILD_MILLIS = B.comment("Arena kurulurken her tick harcanacak en çok süre (milisaniye)").defineInRange("build_millis_per_tick", 25, 1, 45);
        B.pop().push("respawn");
        LIVES_PER_PLAYER = B.comment("Takımın hak sayısı: en kalabalık takımın kişi sayısı çarpı bu sayı. 0 = tek can")
                .defineInRange("pool_per_player", 2, 0, 1000);
        SPAWN_PROTECTION = B.defineInRange("spawn_protection", 5, 0, DAY);
        RETURN_PROTECTION = B.comment("Oyuna dönünce yakında rakip varsa korunma").defineInRange("return_protection", 3, 0, DAY);
        AUTO_RESPAWN = B.comment("Ayakta kimse kalmayınca birinin kendiliğinden canlanma süresi").defineInRange("auto_respawn_when_wiped", 60, 1, DAY);
        IRON_SET = B.comment("Zırhı hiç kalmayan oyuncu canlanırken demir set alır").define("iron_set_if_no_armor", true);
        B.pop().push("kit");
        KIT = B.comment("Oyuncu başına başlangıç sandığı: eşya ve adet. En çok 27 yığın sığar").defineListAllowEmpty("items", List.of(
                "kulesavasi:team_helmet 2", "kulesavasi:team_chestplate 2", "kulesavasi:team_leggings 2", "kulesavasi:team_boots 2",
                "minecraft:diamond_sword 1", "minecraft:diamond_axe 1", "minecraft:diamond_pickaxe 1", "minecraft:shield 1",
                "minecraft:bow 3", "minecraft:spectral_arrow 192", "minecraft:golden_apple 192", "minecraft:cooked_beef 64",
                "minecraft:tnt 128", "minecraft:flint_and_steel 1", "minecraft:water_bucket 1", "minecraft:writable_book 1"),
                () -> "minecraft:stone 1", value -> value instanceof String text && text.matches("\\S+ \\d+"));
        B.pop().push("build");
        HIDE_CHUNKS = B.comment("Yapımda rakip alan oyuncunun bilgisayarına hiç gönderilmez").define("hide_enemy_chunks", true);
        CUSTOM_IMAGES = B.comment("Oyun içi Resim Panosu bloklarında özel görsel yüklemeye izin verir").define("custom_images", true);
        SHOW_WAR_HUD = B.comment("Sol üstteki savaş durum panelini bu istemcide gösterir").define("show_war_hud", true);
        AIM_SENSITIVITY = B.comment("Nişan alırken fare hızı, yüzde. 100: yakınlaşma ne olursa olsun ekrandaki hız aynı kalır. Bu istemcide geçerlidir")
                .defineInRange("aim_sensitivity", 100, 20, 1000);
        HIDE_CLOSED = B.comment("Savaşta rakip alandaki her yanı kapalı bloklar taş olarak gönderilir").define("hide_closed_blocks", true);
        BACKUP_INTERVAL = B.comment("Yapımda kendiliğinden yedek aralığı").defineInRange("backup_interval", 600, 30, DAY);
        BACKUP_KEEP = B.comment("Saklanan yedek sayısı, en eskisi silinir. Arşiv bu sayıya girmez, hiç silinmez").defineInRange("backup_keep", 100, 5, 1000);
        B.pop().push("vote");
        VOTE_TIME = B.comment("Oylamanın açık kaldığı süre").defineInRange("vote_time", 60, 10, HOUR);
        ASK_PAUSE = B.comment("Savaşta biri kopunca durdurma kendiliğinden sorulur").define("ask_pause_on_disconnect", true);
        B.pop().push("rounds");
        count("rounds", "Oynanacak raunt sayısı. 0 = kurucu bitirene kadar", 0, 0, 1000, (rules, value) -> rules.rounds = value);
        time("next_round_delay", "Raunt bitince tamire kendiliğinden geçiş", 20, 5, DAY, (rules, value) -> rules.nextRoundDelay = value);
        B.pop().push("reward");
        count("kill", "Öldürmenin kazandırdığı hak", 1, 0, 1000, (rules, value) -> rules.killReward = value);
        count("kill_behind", "Geride olan takımın öldürmesi", 2, 0, 1000, (rules, value) -> rules.killRewardBehind = value);
        time("repeat_kill", "Aynı oyuncu bu süre içinde yeniden ölürse hak gelmez", 120, 0, DAY, (rules, value) -> rules.repeatKill = value);
        flag("objective", "Hedef Karakolu savaş başından beri ele geçirilebilir", true, (rules, value) -> rules.objective = value);
        count("idle_reward", "Hedef Karakolu'nu her ele geçirmenin kazandırdığı hak", 2, 0, 1000, (rules, value) -> rules.idleReward = value);
        time("idle_hold", "Hedef Karakolu'nu ele geçirmek için tek başına tutma süresi", 30, 1, DAY, (rules, value) -> rules.idleHold = value);
        B.pop().push("downed");
        flag("enabled", "Canı biten oyuncu önce yere düşer", true, (rules, value) -> rules.downed = value);
        time("time", "Dövüşte yerde kalma süresi", 30, 1, DAY, (rules, value) -> rules.downTime = value);
        time("trap_time", "Tuzakta yerde kalma süresi", 180, 1, DAY, (rules, value) -> rules.trapDownTime = value);
        time("revive", "Kaldırma süresi", 5, 1, DAY, (rules, value) -> rules.reviveTime = value);
        count("revive_hearts", "Kaldırılan oyuncunun kalbi. 10 üstü altın kalp olarak eklenir", 3, 1, 100, (rules, value) -> rules.reviveHearts = value);
        time("finish", "Rakibin yanında bekleyip bitirme veya esir alma süresi", 5, 1, DAY, (rules, value) -> rules.finishTime = value);
        count("per_life", "Bir canda kaç kez yere düşülür", 1, 0, 1000, (rules, value) -> rules.downsPerLife = value);
        time("fire_grace", "Kalkan oyuncunun ateş ve lav koruması", 5, 0, DAY, (rules, value) -> rules.fireGrace = value);
        flag("solo", "Tek kişilik takımda da yere düşülür", false, (rules, value) -> rules.soloDowned = value);
        B.pop().push("captives");
        flag("enabled", "Yere düşen rakip esir alınabilir", true, (rules, value) -> rules.captives = value);
        time("hold", "Esirlik süresi, sonunda ölmüş sayılır", 300, 10, DAY, (rules, value) -> rules.holdTime = value);
        time("rescue", "Zindandan kurtarma süresi", 5, 1, DAY, (rules, value) -> rules.rescueTime = value);
        B.pop().push("objects");
        flag("dog_tags", "Ölen oyuncudan künye düşer", true, (rules, value) -> rules.dogTags = value);
        time("dog_tag_time", "Künyenin ömrü", 120, 10, DAY, (rules, value) -> rules.dogTagTime = value);
        flag("banners", "Her kulede bir sancak durur", true, (rules, value) -> rules.banners = value);
        count("banner_reward", "Götürülen sancağın kazandırdığı hak", 2, 0, 1000, (rules, value) -> rules.bannerReward = value);
        time("banner_take", "Sancağı yerinden alma süresi", 5, 0, DAY, (rules, value) -> rules.bannerTake = value);
        time("banner_return", "Düşen sancağın kendiliğinden dönüşü", 60, 5, DAY, (rules, value) -> rules.bannerDropReturn = value);
        time("banner_away", "Götürülen sancağın yerine gelişi", 600, 10, DAY, (rules, value) -> rules.bannerAway = value);
        B.pop().push("fight");
        flag("last_stand", "Hakkı biten takımın son oyuncusu bir kez güçlenir", true, (rules, value) -> rules.lastStand = value);
        time("last_stand_time", "Son direnişin süresi", 60, 5, DAY, (rules, value) -> rules.lastStandTime = value);
        time("resume_countdown", "Durdurmadan sonra geri sayım", 5, 1, HOUR, (rules, value) -> rules.resumeCountdown = value);
        time("stuck_time", "Hapis tuzağında kalan bu süreden sonra hak harcayıp çıkabilir", 120, 10, DAY, (rules, value) -> rules.stuckTime = value);
        BENCH_TIME = B.comment("Zırh tezgâhının bir parçayı sıfırdan tam onarma süresi").defineInRange("armor_bench_time", 600, 10, DAY);
        B.pop().push("traps");
        count("charges", "Çekirdeğin raunt başına çalışma sayısı", 3, 1, 1000, (rules, value) -> rules.trapCharges = value);
        time("recharge", "Çekirdeğin iki çalışması arasındaki süre", 20, 1, DAY, (rules, value) -> rules.trapRecharge = value);
        // Çekirdek listesi tek pakette gider, daha çoğu oyuncuyu sunucudan düşürebilir.
        count("max_cores", "Takım başına çekirdek sınırı", 256, 1, 1024, (rules, value) -> rules.maxCores = value);
        flag("need_generator", "Parçalar kule jeneratörüyle çalışır", true, (rules, value) -> rules.trapsNeedGenerator = value);
        time("generator_break", "Rakibin jeneratörü bozma süresi", 8, 1, DAY, (rules, value) -> rules.generatorBreak = value);
        time("generator_fix", "Sahibinin onarma süresi", 20, 1, DAY, (rules, value) -> rules.generatorFix = value);
        time("generator_down", "Bozulan jeneratörün kapalı kaldığı süre", 180, 5, DAY, (rules, value) -> rules.generatorDown = value);
        time("generator_safe", "Bozulduktan sonra yeniden bozulamadığı süre", 600, 0, DAY, (rules, value) -> rules.generatorSafe = value);
        B.pop().push("guns");
        flag("guns", "Tabanca, tüfek, pompalı, nişancı ve mermi kalkanı", true, (rules, value) -> rules.guns = value);
        count("start_clips", "Raunt başında kişi başı şarjör", 2, 0, 256, (rules, value) -> rules.clipsStart = value);
        time("rack_every", "Mermi rafının kişi başı şarjör üretme aralığı", 300, 10, DAY, (rules, value) -> rules.clipEvery = value);
        count("rack_max", "Rafta kişi başı birikecek en çok şarjör", 3, 1, 256, (rules, value) -> rules.clipMax = value);
        count("clips_per_kill", "Rakip öldürene şarjör", 1, 0, 64, (rules, value) -> rules.clipsPerKill = value);
        B.pop().push("shop");
        flag("shop", "Savaş atölyesi, puanlar ve ikmal sandığı", true, (rules, value) -> rules.shop = value);
        count("points_kill", "Rakip öldürmenin puanı", 10, 0, 10000, (rules, value) -> rules.pointsKill = value);
        count("points_trap", "Tuzakla yere düşürmenin puanı", 8, 0, 10000, (rules, value) -> rules.pointsTrap = value);
        count("points_revive", "Kaldırmanın veya künye getirmenin puanı", 5, 0, 10000, (rules, value) -> rules.pointsRevive = value);
        count("points_rescue", "Esir kurtarmanın puanı", 10, 0, 10000, (rules, value) -> rules.pointsRescue = value);
        count("points_crate", "İkmal sandığı açmanın puanı", 10, 0, 10000, (rules, value) -> rules.pointsCrate = value);
        count("points_sabotage", "Jeneratör bozmanın puanı", 8, 0, 10000, (rules, value) -> rules.pointsSabotage = value);
        count("points_banner", "Rakip sancağını getirmenin puanı", 15, 0, 10000, (rules, value) -> rules.pointsBanner = value);
        count("points_capture", "Karakol veya Gözetleme Kulesi ele geçirme puanı", 15, 0, 10000, (rules, value) -> rules.pointsCapture = value);
        count("points_hold", "Ele geçirilmiş noktayı elde tutma ek pasif puanı", 2, 0, 10000, (rules, value) -> rules.pointsHold = value);
        time("points_hold_every", "Ele geçirilmiş nokta pasif puan aralığı", 30, 5, DAY, (rules, value) -> rules.pointsHoldEvery = value);
        count("points_carry", "Sonraki raunda geçebilecek en çok puan", 30, 0, 1000000, (rules, value) -> rules.pointsCarry = value);
        time("crate_every", "İkmal sandığı aralığı", 1200, 60, DAY, (rules, value) -> rules.crateEvery = value);
        time("repair_time", "Onarım kitinin 5 x 5 alanı örme süresi", 30, 1, DAY, (rules, value) -> rules.repairTime = value);
        B.pop().push("clones");
        flag("clones", "Klon cihazı ve keşif haritası", true, (rules, value) -> rules.clones = value);
        time("auto_time", "Klonun kendi başına süresi", 210, 10, DAY, (rules, value) -> rules.cloneAuto = value);
        time("control_time", "Klonu gözünden yönetme süresi", 150, 10, DAY, (rules, value) -> rules.cloneControl = value);
        time("wait", "Yeni klon için bekleme", 120, 0, DAY, (rules, value) -> rules.cloneWait = value);
        // Her klon saniyede bir yol arar, daha çoğu sunucuyu yavaşlatır.
        count("max", "Kişi başı aynı anda klon", 2, 1, 8, (rules, value) -> rules.cloneMax = value);
        time("leave_body", "Savaşta çıkan oyuncunun bedeni bu kadar saniye arenada kalır, 0 kapalı", 0, 0, DAY, (rules, value) -> rules.leaveBody = value);
        B.pop().push("extras");
        flag("roles", "Kurtarıcı, mühendis ve okçu rolleri", true, (rules, value) -> rules.roles = value);
        flag("watch_point", "Şeritteki gözetleme noktası", true, (rules, value) -> rules.watch = value);
        flag("truces", "Ateşkes oylaması", true, (rules, value) -> rules.truces = value);
        time("truce_time", "Ateşkes süresi", 300, 30, DAY, (rules, value) -> rules.truceTime = value);
        B.pop().push("explosives");
        count("big_per_round", "Takım başına rauntta büyük TNT", 4, 0, 10000, (rules, value) -> rules.bigBlasts = value);
        count("fire_per_round", "Takım başına rauntta ateş TNT'si", 8, 0, 10000, (rules, value) -> rules.fireBlasts = value);
        flag("breacher", "Kule delici: tek bir sağlam bloğu kırar", true, (rules, value) -> rules.breacher = value);
        flag("special_tnt_in_build", "Yapımda özel TNT depolama izni (kapalıyken yalnız savaşta alınabilir)", false, (rules, value) -> rules.specialTntInBuild = value);
        count("breach_tnt_price", "Kule Delici TNT atölye fiyatı (puan)", 150, 1, 1000000, (rules, value) -> rules.breachTntPrice = value);
        B.pop().push("show");
        SHOW_ENABLED = B.comment("Raunt sonunda bomba ve kazanan sahnesi. Harita ve eşyalar değişmez, yalnız ekranda görünür").define("enabled", true);
        SHOW_BOMB = B.comment("Bomba sahnesinin süresi").defineInRange("bomb_seconds", 18, 10, 40);
        SHOW_STAGE = B.comment("Kazanan sahnesinin süresi").defineInRange("stage_seconds", 30, 10, 90);
        SHOW_CUSTOM_MUSIC = B.comment("Oyuncular sahne için kendi müziğini yükleyebilir").define("custom_music", true);
        SHOW_MUSIC_VOLUME = B.comment("Sahne müziğinin sesi, yüzde. Bu istemcide geçerlidir").defineInRange("music_volume", 80, 0, 100);
        SHOW_MUTE_OTHERS = B.comment("Başkalarının yüklediği müzik yerine hazır müzik çalar. Bu istemcide geçerlidir").define("mute_others", false);
        SHOW_SOFT_FLASH = B.comment("Patlamanın beyaz ışığını kısar. Bu istemcide geçerlidir").define("soft_flash", false);
        B.pop();
    }

    private static void count(String name, String comment, int value, int min, int max, ObjIntConsumer<Rules> target) {
        ModConfigSpec.IntValue setting = B.comment(comment).defineInRange(name, value, min, max);
        RULES.add(rules -> target.accept(rules, setting.get()));
    }

    /** Dosyada saniye, maçta tick. */
    private static void time(String name, String comment, int value, int min, int max, ObjIntConsumer<Rules> target) {
        ModConfigSpec.IntValue setting = B.comment(comment).defineInRange(name, value, min, max);
        RULES.add(rules -> target.accept(rules, setting.get() * 20));
    }

    private static void flag(String name, String comment, boolean value, BiConsumer<Rules, Boolean> target) {
        ModConfigSpec.BooleanValue setting = B.comment(comment).define(name, value);
        RULES.add(rules -> target.accept(rules, setting.get()));
    }

    public static Rules rules() {
        Rules rules = new Rules();
        RULES.forEach(copy -> copy.accept(rules));
        return rules;
    }

    public static final ModConfigSpec SPEC = B.build();

    static {
        collect(SPEC.getValues().valueMap(), "");
    }

    private KuleConfig() {
    }

    private static void collect(Map<String, Object> values, String prefix) {
        values.forEach((name, value) -> {
            if (value instanceof ModConfigSpec.ConfigValue<?> setting) {
                if (setting.getDefault() instanceof Number || setting.getDefault() instanceof Boolean) {
                    SETTINGS.put(prefix + name, setting);
                }
            } else if (value instanceof UnmodifiableConfig section) {
                collect(section.valueMap(), prefix + name + ".");
            }
        });
    }

    public static Map<String, ModConfigSpec.ConfigValue<?>> settings() {
        return SETTINGS;
    }

    /** Sayı ayarının en küçük ve en büyük değeri; aç kapa ayarında null. */
    public static int[] range(String key) {
        ModConfigSpec.ConfigValue<?> setting = SETTINGS.get(key);
        if (setting == null || !(setting.getDefault() instanceof Integer)) {
            return null;
        }
        ModConfigSpec.Range<Integer> range = setting.getSpec().getRange();
        return range == null ? null : new int[] {range.getMin(), range.getMax()};
    }

    /** Ayarı değiştirip dosyaya yazar. Değer türüne veya aralığa uymuyorsa false. */
    @SuppressWarnings("unchecked")
    public static boolean change(String key, String text) {
        ModConfigSpec.ConfigValue<Object> setting = (ModConfigSpec.ConfigValue<Object>) SETTINGS.get(key);
        Object value;
        try {
            value = switch (setting.getDefault()) {
                case Boolean ignored -> text.equals("true") || text.equals("acik") ? Boolean.TRUE : text.equals("false") || text.equals("kapali") ? Boolean.FALSE : null;
                case Integer ignored -> Integer.valueOf(text);
                case Double ignored -> Double.valueOf(text);
                default -> null;
            };
        } catch (NumberFormatException e) {
            return false;
        }
        if (value == null || !setting.getSpec().test(value)) {
            return false;
        }
        setting.set(value);
        setting.save();
        return true;
    }

    public static ArenaSettings arena(int teams) {
        // 5 ve daha çok takımda alanlar karedir.
        return new ArenaSettings(teams, teams > 4 ? ArenaSettings.MANY : AREA_LENGTH.get(), teams > 4 ? ArenaSettings.MANY : AREA_WIDTH.get(), STRIP_WIDTH.get(), BUFFER.get(), OUTER_WALL.get(),
                MIDDLE_WALL.get(), FLIGHT_CEILING.get(), UNDERGROUND.get(), ArenaSettings.GROUND_Y);
    }

    public static MatchOptions options() {
        return new MatchOptions(BATTLE_COUNTDOWN.get() * 20, WALL_FALL.get() * 20, LIVES_PER_PLAYER.get(), SPAWN_PROTECTION.get() * 20,
                RETURN_PROTECTION.get() * 20, AUTO_RESPAWN.get() * 20, FRIENDLY_FIRE.get());
    }
}
