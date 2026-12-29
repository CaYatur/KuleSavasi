package com.cayadev.kulesavasi.core.gun;

/**
 * v0.9.1 cephane kuralları: doldurma izni, cephane tüketimi ve Sınırsız Cephane.
 *
 * <p>Yaratıcı mod (sonsuz yapı) ve envanterde Sınırsız Cephane bulunan oyuncu bütün silahları
 * (RPG-7 dahil) her zaman doldurabilir; şarjör, roket, bomba tüketilmez.
 */
public final class AmmoRules {
    /** Boş tetik "klik" sesi en fazla bu kadar tickte bir çalar (OpenAL kanalları boğulmasın). */
    public static final int DRY_FIRE_INTERVAL = 10;

    private AmmoRules() {
    }

    /** Yedek cephane sınırsız mı (tüketilmez, HUD'da sonsuz görünür). */
    public static boolean infiniteReserve(boolean creative, boolean hasInfiniteAmmo) {
        return creative || hasInfiniteAmmo;
    }

    /** Silah şu an doldurulabilir mi. */
    public static boolean canReload(Gun gun, GunState state, boolean creative, boolean hasInfiniteAmmo, int reserve) {
        if (gun == null || state == null) {
            return false;
        }
        int cap = state.effectiveClip(gun);
        int maxAllowed = gun.chamberable() ? cap + 1 : cap;
        if (state.totalRounds() >= maxAllowed) {
            return false;
        }
        return infiniteReserve(creative, hasInfiniteAmmo) || reserve > 0;
    }

    /**
     * Pompalı: bir şarjör bir kutu fişektir. İlk fişekte kutu açılır, kalan fişekler sonraki doldurmaya kalır.
     * Doldurmayı yarıda kesmek ne bedava fişek verir ne kutuyu boşa harcar.
     *
     * @param credit açık kutuda kalan fişek
     * @return fişek takıldıktan sonra kutuda kalan
     */
    public static int spendShell(Gun gun, int credit) {
        return credit > 0 ? credit - 1 : gun.clip() - 1;
    }

    /** Doldurma tamamlanınca yedekten cephane düşülür mü. */
    public static boolean consumesReserve(boolean creative, boolean hasInfiniteAmmo) {
        return !infiniteReserve(creative, hasInfiniteAmmo);
    }

    /** Fırlatılan bomba yığından düşer mi. */
    public static boolean consumesThrowable(boolean creative, boolean hasInfiniteAmmo) {
        return !infiniteReserve(creative, hasInfiniteAmmo);
    }

    /** Boş tetik sesi şimdi çalınabilir mi. */
    public static boolean dryFireDue(long clock, long lastDryFireTick) {
        return lastDryFireTick == Long.MIN_VALUE || clock - lastDryFireTick >= DRY_FIRE_INTERVAL || clock < lastDryFireTick;
    }
}
