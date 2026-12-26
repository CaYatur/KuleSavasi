package com.cayadev.kulesavasi.core;

/**
 * Maç başlarken ayardan kopyalanan sayılar. Süreler tick (1/20 saniye) cinsindendir. Eski kayıtta
 * bulunmayan sayı buradaki başlangıç değerini alır, bu yüzden yeni sayı eklemek eski maçı bozmaz.
 */
public final class Rules {
    /** Oynanacak raunt sayısı; 0 ise kurucu bitirene kadar. */
    public int rounds = 0;
    /** Raunt bitince kendiliğinden tamire geçiş. */
    public int nextRoundDelay = 400;

    public int killReward = 1;
    public int killRewardBehind = 2;
    public int repeatKill = 2400;
    /** Bu kadar süre kimse hasar almazsa şeritte hedef çıkar; 0 kapalı. */
    public int idleAfter = 12000;
    public int idleReward = 2;
    public int idleHold = 600;

    public boolean downed = true;
    public int downTime = 600;
    public int trapDownTime = 3600;
    public int reviveTime = 100;
    public int reviveHearts = 3;
    public int finishTime = 100;
    public int downsPerLife = 1;
    public int fireGrace = 100;
    public boolean soloDowned = false;

    public boolean captives = true;
    public int holdTime = 6000;
    public int rescueTime = 100;

    public boolean lastStand = true;
    public int lastStandTime = 1200;

    public boolean dogTags = true;
    public int dogTagTime = 2400;

    public boolean banners = true;
    public int bannerReward = 2;
    public int bannerTake = 100;
    public int bannerDropReturn = 1200;
    public int bannerAway = 12000;

    public int resumeCountdown = 100;
    /** Hapis tuzağında kalan bu süreden sonra hak harcayarak çıkabilir. */
    public int stuckTime = 2400;
}
