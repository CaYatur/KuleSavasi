package com.cayadev.kulesavasi.core;

import com.cayadev.kulesavasi.core.gun.Gun;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

/** Bir oyuncunun maçtaki durumu. Çevrimdışı olmak ayrı bir bayraktır, durumu değiştirmez. */
public final class PlayerState {
    public enum Status {
        ALIVE,
        /** Yerde: kaldırılabilir, bitirilebilir veya esir alınabilir. Hasar almaz. */
        DOWNED,
        /** Rakibin sırtında, zindana götürülüyor. */
        CARRIED,
        /** Rakibin zindanında. */
        CAPTIVE,
        DEAD
    }

    private UUID id;
    private String name;
    private TeamColor team;
    Status status = Status.ALIVE;
    boolean online;
    boolean ready;
    int protection;
    boolean protectionBreaks;
    int kills;
    int deaths;
    /** Yerde kalma veya esirlik için kalan süre. */
    int left;
    boolean trapped;
    /** Bu canda kaç kez yere düştü. */
    int downs;
    /** Düşürenin takımı ve kimliği; bilinmiyorsa null. */
    TeamColor downedBy;
    UUID downer;
    UUID carrier;
    /** Esiri tutan takım. */
    TeamColor captor;
    int helpTicks;
    int enemyTicks;
    int fireGrace;
    int lastStand;
    /** Ölümünün son ödüllendirildiği an; hiç olmadıysa çok eski. */
    long rewardedAt = Long.MIN_VALUE / 2;
    private Map<Stat, Integer> stats = new EnumMap<>(Stat.class);
    /** Rauntun başındaki sayılar; eski kayıtta yoktur. */
    private Map<Stat, Integer> statsBefore = new EnumMap<>(Stat.class);
    /** Başlangıç sandığının yeri; yoksa null. */
    int[] kitChest;
    boolean kitGiven;
    /** Seçtiği uzun silah; seçmediyse tüfek. */
    private Gun gun;
    private Role role;
    /** Rolün iki işi arası; işi hazırsa 0. */
    int roleWait;
    /** Bir kaldırmayı hızlandıran çantalar. */
    int quickRevives;
    /** Klon hakkı ve yeni klon için bekleme. */
    int clones;
    int cloneWait;
    /** Tuzak düşürmesinin puanını alan takım; sonra ölürse üstü tamamlanır. */
    TeamColor trapPaid;
    /** Silahları hangi rauntta aldı. */
    private int gunRound;
    /** Rafta bekleyen ve ödül olarak verilecek şarjörler. */
    private int rack;
    private int bonusClips;
    private int buildRound;
    private int battleRound;

    @SuppressWarnings("unused")
    private PlayerState() {
    }

    PlayerState(UUID id, String name, TeamColor team) {
        this.id = id;
        this.name = name;
        this.team = team;
    }

    public UUID id() {
        return id;
    }

    public String name() {
        return name;
    }

    public TeamColor team() {
        return team;
    }

    public Status status() {
        return status;
    }

    /** Ayakta ve serbest. */
    public boolean alive() {
        return status == Status.ALIVE;
    }

    public boolean dead() {
        return status == Status.DEAD;
    }

    /** Kalan yerde kalma veya esirlik süresi. */
    public int left() {
        return left;
    }

    public boolean trapped() {
        return trapped;
    }

    public TeamColor downedBy() {
        return downedBy;
    }

    public UUID carrier() {
        return carrier;
    }

    public TeamColor captor() {
        return captor;
    }

    /** Kaldırma veya kurtarma için geçen süre. */
    public int helpTicks() {
        return helpTicks;
    }

    /** Rakibin bitirme veya esir alma için beklediği süre. */
    public int enemyTicks() {
        return enemyTicks;
    }

    public boolean fireProof() {
        return fireGrace > 0;
    }

    /** Son direnişin kalan süresi. */
    public int lastStand() {
        return lastStand;
    }

    public Gun gun() {
        return gun == null ? Gun.RIFLE : gun;
    }

    public Role role() {
        return role;
    }

    void setRole(Role next) {
        role = next;
        roleWait = 0;
    }

    public int roleWait() {
        return roleWait;
    }

    public void roleDone(int wait) {
        roleWait = wait;
    }

    public int quickRevives() {
        return quickRevives;
    }

    public void addQuickRevive() {
        quickRevives++;
    }

    public int cloneWait() {
        return cloneWait;
    }

    public void cloned(int wait) {
        cloneWait = wait;
    }

    /** Raunt başına bir kez true: silahlar o an verilir. */
    public boolean dealGuns(int round) {
        if (gunRound == round) {
            return false;
        }
        gunRound = round;
        rack = 0;
        bonusClips = 0;
        return true;
    }

    void choose(Gun choice) {
        gun = choice;
    }

    void supply(int max) {
        rack = Math.min(max, rack + 1);
    }

    public int rack() {
        return rack;
    }

    public int takeRack() {
        int taken = rack;
        rack = 0;
        return taken;
    }

    public void addClips(int count) {
        bonusClips += count;
    }

    public int takeBonusClips() {
        int taken = bonusClips;
        bonusClips = 0;
        return taken;
    }

    public int stat(Stat stat) {
        return stats.getOrDefault(stat, 0);
    }

    public void count(Stat stat, int amount) {
        stats.merge(stat, amount, Integer::sum);
    }

    /** Yalnız bu rauntta yapılan. */
    public int roundStat(Stat stat) {
        return Math.max(0, stat(stat) - (statsBefore == null ? 0 : statsBefore.getOrDefault(stat, 0)));
    }

    /** Raunt başlarken sayımı sıfırdan başlatır; maçın toplamı kalır. */
    void beginRound() {
        statsBefore = new EnumMap<>(Stat.class);
        statsBefore.putAll(stats);
    }

    /** Yeni cana başlarken yerde ve esirlikte kalanları siler. */
    void clearFall() {
        left = 0;
        trapped = false;
        downedBy = null;
        downer = null;
        carrier = null;
        captor = null;
        helpTicks = 0;
        enemyTicks = 0;
    }

    /** Bu tick yanında kim olduğunu işler; kimse yoksa ilerleme sıfırlanır. */
    void near(boolean friend, boolean enemy) {
        helpTicks = friend ? helpTicks + 1 : 0;
        // Arkadaşı başındayken rakip bitiremez.
        enemyTicks = enemy && !friend ? enemyTicks + 1 : 0;
    }

    public boolean online() {
        return online;
    }

    public boolean ready() {
        return ready;
    }

    /** Kalan koruma süresi. Korunan oyuncu hasar almaz, kendisi de vuramaz. */
    public int protection() {
        return protection;
    }

    public int kills() {
        return kills;
    }

    public int deaths() {
        return deaths;
    }

    public int[] kitChest() {
        return kitChest;
    }

    public void setKitChest(int x, int y, int z) {
        kitChest = new int[] {x, y, z};
    }

    public boolean kitGiven() {
        return kitGiven;
    }

    public void markKitGiven() {
        kitGiven = true;
    }

    /** Bu raundun yapımına hazırlandı mı; değilse işaretler. Çevrimdışı kalan oyuncu dönünce hazırlanır. */
    public boolean enterBuild(int round) {
        if (buildRound >= round) {
            return false;
        }
        buildRound = round;
        return true;
    }

    /** Daha önceki bir raundun savaşında bulundu mu; üstündeki eşya ancak o zaman savaştan kalmadır. */
    public boolean foughtBefore(int round) {
        return battleRound > 0 && battleRound < round;
    }

    /** Bu raundun savaşına hazırlandı mı; değilse işaretler. */
    public boolean enterBattle(int round) {
        if (battleRound >= round) {
            return false;
        }
        battleRound = round;
        return true;
    }
}
