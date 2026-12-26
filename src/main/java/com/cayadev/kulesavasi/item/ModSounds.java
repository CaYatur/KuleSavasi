package com.cayadev.kulesavasi.item;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.gun.Gun;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Modun kendi sesleri. Dosyaları araclar/sesler.py üretir. */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, KuleSavasi.ID);

    public static final Supplier<SoundEvent> PISTOL = sound("gun.pistol");
    public static final Supplier<SoundEvent> RIFLE = sound("gun.rifle");
    public static final Supplier<SoundEvent> SHOTGUN = sound("gun.shotgun");
    public static final Supplier<SoundEvent> SNIPER = sound("gun.sniper");
    public static final Supplier<SoundEvent> RELOAD = sound("gun.reload");
    public static final Supplier<SoundEvent> EMPTY = sound("gun.empty");
    public static final Supplier<SoundEvent> SHIELD_HIT = sound("shield.hit");
    public static final Supplier<SoundEvent> SHIELD_BREAK = sound("shield.break");

    private ModSounds() {
    }

    private static Supplier<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(KuleSavasi.id(name)));
    }

    public static SoundEvent of(Gun gun) {
        return switch (gun) {
            case PISTOL -> PISTOL.get();
            case RIFLE -> RIFLE.get();
            case SHOTGUN -> SHOTGUN.get();
            case SNIPER -> SNIPER.get();
        };
    }
}
