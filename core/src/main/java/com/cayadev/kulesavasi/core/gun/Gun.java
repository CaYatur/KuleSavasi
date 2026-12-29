package com.cayadev.kulesavasi.core.gun;

import com.cayadev.kulesavasi.core.gun.Attachment.Optic;
import java.util.List;
import java.util.Locale;

/**
 * Kule Savaşı v0.9.0 Cephaneliği: 10 ateşli silah (6 sınıf) + RK-7 Roketatar.
 *
 * <p>Eski kayıtlarla %100 geriye dönük uyumluluk için PISTOL (NT-9), RIFLE (TK-4),
 * SHOTGUN (PG-12) ve SNIPER (KX-338) enum adları korunur.
 */
public enum Gun {
    //             class            caliber   near  far   hpN   hpF   clip int  tRel eRel sRel rng  vel   grav  spr   adsF  pel  hsM   rPit  rYaw  rpm   price  chamber modes                              defOptic
    PISTOL(        WeaponClass.PISTOL,  "9mm",    14,     9,  1.15,   0.8,  15,  5,   26,  34,   0,  64,  140,  4.5,  1.4, 0.32,  1, 1.85, 1.05F, 0.28F,  420,   0,  true,  List.of(FireMode.SEMI),                           Optic.IRON),
    BARON(        WeaponClass.PISTOL,  ".50 AE",    34,    22,   4.3,   2.8,   7, 10,   32,  42,   0,  84,  175,  4.2,  1.8, 0.28,  1, 2.15, 2.85F, 0.65F,  220,  25,  true,  List.of(FireMode.SEMI),                           Optic.IRON),
    HM9(           WeaponClass.SMG,     "9mm",    13,   7.4,  0.64,   0.4,  30,  2,   36,  46,   0,  76,  155,  5.0,  2.1, 0.30,  1, 1.80, 0.90F, 0.38F,  750,  35,  true,  List.of(FireMode.AUTO, FireMode.BURST, FireMode.SEMI), Optic.RED_DOT),
    VX45(        WeaponClass.SMG,     ".45 ACP",   9.5,   5.2,  0.52,  0.32,  25,  1,   34,  44,   0,  68,  145,  5.5,  2.4, 0.32,  1, 1.80, 0.72F, 0.42F, 1100,  45,  true,  List.of(FireMode.AUTO, FireMode.BURST),           Optic.HOLO),
    RIFLE(         WeaponClass.RIFLE,   "5.56mm",    19,    13,     1,  0.72,  30,  3,   40,  52,   0, 128,  240,  3.8,  2.2, 0.22,  1, 1.90, 1.18F, 0.36F,  660,  45,  true,  List.of(FireMode.AUTO, FireMode.SEMI),            Optic.HOLO),
    KZ47(          WeaponClass.RIFLE,   "7.62mm",    21,    15,  1.35,     1,  30,  3,   44,  58,   0, 132,  230,  4.0,  2.7, 0.24,  1, 1.95, 1.75F, 0.58F,  560,  50,  true,  List.of(FireMode.AUTO, FireMode.SEMI),            Optic.IRON),
    SHOTGUN(       WeaponClass.SHOTGUN, "12G",    72,    18,  14.4,   3.8,   6, 18,   56,  64,  10,  48,  130,  6.5,  5.4, 0.62,  8, 1.80, 3.60F, 0.75F,   75,  40,  false, List.of(FireMode.SEMI),                           Optic.IRON),
    DM14(          WeaponClass.DMR,     "7.62mm",    38,    32,   3.9,   3.2,  14,  7,   44,  56,   0, 168,  290,  3.2,  2.4, 0.14,  1, 2.05, 2.25F, 0.42F,  280,  55,  true,  List.of(FireMode.SEMI),                           Optic.SCOPE_2X),
    SNIPER(        WeaponClass.SNIPER,  ".338",    68,    82,    14,  17.5,   5, 28,   54,  68,   0, 220,  380,  2.4,  3.6, 0.05,  1, 2.20, 4.20F, 0.50F,   46,  65,  true,  List.of(FireMode.SEMI),                           Optic.SCOPE_8X),
    LT60(          WeaponClass.LMG,     "5.56mm",    17,    12,  0.84,  0.62,  75,  3,   74,  92,   0, 136,  245,  3.8,  3.1, 0.28,  1, 1.80, 1.32F, 0.56F,  720,  75,  false, List.of(FireMode.AUTO),                           Optic.HOLO),
    RK7(          WeaponClass.LAUNCHER,"85mm",  100, 100,  18.0, 14.0,   1, 40,   64,  64,   0, 140,   44,  4.8,  1.2, 0.45,  1, 1.00, 5.20F, 0.85F,   20, 100,  false, List.of(FireMode.SEMI),                           Optic.IRON);

    public enum WeaponClass {
        PISTOL, SMG, RIFLE, SHOTGUN, DMR, SNIPER, LMG, LAUNCHER;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private static final double RAPID_FACTOR = 0.65;
    public static final int NEAR = 12;
    public static final int FAR = 32;

    private final WeaponClass weaponClass;
    private final String caliber;
    private final double near;
    private final double far;
    private final double hpNear;
    private final double hpFar;
    private final int clip;
    private final int interval;
    private final int tacticalReload;
    private final int emptyReload;
    private final int shellReload;
    private final int range;
    private final double muzzleVelocity;
    private final double gravityDrop;
    private final double spread;
    private final double adsSpreadFactor;
    private final int pellets;
    private final double headshotMultiplier;
    private final float recoilPitch;
    private final float recoilYaw;
    private final int rpm;
    private final int shopPrice;
    private final boolean chamberable;
    private final List<FireMode> fireModes;
    private final Optic defaultOptic;

    Gun(WeaponClass weaponClass, String caliber, double near, double far, double hpNear, double hpFar,
        int clip, int interval, int tacticalReload, int emptyReload, int shellReload, int range,
        double muzzleVelocity, double gravityDrop, double spread, double adsSpreadFactor, int pellets,
        double headshotMultiplier, float recoilPitch, float recoilYaw, int rpm, int shopPrice,
        boolean chamberable, List<FireMode> fireModes, Optic defaultOptic) {
        this.weaponClass = weaponClass;
        this.caliber = caliber;
        this.near = near;
        this.far = far;
        this.hpNear = hpNear;
        this.hpFar = hpFar;
        this.clip = clip;
        this.interval = interval;
        this.tacticalReload = tacticalReload;
        this.emptyReload = emptyReload;
        this.shellReload = shellReload;
        this.range = range;
        this.muzzleVelocity = muzzleVelocity;
        this.gravityDrop = gravityDrop;
        this.spread = spread;
        this.adsSpreadFactor = adsSpreadFactor;
        this.pellets = pellets;
        this.headshotMultiplier = headshotMultiplier;
        this.recoilPitch = recoilPitch;
        this.recoilYaw = recoilYaw;
        this.rpm = rpm;
        this.shopPrice = shopPrice;
        this.chamberable = chamberable;
        this.fireModes = fireModes;
        this.defaultOptic = defaultOptic;
    }

    /**
     * Kalkan hasarı (mesafeye göre). Pompalıda sekiz saçmanın toplamıdır, her saçma payını vurur.
     *
     * <p>0.10.0: Atış hızları gerçek değerine çıkınca isabet başına hasar aynı oranda indi, kalkanın kırılma süresi değişmedi.
     */
    public double damage(double distance) {
        double at = Math.clamp((distance - NEAR) / (FAR - NEAR), 0, 1);
        return near + (far - near) * at;
    }

    /**
     * Kalkan kırıkken doğrudan cana uygulanan hasar.
     *
     * <p>0.10.0: Eskiden darbe sonrası yarım saniyelik koruma beş mermiden dördünü yutuyordu. Artık her isabet işler,
     * sayılar saniyedeki toplam hasar eskisine yakın kalsın diye küçüldü.
     */
    public float healthDamage(double distance, boolean headshot) {
        return healthDamage(distance, headshot ? BallisticsMath.HitZone.HEAD : BallisticsMath.HitZone.BODY);
    }

    /** İsabet bölgesine göre (Kafa / Gövde / Uzuv) can hasarı. */
    public float healthDamage(double distance, BallisticsMath.HitZone zone) {
        double at = Math.clamp((distance - NEAR) / (FAR - NEAR), 0, 1);
        double base = hpNear + (hpFar - hpNear) * at;
        return (float) (base * BallisticsMath.zoneMultiplier(this, zone));
    }

    public WeaponClass weaponClass() {
        return weaponClass;
    }

    public String caliber() {
        return caliber;
    }

    public int clip() {
        return clip;
    }

    /** İki atış arası, tam tick. */
    public int interval() {
        return interval;
    }

    /** Dakikadaki atış sayısı (RPM). */
    public int rpm() {
        return rpm;
    }

    /** Kesirli tick aralığı (VX-45 gibi 1100 RPM silahlarda pürüzsüz tarama için). */
    public double ticksPerShot() {
        return Math.max(1.0, 1200.0 / Math.max(1, rpm));
    }

    /** Özel atış sırasında aralık kısalır. VX-45'te tick başına birden çok mermi çıkabilir. */
    public double ticksPerShot(boolean rapid) {
        return rapid && rapidSpecial() ? 1200.0 / Math.max(1, rpm) * RAPID_FACTOR : ticksPerShot();
    }

    /** V tuşundaki özel hareketi hızlı ateş olan silahlar. */
    public boolean rapidSpecial() {
        return fireModes.contains(FireMode.AUTO);
    }

    /** V tuşunun ne yaptığını anlatan yazının adı ({@code kulesavasi.gun.<ad>.special}); özel hareketi yoksa null. */
    public String specialKey() {
        if (rapidSpecial()) {
            return "rifle";
        }
        return switch (this) {
            case PISTOL -> "pistol";
            case SHOTGUN -> "shotgun";
            case SNIPER, DM14 -> "sniper";
            default -> null;
        };
    }

    /** Seri atıştaki mermi sayısı: VX-45 2, ötekiler 3. */
    public int burstSize() {
        return this == VX45 ? 2 : 3;
    }

    /** Bir seriden sonraki seriye kadar geçen süre. */
    public double burstTicks(double rate) {
        return rate * burstSize() + 2.5;
    }

    /** Nişana geçiş süresi, tick. Sunucu kalça ile nişan sapması arasını bununla yürütür. */
    public double adsTicks() {
        return switch (weaponClass) {
            case PISTOL -> 3.5;
            case SMG -> 4.0;
            case RIFLE, SHOTGUN -> 5.0;
            case DMR -> 6.0;
            case SNIPER -> 7.0;
            case LMG, LAUNCHER -> 8.0;
        };
    }

    /** Silahı ele alma süresi, tick. */
    public double drawTicks() {
        return switch (weaponClass) {
            case PISTOL -> 6;
            case SMG -> 8;
            case RIFLE, SHOTGUN, DMR -> 10;
            case SNIPER -> 12;
            case LMG, LAUNCHER -> 14;
        };
    }

    /** Eksik mermiyi doldurma süresi (geriye dönük uyumlu). */
    public int reload(int left) {
        if (shellByShell()) {
            return Math.max(shellReload, (clip - left) * shellReload);
        }
        return left > 0 ? tacticalReload : emptyReload;
    }

    public int tacticalReloadTicks() {
        return tacticalReload;
    }

    public int emptyReloadTicks() {
        return emptyReload;
    }

    public int shellReloadTicks() {
        return shellReload;
    }

    public int range() {
        return range;
    }

    public double muzzleVelocity() {
        return muzzleVelocity;
    }

    public double gravityDrop() {
        return gravityDrop;
    }

    /** Nişan almadan atışın sapması, derece. */
    public double spread() {
        return spread;
    }

    /** Nişan alırken (ADS) sapma, derece. */
    public double adsSpread() {
        return spread * adsSpreadFactor;
    }

    public int pellets() {
        return pellets;
    }

    public double headshotMultiplier() {
        return headshotMultiplier;
    }

    public float recoilPitch() {
        return recoilPitch;
    }

    public float recoilYaw() {
        return recoilYaw;
    }

    public int shopPrice() {
        return shopPrice;
    }

    public boolean chamberable() {
        return chamberable;
    }

    public boolean shellByShell() {
        return this == SHOTGUN;
    }

    public boolean isBoltAction() {
        return this == SNIPER;
    }

    public boolean isPumpAction() {
        return this == SHOTGUN;
    }

    public boolean isLauncher() {
        return this == RK7;
    }

    public boolean supportsSuppressor() {
        return this != RK7 && this != SHOTGUN && this != LT60;
    }

    public boolean supportsUnderbarrel() {
        return weaponClass != WeaponClass.PISTOL && this != RK7;
    }

    public boolean supportsOptic(Optic optic) {
        if (this == RK7) {
            return optic == Optic.IRON;
        }
        if (weaponClass == WeaponClass.PISTOL) {
            return optic == Optic.IRON || optic == Optic.RED_DOT;
        }
        if (weaponClass == WeaponClass.SHOTGUN || weaponClass == WeaponClass.SMG) {
            return optic == Optic.IRON || optic == Optic.RED_DOT || optic == Optic.HOLO || optic == Optic.SCOPE_2X;
        }
        return true;
    }

    public List<FireMode> fireModes() {
        return fireModes;
    }

    public FireMode defaultFireMode() {
        return fireModes.get(0);
    }

    public Optic defaultOptic() {
        return defaultOptic;
    }

    /** Oyuncunun yapım aşamasında seçebileceği ana silah mı (başlangıç ücretsiz seçim havuzu). */
    public boolean primary() {
        return this == RIFLE || this == SHOTGUN || this == SNIPER || this == HM9 || this == KZ47 || this == DM14;
    }

    /** Savaş başında yedek tabanca olarak verilen silah mı. */
    public boolean sidearm() {
        return weaponClass == WeaponClass.PISTOL;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Gun parse(String text) {
        if (text == null) {
            return null;
        }
        String norm = text.toLowerCase(Locale.ROOT).trim().replace("-", "");
        return switch (norm) {
            case "nt9", "pistol_nt9" -> PISTOL;
            case "pistol_baron" -> BARON;
            case "smg_hm9" -> HM9;
            case "smg_vx45" -> VX45;
            case "tk4", "rifle_tk4" -> RIFLE;
            case "rifle_kz47" -> KZ47;
            case "pg12", "shotgun_pg12" -> SHOTGUN;
            case "dmr_dm14" -> DM14;
            case "kx338", "sniper_kx338" -> SNIPER;
            case "lmg_lt60" -> LT60;
            default -> {
                for (Gun gun : values()) {
                    if (gun.key().equals(norm)) {
                        yield gun;
                    }
                }
                yield null;
            }
        };
    }
}
