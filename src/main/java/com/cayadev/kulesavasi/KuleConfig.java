package com.cayadev.kulesavasi;

import com.cayadev.kulesavasi.core.ArenaSettings;
import com.cayadev.kulesavasi.core.MatchOptions;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Bütün sayılar buradan değişir. Süreler saniyedir. Maç başlayınca o maçın sayıları sabitlenir. */
public final class KuleConfig {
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
    private static final ModConfigSpec.IntValue LIVES_PER_PLAYER;
    private static final ModConfigSpec.IntValue SPAWN_PROTECTION;
    private static final ModConfigSpec.IntValue RETURN_PROTECTION;
    private static final ModConfigSpec.IntValue AUTO_RESPAWN;
    public static final ModConfigSpec.BooleanValue IRON_SET;
    public static final ModConfigSpec.BooleanValue HIDE_CHUNKS;
    public static final ModConfigSpec.BooleanValue HIDE_CLOSED;
    public static final ModConfigSpec.IntValue BACKUP_INTERVAL;
    public static final ModConfigSpec.IntValue BACKUP_KEEP;
    public static final ModConfigSpec.IntValue VOTE_TIME;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> KIT;

    static {
        B.push("match");
        BATTLE_COUNTDOWN = B.comment("Bütün takımlar hazır olunca geri sayım").defineInRange("battle_countdown", 10, 3, 120);
        WALL_FALL = B.comment("Orta duvarın inişi ve donanımın dağıtılması").defineInRange("wall_fall", 5, 2, 60);
        FRIENDLY_FIRE = B.comment("Takım arkadaşına hasar").define("friendly_fire", false);
        B.pop().push("arena");
        AREA_LENGTH = B.comment("Takım alanının orta duvara dik uzunluğu (orta boy)").defineInRange("area_length", 51, 9, 256);
        AREA_WIDTH = B.comment("Takım alanının orta duvar boyunca genişliği (orta boy)").defineInRange("area_width", 83, 9, 256);
        STRIP_WIDTH = B.comment("Boş şerit. 15 değeri takım alanlarını oyunun 16'lık parçalarına oturtur").defineInRange("strip_width", 15, 4, 64);
        OUTER_WALL = B.defineInRange("outer_wall_height", 64, 8, 200);
        MIDDLE_WALL = B.defineInRange("middle_wall_height", 96, 8, 255);
        FLIGHT_CEILING = B.comment("Yapımda uçuş tavanı, orta duvardan alçak olmalı").defineInRange("build_flight_ceiling", 90, 8, 250);
        UNDERGROUND = B.defineInRange("underground_depth", 100, 5, ArenaSettings.MAX_UNDERGROUND);
        BUFFER = B.comment("Rakibin blok koyamadığı tampon").defineInRange("buffer", 3, 0, 16);
        BUILD_MILLIS = B.comment("Arena kurulurken her tick harcanacak en çok süre (milisaniye)").defineInRange("build_millis_per_tick", 25, 1, 45);
        B.pop().push("respawn");
        LIVES_PER_PLAYER = B.comment("Takımın hak sayısı: en kalabalık takımın kişi sayısı çarpı bu sayı. 0 = tek can")
                .defineInRange("pool_per_player", 3, 0, 100);
        SPAWN_PROTECTION = B.defineInRange("spawn_protection", 5, 0, 60);
        RETURN_PROTECTION = B.comment("Oyuna dönünce yakında rakip varsa korunma").defineInRange("return_protection", 3, 0, 60);
        AUTO_RESPAWN = B.comment("Ayakta kimse kalmayınca birinin kendiliğinden canlanma süresi").defineInRange("auto_respawn_when_wiped", 60, 1, 3600);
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
        HIDE_CLOSED = B.comment("Savaşta rakip alandaki her yanı kapalı bloklar taş olarak gönderilir").define("hide_closed_blocks", true);
        BACKUP_INTERVAL = B.comment("Yapımda kendiliğinden yedek aralığı").defineInRange("backup_interval", 600, 30, 7200);
        BACKUP_KEEP = B.comment("Saklanan yedek sayısı, en eskisi silinir. Arşiv bu sayıya girmez, hiç silinmez").defineInRange("backup_keep", 100, 5, 1000);
        B.pop().push("vote");
        VOTE_TIME = B.comment("Oylamanın açık kaldığı süre").defineInRange("vote_time", 60, 10, 600);
        B.pop();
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
        return new ArenaSettings(teams, AREA_LENGTH.get(), AREA_WIDTH.get(), STRIP_WIDTH.get(), BUFFER.get(), OUTER_WALL.get(),
                MIDDLE_WALL.get(), FLIGHT_CEILING.get(), UNDERGROUND.get(), ArenaSettings.GROUND_Y);
    }

    public static MatchOptions options() {
        return new MatchOptions(BATTLE_COUNTDOWN.get() * 20, WALL_FALL.get() * 20, LIVES_PER_PLAYER.get(), SPAWN_PROTECTION.get() * 20,
                RETURN_PROTECTION.get() * 20, AUTO_RESPAWN.get() * 20, FRIENDLY_FIRE.get());
    }
}
