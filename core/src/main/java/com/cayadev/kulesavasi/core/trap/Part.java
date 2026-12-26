package com.cayadev.kulesavasi.core.trap;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Tuzak çekirdeğine takılan 80 parça: 20 tetik, 40 etki, 12 bağ, 8 kaplama. */
public enum Part {
    PRESSURE(Kind.TRIGGER, "stone_pressure_plate"),
    LASER(Kind.TRIGGER, "tripwire_hook", true),
    PROXIMITY(Kind.TRIGGER, "sculk_sensor", 1, 6, 3, Unit.BLOCKS),
    JUMP(Kind.TRIGGER, "rabbit_foot", 1, 4, 2, Unit.BLOCKS),
    STAND(Kind.TRIGGER, "clock", 1, 10, 3, Unit.SECONDS),
    CLIMB(Kind.TRIGGER, "ladder", true),
    SPRINT(Kind.TRIGGER, "sugar", 2, 10, 5, Unit.BLOCKS),
    GUNSHOT(Kind.TRIGGER, "crossbow", 4, 24, 12, Unit.BLOCKS),
    SWING(Kind.TRIGGER, "iron_sword", 2, 10, 5, Unit.BLOCKS),
    LOOK(Kind.TRIGGER, "ender_eye", 1, 5, 1, Unit.SECONDS),
    CHEST_OPEN(Kind.TRIGGER, "chest", true),
    CHEST_TAKE(Kind.TRIGGER, "hopper", true),
    DOOR_OPEN(Kind.TRIGGER, "oak_door", true),
    SWITCH(Kind.TRIGGER, "lever", true),
    CROWD(Kind.TRIGGER, "player_head", 2, 4, 2, Unit.COUNT),
    SECOND(Kind.TRIGGER, "repeater"),
    RETURNING(Kind.TRIGGER, "compass"),
    LOW_HEALTH(Kind.TRIGGER, "spider_eye", 1, 9, 5, Unit.HEARTS),
    BANNER(Kind.TRIGGER, "white_banner"),
    REMOTE(Kind.TRIGGER, "stone_button", 1, 9, 1, Unit.CHANNEL),
    SNARE(Kind.MOVE, "iron_trapdoor", 1, 3, 3, Unit.SECONDS),
    WEB(Kind.MOVE, "cobweb", 1, 3, 3, Unit.SECONDS),
    STICKY(Kind.MOVE, "slime_block", 1, 12, 6, Unit.SECONDS),
    ICE(Kind.MOVE, "packed_ice", 2, 20, 10, Unit.SECONDS),
    CONVEYOR(Kind.MOVE, "magma_cream", 1, 15, 8, Unit.SECONDS),
    PITFALL(Kind.MOVE, "sand", 1, 10, 5, Unit.SECONDS),
    LAUNCH(Kind.MOVE, "piston", 2, 10, 6, Unit.BLOCKS),
    SHOVE(Kind.MOVE, "sticky_piston", 2, 10, 5, Unit.BLOCKS),
    PULL(Kind.MOVE, "lead", 1, 4, 2, Unit.SECONDS),
    LEVITATE(Kind.MOVE, "shulker_shell", 1, 6, 3, Unit.SECONDS),
    WALL_CLOSE(Kind.MOVE, "iron_bars", 3, 20, 20, Unit.SECONDS),
    WALL_PUSH(Kind.MOVE, "stone_brick_wall", 1, 5, 3, Unit.BLOCKS),
    CEILING(Kind.MOVE, "smooth_stone_slab", 2, 6, 4, Unit.BLOCKS),
    ONE_WAY(Kind.MOVE, "iron_door", 3, 20, 20, Unit.SECONDS),
    CAGE(Kind.MOVE, "chain", 3, 20, 20, Unit.SECONDS),
    ARROWS(Kind.DAMAGE, "arrow", 1, 8, 8, Unit.COUNT),
    SPIKES(Kind.DAMAGE, "pointed_dripstone", 1, 3, 3, Unit.HEARTS),
    FIRE(Kind.DAMAGE, "blaze_powder", 1, 10, 5, Unit.SECONDS),
    FLAME(Kind.DAMAGE, "fire_charge", 1, 5, 3, Unit.SECONDS),
    LAVA(Kind.DAMAGE, "lava_bucket", 3, 20, 20, Unit.SECONDS),
    ANVIL(Kind.DAMAGE, "anvil"),
    SHOCK(Kind.DAMAGE, "lightning_rod", 1, 3, 2, Unit.HEARTS),
    GAS(Kind.DAMAGE, "poisonous_potato", 1, 10, 6, Unit.SECONDS),
    FREEZE(Kind.DAMAGE, "powder_snow_bucket", 1, 8, 5, Unit.SECONDS),
    CHARGE(Kind.DAMAGE, "tnt"),
    FOG(Kind.TRICK, "gray_wool", 1, 15, 10, Unit.SECONDS),
    DARKNESS(Kind.TRICK, "black_wool", 1, 10, 6, Unit.SECONDS),
    FLASH(Kind.TRICK, "glowstone_dust", 1, 3, 2, Unit.SECONDS),
    SHAKE(Kind.TRICK, "bell", 1, 6, 4, Unit.SECONDS),
    REVERSE(Kind.TRICK, "recovery_compass", 1, 3, 3, Unit.SECONDS),
    ITEM_LOCK(Kind.TRICK, "tripwire_hook", 1, 3, 2, Unit.SECONDS),
    SHUFFLE(Kind.TRICK, "bundle"),
    DEAFEN(Kind.TRICK, "note_block", 2, 12, 8, Unit.SECONDS),
    MARK(Kind.TRICK, "spyglass", 2, 10, 5, Unit.SECONDS),
    FAKE_STEPS(Kind.TRICK, "leather_boots", true),
    FAKE_SHOT(Kind.TRICK, "firework_rocket", true),
    FAKE_BLAST(Kind.TRICK, "gunpowder", true),
    GHOST(Kind.TRICK, "armor_stand", 2, 10, 5, Unit.SECONDS),
    FAKE_EXIT(Kind.TRICK, "spruce_door", 3, 20, 15, Unit.SECONDS),
    WHISPER(Kind.TRICK, "goat_horn"),
    REDSTONE_IN(Kind.LINK, "redstone"),
    REDSTONE_OUT(Kind.LINK, "redstone_torch", 1, 30, 1, Unit.SECONDS),
    DELAY(Kind.LINK, "clock", 1, 60, 2, Unit.HALF_SECONDS),
    COUNTER(Kind.LINK, "comparator", 2, 10, 3, Unit.COUNT),
    SEQUENCE(Kind.LINK, "chain_command_block"),
    RANDOM(Kind.LINK, "dropper"),
    AND(Kind.LINK, "iron_ingot"),
    OR(Kind.LINK, "gold_ingot"),
    NOT(Kind.LINK, "barrier"),
    MEMORY(Kind.LINK, "book"),
    REPEAT(Kind.LINK, "music_disc_13", 1, 3, 1, Unit.COUNT),
    WIRELESS(Kind.LINK, "ender_pearl"),
    LOOKALIKE(Kind.COVER, "painting"),
    FALSE_WALL(Kind.COVER, "stone_bricks"),
    FALSE_FLOOR(Kind.COVER, "oak_planks"),
    FALSE_CHEST(Kind.COVER, "chest"),
    FALSE_DOOR(Kind.COVER, "oak_door"),
    FALSE_LEVER(Kind.COVER, "lever"),
    FALSE_TORCH(Kind.COVER, "torch"),
    UNSEEN(Kind.COVER, "glass");

    public enum Kind {
        TRIGGER, MOVE, DAMAGE, TRICK, LINK, COVER;

        public boolean effect() {
            return this == MOVE || this == DAMAGE || this == TRICK;
        }

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** Ayarlanan sayının birimi. */
    public enum Unit {
        NONE, BLOCKS, SECONDS, HALF_SECONDS, COUNT, HEARTS, CHANNEL;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private final Kind kind;
    private final String icon;
    private final int min;
    private final int max;
    private final int start;
    private final Unit unit;
    private final boolean target;

    Part(Kind kind, String icon) {
        this(kind, icon, 0, 0, 0, Unit.NONE, false);
    }

    /** @param target çalışması için işaretli bir nokta veya blok ister */
    Part(Kind kind, String icon, boolean target) {
        this(kind, icon, 0, 0, 0, Unit.NONE, target);
    }

    Part(Kind kind, String icon, int min, int max, int start, Unit unit) {
        this(kind, icon, min, max, start, unit, false);
    }

    Part(Kind kind, String icon, int min, int max, int start, Unit unit, boolean target) {
        this.kind = kind;
        this.icon = icon;
        this.min = min;
        this.max = max;
        this.start = start;
        this.unit = unit;
        this.target = target;
    }

    public Kind kind() {
        return kind;
    }

    /** Menüde gösterilen oyun eşyası. */
    public String icon() {
        return "minecraft:" + icon;
    }

    public int min() {
        return min;
    }

    public int max() {
        return max;
    }

    public int start() {
        return start;
    }

    public Unit unit() {
        return unit;
    }

    /** Ayarlanacak bir sayısı var mı. */
    public boolean adjustable() {
        return max > min;
    }

    /** İşaretli bir blok ister mi (bağlı sandık, kapı, telin ucu). */
    public boolean needsTarget() {
        return kind == Kind.TRIGGER && target;
    }

    public int clamp(int value) {
        return Math.clamp(value, min, max);
    }

    /** Süre birimindeki değeri tick'e çevirir. */
    public int ticks(int value) {
        return unit == Unit.HALF_SECONDS ? value * 10 : value * 20;
    }

    /** Oyuncuyu bir süre elinden tutan etki; toplam süresi sınırlıdır. */
    public boolean holds() {
        return this == SNARE || this == WEB || this == REVERSE || this == ITEM_LOCK;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Part parse(String key) {
        for (Part part : values()) {
            if (part.key().equals(key)) {
                return part;
            }
        }
        return null;
    }

    public static List<Part> of(Kind kind) {
        List<Part> result = new ArrayList<>();
        for (Part part : values()) {
            if (part.kind == kind) {
                result.add(part);
            }
        }
        return result;
    }
}
