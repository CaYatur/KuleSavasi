package com.cayadev.kulesavasi.net;

import com.cayadev.kulesavasi.KuleSavasi;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Savaş geri bildirim paketi (Sunucu -> İstemci):
 * - HITMARKER: 4 kademeli CoD hitmarker (0=Gövde, 1=Kalkan Kırıldı, 2=Kafa, 3=Öldürme)
 * - DAMAGE_DIR: Ateşin geldiği dünya yönü (CoD hasar yayı)
 * - KILLFEED: Sağ üst öldürme akışı + çoklu öldürme
 * - FLASH: CS2 flaş bombası körlük yoğunluğu & süresi
 * - SHOT_FX: Kovan fırlatma & mermi izi görsel efekti
 */
public record CombatEventPayload(
        int kind,
        int intA,
        int intB,
        int intC,
        float floatA,
        float floatB,
        float floatC,
        float floatD,
        float floatE,
        float floatF,
        String strA,
        String strB,
        String strC
) implements CustomPacketPayload {
    public static final int KIND_HITMARKER = 0;
    public static final int KIND_DAMAGE_DIR = 1;
    public static final int KIND_KILLFEED = 2;
    public static final int KIND_FLASH = 3;
    public static final int KIND_SHOT_FX = 4;
    public static final int KIND_BULLET_HOLE = 5;

    /** Duvardaki izin boyu. */
    public static final int MARK_LIGHT = 0;
    public static final int MARK_PELLET = 1;
    public static final int MARK_RIFLE = 2;
    public static final int MARK_HEAVY = 3;

    public static final int HIT_BODY = 0;
    public static final int HIT_SHIELD_BREAK = 1;
    public static final int HIT_HEADSHOT = 2;
    public static final int HIT_KILL = 3;

    public static final Type<CombatEventPayload> TYPE = new Type<>(KuleSavasi.id("combat_event"));
    public static final StreamCodec<FriendlyByteBuf, CombatEventPayload> CODEC = StreamCodec.ofMember((p, buf) -> {
        buf.writeVarInt(p.kind);
        buf.writeVarInt(p.intA);
        buf.writeVarInt(p.intB);
        buf.writeVarInt(p.intC);
        buf.writeFloat(p.floatA);
        buf.writeFloat(p.floatB);
        buf.writeFloat(p.floatC);
        buf.writeFloat(p.floatD);
        buf.writeFloat(p.floatE);
        buf.writeFloat(p.floatF);
        buf.writeUtf(p.strA == null ? "" : p.strA, 64);
        buf.writeUtf(p.strB == null ? "" : p.strB, 64);
        buf.writeUtf(p.strC == null ? "" : p.strC, 64);
    }, buf -> new CombatEventPayload(
            buf.readVarInt(),
            buf.readVarInt(),
            buf.readVarInt(),
            buf.readVarInt(),
            buf.readFloat(),
            buf.readFloat(),
            buf.readFloat(),
            buf.readFloat(),
            buf.readFloat(),
            buf.readFloat(),
            buf.readUtf(64),
            buf.readUtf(64),
            buf.readUtf(64)
    ));

    public static CombatEventPayload hitmarker(int tier) {
        return new CombatEventPayload(KIND_HITMARKER, tier, 0, 0, 0, 0, 0, 0, 0, 0, "", "", "");
    }

    public static CombatEventPayload damageDir(double attackerX, double attackerZ, float amount) {
        return new CombatEventPayload(KIND_DAMAGE_DIR, 0, 0, 0, (float) attackerX, (float) attackerZ, amount, 0, 0, 0, "", "", "");
    }

    public static CombatEventPayload killfeed(String killer, String victim, String weaponKey, boolean headshot, int killerRgb, int victimRgb, int multiKill) {
        return new CombatEventPayload(KIND_KILLFEED, headshot ? 1 : 0, killerRgb, victimRgb, multiKill, 0, 0, 0, 0, 0, killer, victim, weaponKey);
    }

    public static CombatEventPayload flash(float intensity, int durationTicks) {
        return new CombatEventPayload(KIND_FLASH, durationTicks, 0, 0, intensity, 0, 0, 0, 0, 0, "", "", "");
    }

    public static CombatEventPayload shotFx(int shooterId, String gunKey, boolean suppressed,
                                            double mx, double my, double mz, double ex, double ey, double ez) {
        return new CombatEventPayload(KIND_SHOT_FX, shooterId, suppressed ? 1 : 0, 0,
                (float) mx, (float) my, (float) mz, (float) ex, (float) ey, (float) ez, gunKey, "", "");
    }

    /** Merminin katı bloğa çarptığı nokta, yüzey yönü ve blok konumu (istemci mermi izi çıkartması). */
    public static CombatEventPayload bulletHole(double x, double y, double z, int face, int size,
                                                int bx, int by, int bz) {
        return new CombatEventPayload(KIND_BULLET_HOLE, face, size, bx, (float) x, (float) y, (float) z,
                by, bz, 0, "", "", "");
    }

    @Override
    public Type<CombatEventPayload> type() {
        return TYPE;
    }
}
