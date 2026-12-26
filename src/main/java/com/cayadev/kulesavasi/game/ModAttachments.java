package com.cayadev.kulesavasi.game;

import com.cayadev.kulesavasi.KuleSavasi;
import com.cayadev.kulesavasi.core.Blast;
import com.mojang.serialization.Codec;
import java.util.function.Supplier;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> TYPES = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, KuleSavasi.ID);

    /** Oyuncunun maçtan önceki hâli. Maç bitince buna döner. */
    public static final Supplier<AttachmentType<SavedPlayer>> OUTSIDE = TYPES.register("outside",
            () -> AttachmentType.builder(() -> SavedPlayer.EMPTY).serialize(SavedPlayer.CODEC.fieldOf("value")).copyOnDeath().build());

    /** Rauntlar arasında tamir sürerken saklanan savaş eşyası. */
    public static final Supplier<AttachmentType<SavedPlayer>> BATTLE_GEAR = TYPES.register("battle_gear",
            () -> AttachmentType.builder(() -> SavedPlayer.EMPTY).serialize(SavedPlayer.CODEC.fieldOf("value")).copyOnDeath().build());

    /** TNT, ok ve düşen blok gibi varlıkların kimden geldiği. */
    public static final Supplier<AttachmentType<Origin>> ORIGIN = TYPES.register("origin",
            () -> AttachmentType.builder(() -> Origin.NONE).serialize(Origin.CODEC.fieldOf("value")).build());

    /** TNT gibi yanan özel patlayıcının türü. */
    public static final Supplier<AttachmentType<Blast>> BLAST = TYPES.register("blast",
            () -> AttachmentType.builder(() -> Blast.PUSH).serialize(Codec.STRING.xmap(Blast::valueOf, Blast::name).fieldOf("value")).build());

    private ModAttachments() {
    }
}
