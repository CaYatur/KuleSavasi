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

    /** Her çekirdeğin raunt başına çalışma sayısı ve iki çalışma arası. */
    public int trapCharges = 3;
    public int trapRecharge = 400;
    public int maxCores = 256;
    public boolean trapsNeedGenerator = true;
    public int generatorBreak = 160;
    public int generatorFix = 400;
    public int generatorDown = 3600;
    /** Onarılan veya kendine gelen jeneratörün yeniden bozulamadığı süre, bozulma anından sayılır. */
    public int generatorSafe = 12000;

    /** Takım başına rauntta büyük TNT ve ateş TNT'si; fazlası atölyeden. */
    public int bigBlasts = 4;
    public int fireBlasts = 8;
    public boolean breacher = true;
    /** Varsayılan kapalı: yapımda/tamirde özel TNT alınamaz ve depolanamaz; savaşta serbesttir. */
    public boolean specialTntInBuild = false;
    /** Kule Delici TNT'nin Savaş Atölyesi puan fiyatı (ayarlanabilir). */
    public int breachTntPrice = 150;

    public boolean guns = true;
    public int clipsStart = 2;
    /** Mermi rafı kişi başına bu aralıkla bir şarjör üretir, en çok bu kadar biriktirir. */
    public int clipEvery = 6000;
    public int clipMax = 3;
    public int clipsPerKill = 1;

    /** Savaş atölyesi: eylemlerin puanı. */
    public boolean shop = true;
    public int pointsKill = 10;
    public int pointsTrap = 8;
    public int pointsRevive = 5;
    public int pointsRescue = 10;
    public int pointsCrate = 10;
    public int pointsSabotage = 8;
    public int pointsBanner = 15;
    /** Gözetleme Kulesi veya Hedef Karakolu ele geçirme anlık bonusu. */
    public int pointsCapture = 15;
    /** Gözetleme Kulesi veya Hedef Karakolu elde tutuldukça ek pasif puan. */
    public int pointsHold = 2;
    /** Ele geçirilmiş nokta pasif puan aralığı (varsayılan 30 sn = 600 tick). */
    public int pointsHoldEvery = 600;
    public int pointsEvery = 2400;
    public int pointsCarry = 30;
    public int crateEvery = 24000;
    public int crateNotice = 1200;
    public int crateOpen = 200;
    public int repairTime = 600;
    public int fortressTime = 1200;

    public boolean roles = true;
    public int engineerEvery = 2400;
    public int archerEvery = 6000;
    public boolean watch = true;
    public int watchHold = 1200;
    public int watchEvery = 6000;
    public int watchShow = 100;

    public boolean truces = true;
    public int truceTime = 6000;

    public boolean clones = true;
    public int cloneAuto = 4200;
    public int cloneControl = 3000;
    public int cloneWait = 2400;
    public int cloneMax = 2;
    /** Çıkan oyuncunun bedeni bu süre arenada kalır; 0 kapalı. */
    public int leaveBody = 0;

    public int resumeCountdown = 100;
    /** Hapis tuzağında kalan bu süreden sonra hak harcayarak çıkabilir. */
    public int stuckTime = 2400;
}
