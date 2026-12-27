package com.cayadev.kulesavasi.core;

/**
 * Maç başlarken ayardan kopyalanan sayılar. Süreler tick (1/20 saniye) cinsindendir.
 *
 * @param countdown        bütün takımlar hazır olunca geri sayım
 * @param opening          orta duvarın inişi ve donanımın dağıtılması
 * @param livesPerPlayer   takımın hak sayısı: en kalabalık takımın kişi sayısı çarpı bu sayı
 * @param spawnProtection  canlanınca korunma
 * @param returnProtection oyuna dönünce yakında rakip varsa korunma
 * @param autoRespawn      yaşayanı kalmayan ama hakkı olan takımda birinin kendiliğinden canlanma süresi
 * @param friendlyFire     takım arkadaşına hasar
 */
public record MatchOptions(int countdown, int opening, int livesPerPlayer, int spawnProtection,
                           int returnProtection, int autoRespawn, boolean friendlyFire) {
    public static MatchOptions defaults() {
        return new MatchOptions(200, 100, 2, 100, 60, 1200, false);
    }
}
