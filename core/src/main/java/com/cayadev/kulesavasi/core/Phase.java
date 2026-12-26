package com.cayadev.kulesavasi.core;

public enum Phase {
    /** Takımlar seçilir, arena hazırlanır. */
    LOBBY,
    /** Herkes kendi alanında, yaratıcı modda yapar. */
    BUILD,
    /** Bütün takımlar hazır; vazgeçilebilir. */
    COUNTDOWN,
    /** Orta duvar iner, donanım dağıtılır; vazgeçilemez. */
    OPENING,
    BATTLE,
    ENDED;

    /** Orta duvar bu aşamada bölge olarak sayılır mı. */
    public boolean wallStanding() {
        return this != BATTLE && this != ENDED;
    }

    /** Oyuncu kendi alanından çıkamaz mı. */
    public boolean confined() {
        return this == BUILD || this == COUNTDOWN || this == OPENING;
    }

    public boolean running() {
        return confined() || this == BATTLE;
    }
}
