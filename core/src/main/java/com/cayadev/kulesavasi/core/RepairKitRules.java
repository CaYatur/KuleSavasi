package com.cayadev.kulesavasi.core;

/** Onarım kiti kuralları: yapımda elde tutulur, sandığa yeni depolanamaz; savaşta alınan kitler korunur. */
public final class RepairKitRules {
    private RepairKitRules() {
    }

    /** Yapım, tamir ve geri sayımda onarım kiti oyuncunun envanterinde durabilir; yasak sayılıp silinmez. */
    public static boolean mayHoldInBuild(Phase phase) {
        return phase == Phase.BUILD || phase == Phase.COUNTDOWN;
    }

    /** Sandığa yeni konan kit engellenir mi: yapımda, savaşta alınmamış (işaretsiz) kitler için. */
    public static boolean blocksContainerInsert(Phase phase, boolean warKit) {
        return mayHoldInBuild(phase) && !warKit;
    }

    /** Sandıkta zaten duran kit silinmez. */
    public static boolean removesStoredContainerKits() {
        return false;
    }

    /** Açılışta/savaş başında oyuncunun üstündeki kit alınır mı: yalnız savaşta alınmamış kitler. */
    public static boolean stripAtBattleStart(boolean warKit) {
        return !warKit;
    }
}
