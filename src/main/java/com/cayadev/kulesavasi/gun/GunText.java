package com.cayadev.kulesavasi.gun;

import com.cayadev.kulesavasi.core.gun.Attachment.Mag;
import com.cayadev.kulesavasi.core.gun.Attachment.Muzzle;
import com.cayadev.kulesavasi.core.gun.Attachment.Optic;
import com.cayadev.kulesavasi.core.gun.Attachment.Underbarrel;
import com.cayadev.kulesavasi.core.gun.BallisticsMath.HitZone;
import com.cayadev.kulesavasi.core.gun.DamageTable;
import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.core.gun.GunState;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Silah sayılarının yazılı hâli. Eşya açıklaması, eklenti ekranı ve seçim ekranı aynı satırları kullanır. */
public final class GunText {
    public static final int NEAR = Gun.NEAR;
    public static final int FAR = Gun.FAR;

    private GunText() {
    }

    /** 14 -> "14", 1.15 -> "1,15" (Türkçede virgül). */
    public static String number(double value) {
        double round = value >= 20 ? Math.round(value) : value >= 3 ? Math.round(value * 10) / 10.0 : Math.round(value * 100) / 100.0;
        String text = round == Math.rint(round) ? String.valueOf((long) round) : String.valueOf(round);
        return text.replace('.', decimal());
    }

    private static char decimal() {
        return Component.translatable("kulesavasi.decimal").getString().startsWith(",") ? ',' : '.';
    }

    /** "14 → 9"; iki mesafede aynıysa tek sayı. */
    public static String range(double near, double far) {
        return number(near).equals(number(far)) ? number(near) : number(near) + " → " + number(far);
    }

    public static Component hint(Gun gun) {
        MutableComponent text = Component.translatable("kulesavasi.gun." + gun.key() + ".hint");
        return gun.isLauncher() ? text : text.append(" ").append(breaks(gun));
    }

    public static Component breaks(Gun gun) {
        int near = DamageTable.shotsToBreak(gun, NEAR, HitZone.BODY);
        int far = DamageTable.shotsToBreak(gun, FAR, HitZone.BODY);
        return near == far ? Component.translatable("kulesavasi.dmg.breaks_same", near) : Component.translatable("kulesavasi.dmg.breaks", near, far);
    }

    public static Component zone(HitZone zone) {
        return Component.translatable("kulesavasi.dmg.zone." + zone.name().toLowerCase(Locale.ROOT));
    }

    /** Eşyanın üstüne gelince çıkan kısa açıklama. */
    public static List<Component> tooltip(Gun gun, GunState state) {
        List<Component> lines = new ArrayList<>();
        String rounds = state.chambered() ? state.loaded() + "+1" : String.valueOf(state.loaded());
        lines.add(Component.translatable("kulesavasi.dmg.tip.ammo", rounds, state.effectiveClip(gun), gun.caliber(),
                Component.translatable("kulesavasi.firemode." + state.fireMode().key())).withStyle(ChatFormatting.GRAY));
        if (gun.isLauncher()) {
            lines.add(Component.translatable("kulesavasi.dmg.rocket", number(DamageTable.ROCKET), number(DamageTable.ROCKET_REACH)).withStyle(ChatFormatting.GOLD));
        } else {
            lines.add(Component.translatable("kulesavasi.dmg.tip.shield", shield(gun, HitZone.BODY), shield(gun, HitZone.HEAD), shield(gun, HitZone.LIMB)).withStyle(ChatFormatting.AQUA));
            lines.add(Component.translatable("kulesavasi.dmg.tip.health", health(gun, HitZone.BODY), health(gun, HitZone.HEAD), health(gun, HitZone.LIMB)).withStyle(ChatFormatting.RED));
            lines.add(distance(gun).copy().withStyle(ChatFormatting.DARK_GRAY));
            lines.add(breaks(gun).copy().withStyle(ChatFormatting.GOLD));
        }
        String special = gun.specialKey();
        if (special != null) {
            lines.add(Component.translatable("kulesavasi.gun." + special + ".special").withStyle(ChatFormatting.AQUA));
        }
        MutableComponent parts = parts(state);
        if (parts != null) {
            lines.add(Component.translatable("kulesavasi.dmg.tip.parts", parts).withStyle(ChatFormatting.GREEN));
        }
        return lines;
    }

    /** Ok işaretinin ne demek olduğu: yakın ve uzak mesafe, pompalıda saçma payı. */
    public static Component distance(Gun gun) {
        return gun.pellets() > 1 ? Component.translatable("kulesavasi.dmg.distance_pellets", NEAR, FAR, gun.pellets())
                : Component.translatable("kulesavasi.dmg.distance", NEAR, FAR);
    }

    public static String shield(Gun gun, HitZone zone) {
        return range(DamageTable.shield(gun, NEAR, zone) * gun.pellets(), DamageTable.shield(gun, FAR, zone) * gun.pellets());
    }

    public static String health(Gun gun, HitZone zone) {
        return range(DamageTable.health(gun, NEAR, zone) * gun.pellets(), DamageTable.health(gun, FAR, zone) * gun.pellets());
    }

    private static MutableComponent parts(GunState state) {
        List<String> keys = new ArrayList<>();
        if (state.optic() != Optic.IRON) {
            keys.add("optic." + state.optic().key());
        }
        if (state.muzzle() != Muzzle.NONE) {
            keys.add("muzzle." + state.muzzle().key());
        }
        if (state.mag() != Mag.STANDARD) {
            keys.add("mag." + state.mag().key());
        }
        if (state.underbarrel() != Underbarrel.NONE) {
            keys.add("under." + state.underbarrel().key());
        }
        MutableComponent all = null;
        for (String key : keys) {
            Component name = Component.translatable("kulesavasi.attach." + key);
            all = all == null ? name.copy() : all.append(", ").append(name);
        }
        return all;
    }

    /** Bir eklentinin takılınca neyi ne kadar değiştireceği; sayılar oyunun kullandığı hesaptan çıkar. */
    public static List<Component> change(Gun gun, GunState now, GunState next) {
        List<Component> lines = new ArrayList<>();
        percent(lines, "recoil_up", now.effectiveRecoilPitch(gun), next.effectiveRecoilPitch(gun), true);
        percent(lines, "recoil_side", now.effectiveRecoilYaw(gun), next.effectiveRecoilYaw(gun), true);
        percent(lines, "hip", now.effectiveHipSpread(gun), next.effectiveHipSpread(gun), true);
        percent(lines, "aim", now.effectiveAdsSpread(gun), next.effectiveAdsSpread(gun), true);
        value(lines, "clip", now.effectiveClip(gun), next.effectiveClip(gun), false);
        if (gun.shellByShell()) {
            value(lines, "shell", now.effectiveShellTicks(gun) / 20.0, next.effectiveShellTicks(gun) / 20.0, true);
        } else {
            value(lines, "reload", now.effectiveReloadTicks(gun, true) / 20.0, next.effectiveReloadTicks(gun, true) / 20.0, true);
        }
        value(lines, "ads", gun.adsTicks() / now.optic().adsSpeedMult() / 20.0, gun.adsTicks() / next.optic().adsSpeedMult() / 20.0, true);
        value(lines, "zoom", 1 / now.optic().fovFactor(), 1 / next.optic().fovFactor(), false);
        value(lines, "sound", now.heardFrom(), next.heardFrom(), true);
        if (next.hidesMuzzleFlash() && !now.hidesMuzzleFlash()) {
            lines.add(Component.translatable("kulesavasi.dmg.change.flash_off").withStyle(ChatFormatting.GREEN));
        }
        if (next.hasLaser() && !now.hasLaser()) {
            lines.add(Component.translatable("kulesavasi.dmg.change.laser").withStyle(ChatFormatting.GREEN));
        }
        if (lines.isEmpty()) {
            lines.add(Component.translatable("kulesavasi.dmg.change.none").withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    private static void percent(List<Component> lines, String key, double from, double to, boolean lowerIsBetter) {
        long change = Math.round((to / from - 1) * 100);
        if (change != 0) {
            lines.add(Component.translatable("kulesavasi.dmg.change." + key, (change > 0 ? "+" : "-") + "%" + Math.abs(change))
                    .withStyle(change < 0 == lowerIsBetter ? ChatFormatting.GREEN : ChatFormatting.RED));
        }
    }

    private static void value(List<Component> lines, String key, double from, double to, boolean lowerIsBetter) {
        if (!number(from).equals(number(to))) {
            lines.add(Component.translatable("kulesavasi.dmg.change." + key, number(from), number(to))
                    .withStyle(to < from == lowerIsBetter ? ChatFormatting.GREEN : ChatFormatting.RED));
        }
    }
}
