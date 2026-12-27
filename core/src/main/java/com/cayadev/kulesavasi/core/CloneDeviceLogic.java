package com.cayadev.kulesavasi.core;

/**
 * Klon cihazı yaşam döngüsü:
 * - Klon yokken kısa sağ tık klonu çıkarır ve cihazı tüketmez (aktif kumanda olarak envanterde kalır).
 * - Aktif klon varken kısa sağ tık klonu hedefe yönlendirir; Shift+sağ tık doğrudan klon gözüne (POV) girer.
 * - Basılı tutma klon kontrol menüsünü açar; klon ölünce, süresi dolunca veya kaldırılınca 1 cihaz tüketilir.
 */
public final class CloneDeviceLogic {
    public enum Action {
        SPAWN,
        DIRECT,
        CONTROL,
        DISMISS
    }

    private CloneDeviceLogic() {
    }

    /** Kısa sağ tıkta hangi eylemin çalışacağını belirler. */
    public static Action decideClick(boolean lookingAtOwnClone, int activeClones, boolean sneaking) {
        if (sneaking && activeClones > 0) {
            return Action.CONTROL;
        }
        if (lookingAtOwnClone) {
            return Action.DISMISS;
        }
        if (activeClones > 0) {
            return Action.DIRECT;
        }
        return Action.SPAWN;
    }

    /** Geriye dönük uyumlu aşırı yükleme (eğilmeden). */
    public static Action decideClick(boolean lookingAtOwnClone, int activeClones) {
        return decideClick(lookingAtOwnClone, activeClones, false);
    }

    /** Klon çıkarıldığında cihaz hemen tüketilmez (aktif kumanda olarak kalır). */
    public static boolean consumeOnSpawn() {
        return false;
    }

    /** Klon sona erdiğinde (ölüm, süre bitimi, kaldırma) envanterde cihaz varsa 1 adet tüketilir. */
    public static int devicesAfterCloneEnded(int devicesInInventory) {
        return Math.max(0, devicesInInventory - 1);
    }
}
