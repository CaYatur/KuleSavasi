package com.cayadev.kulesavasi.core.gun;

/**
 * Silahların zırhı yıpratması. Plan: her kalkan kırılması zırhı yüzde 1 yıpratır, tek tek mermiler yıpratmaz.
 *
 * <p>0.10.0'da cana işleyen her mermi dört parçadan da yaklaşık yüzde 1 götürüyordu; bir set bir dövüşü çıkaramıyordu.
 */
public final class ArmorWear {
    /** Kırılan bir kalkanın her parçadan götürdüğü pay. */
    public static final double PER_BREAK = 0.01;
    /** Bir roketin veya el bombasının her parçadan en çok götürdüğü pay. */
    public static final double PER_BLAST = 0.01;

    private ArmorWear() {
    }

    /** Payın dayanıklılık karşılığı; en az 1. */
    public static int points(int maxDamage, double share) {
        return Math.max(1, (int) Math.round(maxDamage * share));
    }

    /** Kalkan kırılınca parçanın yeni yıpranması. Silah zırhı yok etmez, en kötü 1 dayanıklılık bırakır. */
    public static int afterBreak(int maxDamage, int damage) {
        return Math.max(damage, Math.min(maxDamage - 1, damage + points(maxDamage, PER_BREAK)));
    }

    /** Patlamanın parçadan götüreceği; oyunun kendi hesabı üst sınırı geçemez. */
    public static int blast(int maxDamage, float vanilla) {
        return (int) Math.min(vanilla, points(maxDamage, PER_BLAST));
    }
}
