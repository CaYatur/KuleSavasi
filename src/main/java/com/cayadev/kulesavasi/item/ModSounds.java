package com.cayadev.kulesavasi.item;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.gun.Gun;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Modun kendi katmanlı FPS ses paketi. Silah seslerini tools/silah/ses.py, ötekileri tools/gen_gun_sounds.py üretir. */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, KuleSavasi.ID);

    // Yakın silah atışları
    public static final Supplier<SoundEvent> PISTOL = sound("gun.pistol");
    public static final Supplier<SoundEvent> DEAGLE = sound("gun.deagle");
    public static final Supplier<SoundEvent> MP5 = sound("gun.mp5");
    public static final Supplier<SoundEvent> VECTOR = sound("gun.vector");
    public static final Supplier<SoundEvent> RIFLE = sound("gun.rifle");
    public static final Supplier<SoundEvent> AK47 = sound("gun.ak47");
    public static final Supplier<SoundEvent> SHOTGUN = sound("gun.shotgun");
    public static final Supplier<SoundEvent> MK14 = sound("gun.mk14");
    public static final Supplier<SoundEvent> SNIPER = sound("gun.sniper");
    public static final Supplier<SoundEvent> M249 = sound("gun.m249");
    public static final Supplier<SoundEvent> RPG_FIRE = sound("gun.rpg_fire");

    // Susturulmuş atışlar
    public static final Supplier<SoundEvent> SUPPRESSED_LIGHT = sound("gun.suppressed_light");
    public static final Supplier<SoundEvent> SUPPRESSED_RIFLE = sound("gun.suppressed_rifle");
    public static final Supplier<SoundEvent> SUPPRESSED_HEAVY = sound("gun.suppressed_heavy");

    // Uzak savaş alanı yankıları (32+ blok)
    public static final Supplier<SoundEvent> DISTANT_LIGHT = sound("gun.distant_light");
    public static final Supplier<SoundEvent> DISTANT_RIFLE = sound("gun.distant_rifle");
    public static final Supplier<SoundEvent> DISTANT_HEAVY = sound("gun.distant_heavy");

    // Mekanik doldurma & kontrol sesleri
    public static final Supplier<SoundEvent> MAG_OUT = sound("gun.mag_out");
    public static final Supplier<SoundEvent> MAG_IN = sound("gun.mag_in");
    public static final Supplier<SoundEvent> BOLT_PULL = sound("gun.bolt_pull");
    public static final Supplier<SoundEvent> BOLT_RELEASE = sound("gun.bolt_release");
    public static final Supplier<SoundEvent> SHOTGUN_SHELL = sound("gun.shotgun_shell");
    public static final Supplier<SoundEvent> SHOTGUN_PUMP = sound("gun.shotgun_pump");
    public static final Supplier<SoundEvent> FIRE_MODE_CLICK = sound("gun.fire_mode_click");
    public static final Supplier<SoundEvent> ATTACH_SNAP = sound("gun.attach_snap");
    public static final Supplier<SoundEvent> SHELL_CLINK = sound("gun.shell_clink");
    public static final Supplier<SoundEvent> RELOAD = sound("gun.reload");
    public static final Supplier<SoundEvent> EMPTY = sound("gun.empty");

    public static final Supplier<SoundEvent> SHELL_HULL = sound("gun.shell_hull");
    public static final Supplier<SoundEvent> DRAW = sound("gun.draw");

    // Atıştan sonra yayılan yankı
    public static final Supplier<SoundEvent> TAIL_LIGHT = sound("gun.tail_light");
    public static final Supplier<SoundEvent> TAIL_HEAVY = sound("gun.tail_heavy");
    public static final Supplier<SoundEvent> TAIL_INDOOR = sound("gun.tail_indoor");

    // Merminin çarptığı yüzey, yanından geçen ve seken mermi
    public static final Supplier<SoundEvent> IMPACT_STONE = sound("gun.impact_stone");
    public static final Supplier<SoundEvent> IMPACT_METAL = sound("gun.impact_metal");
    public static final Supplier<SoundEvent> IMPACT_WOOD = sound("gun.impact_wood");
    public static final Supplier<SoundEvent> IMPACT_SOFT = sound("gun.impact_soft");
    public static final Supplier<SoundEvent> IMPACT_GLASS = sound("gun.impact_glass");
    public static final Supplier<SoundEvent> WHIZ = sound("gun.whiz");
    public static final Supplier<SoundEvent> RICOCHET = sound("gun.ricochet");

    // Bombalar & Zırh Plakası
    public static final Supplier<SoundEvent> GRENADE_PIN = sound("gun.grenade_pin");
    public static final Supplier<SoundEvent> GRENADE_BOUNCE = sound("gun.grenade_bounce");
    public static final Supplier<SoundEvent> FLASH_BANG = sound("gun.flash_bang");
    public static final Supplier<SoundEvent> FLASH_RING = sound("gun.flash_ring");
    public static final Supplier<SoundEvent> MOLOTOV_SHATTER = sound("gun.molotov_shatter");
    public static final Supplier<SoundEvent> SMOKE_HISS = sound("gun.smoke_hiss");
    public static final Supplier<SoundEvent> ARMOR_PLATE = sound("gun.armor_plate");

    // CoD Hitmarker & Kalkan
    public static final Supplier<SoundEvent> HIT_BODY = sound("gun.hit_body");
    public static final Supplier<SoundEvent> HIT_SHIELD_BREAK = sound("gun.hit_shield_break");
    public static final Supplier<SoundEvent> HIT_HEADSHOT = sound("gun.hit_headshot");
    public static final Supplier<SoundEvent> HIT_KILL = sound("gun.hit_kill");
    public static final Supplier<SoundEvent> SHIELD_HIT = sound("shield.hit");
    public static final Supplier<SoundEvent> SHIELD_BREAK = sound("shield.break");

    private ModSounds() {
    }

    private static Supplier<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(KuleSavasi.id(name)));
    }

    public static SoundEvent of(Gun gun) {
        return of(gun, false);
    }

    public static SoundEvent of(Gun gun, boolean suppressed) {
        if (suppressed && gun.supportsSuppressor()) {
            return switch (gun) {
                case PISTOL, MP5, VECTOR -> SUPPRESSED_LIGHT.get();
                case RIFLE, AK47 -> SUPPRESSED_RIFLE.get();
                default -> SUPPRESSED_HEAVY.get();
            };
        }
        return switch (gun) {
            case PISTOL -> PISTOL.get();
            case DEAGLE -> DEAGLE.get();
            case MP5 -> MP5.get();
            case VECTOR -> VECTOR.get();
            case RIFLE -> RIFLE.get();
            case AK47 -> AK47.get();
            case SHOTGUN -> SHOTGUN.get();
            case MK14 -> MK14.get();
            case SNIPER -> SNIPER.get();
            case M249 -> M249.get();
            case RPG7 -> RPG_FIRE.get();
        };
    }

    public static SoundEvent distantOf(Gun gun) {
        return switch (gun) {
            case PISTOL, MP5, VECTOR -> DISTANT_LIGHT.get();
            case RIFLE, AK47, M249 -> DISTANT_RIFLE.get();
            default -> DISTANT_HEAVY.get();
        };
    }
}
