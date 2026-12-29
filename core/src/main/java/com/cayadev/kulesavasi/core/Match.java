package com.cayadev.kulesavasi.core;

import com.cayadev.kulesavasi.core.gun.Gun;
import com.cayadev.kulesavasi.core.shop.Deal;
import com.cayadev.kulesavasi.core.shop.Good;
import com.cayadev.kulesavasi.core.shop.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/**
 * Maç aşama makinesi. Zaman yalnız {@link #tick()} ile ilerler, bu yüzden sunucu durunca maç da durur.
 */
public final class Match {
    public enum StartProblem {
        NONE, WRONG_PHASE, ARENA_NOT_READY, NOT_ENOUGH_TEAMS, TOO_MANY_TEAMS
    }

    /** Kayıt ve arşiv dosyalarının adı. */
    private String id;
    private ArenaSettings arena;
    private boolean outsiders;
    private int originX;
    private int originZ;
    private boolean arenaReady;
    private boolean wallDown;
    private MatchOptions options;
    private Rules rules = new Rules();
    private boolean paused;
    /** Devam geri sayımı; sayılmıyorsa -1. */
    private int resumeLeft = -1;
    /** Raunt bitince kendiliğinden tamire geçene kadar kalan süre; yoksa -1. */
    private int nextRoundLeft = -1;
    private long battleStarted;
    private TeamColor idleHolder;
    private int idleTicks;
    private boolean idleContested;
    private List<Relic> relics = new ArrayList<>();
    private Phase phase = Phase.LOBBY;
    private int timer;
    private int round = 1;
    private long clock;
    private boolean practice;
    private TeamColor winner;
    private List<TeamState> teams = new ArrayList<>();
    private Map<UUID, PlayerState> players = new LinkedHashMap<>();
    private List<Vote> votes = new ArrayList<>();
    private int nextVote = 1;
    /** Rakiplerin kabul ettiği yasak eşyalar; yalnız bu maçta geçerlidir. */
    private Set<String> askedItems = new TreeSet<>();
    /** Oylamayla bu maçta yasaklanan eşyalar. */
    private Set<String> voteBannedItems = new TreeSet<>();
    /** Tuzak başarıları: "kuran: parçalar" ve sayısı. */
    private int rackTimer;
    private List<Truce> truces = new ArrayList<>();
    private List<Crate> crates = new ArrayList<>();
    private int crateTimer;
    private int pointsTimer;
    private int holdPointsTimer;
    private TeamColor watchOwner;
    private TeamColor objectiveOwner;
    /** Yanlışlıkla bitirilen maçı arşivden kaldığı yerden sürdürmek için bitiş öncesi aşama. */
    private Phase phaseBeforeStop;
    /** Rauntu kurucu bitirdi; son vuruş yoktur. */
    private boolean stoppedByHand;
    private TeamColor watchWorker;
    private int watchWork;
    private boolean watchContested;
    private int watchTimer;
    private Map<String, Integer> trapScores = new java.util.TreeMap<>();
    /** Takımların hazır dediği andaki tuzak çekirdekleri; tamirde tek düğmeyle yeniden kurulur. */
    private Map<TeamColor, List<String>> trapPlans = new java.util.EnumMap<>(TeamColor.class);

    /** Tamir sürerken dünyadan kaldırılan savaş eşyası; savaş açılınca yerine konur. */
    private List<String> depot = new ArrayList<>();
    private int depotRound;

    private transient List<MatchEvent> events = new ArrayList<>();
    private transient ArenaLayout layout;

    @SuppressWarnings("unused")
    private Match() {
    }

    public Match(ArenaSettings arena, int originX, int originZ, MatchOptions options) {
        this.id = "maç";
        this.arena = arena;
        this.originX = originX;
        this.originZ = originZ;
        this.options = options;
    }

    // --- Sorular

    public String id() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public List<String> depot() {
        return depot;
    }

    /**
     * Bu raundun tamirinde savaş eşyası henüz saklanmadıysa bir kez true. Tamirin ortasında yeni sürüme geçilen maçta da çalışır.
     */
    public boolean startDepot() {
        if (round < 2 || depotRound >= round || phase != Phase.BUILD && phase != Phase.COUNTDOWN) {
            return false;
        }
        depotRound = round;
        return true;
    }

    public Set<String> askedItems() {
        return askedItems;
    }

    public Set<String> voteBannedItems() {
        if (voteBannedItems == null) {
            voteBannedItems = new TreeSet<>();
        }
        return voteBannedItems;
    }

    public void allowVotedItem(String item) {
        askedItems.add(item);
        voteBannedItems().remove(item);
    }

    public void banVotedItem(String item) {
        voteBannedItems().add(item);
        askedItems.remove(item);
    }

    public boolean removeVotedItem(String item) {
        boolean a = askedItems.remove(item);
        boolean b = voteBannedItems().remove(item);
        return a || b;
    }

    /** Uzun silah seçimi. Takımda bir nişancı olur; yer doluysa false. */
    public boolean chooseGun(UUID id, Gun gun) {
        PlayerState player = players.get(id);
        if (player == null || !gun.primary() || phase != Phase.BUILD && phase != Phase.COUNTDOWN && phase != Phase.LOBBY) {
            return false;
        }
        if (gun == Gun.SNIPER && members(player.team()).stream().anyMatch(mate -> mate != player && mate.gun() == Gun.SNIPER)) {
            return false;
        }
        player.choose(gun);
        return true;
    }

    public Map<String, Integer> trapScores() {
        return trapScores;
    }

    public Map<TeamColor, List<String>> trapPlans() {
        return trapPlans;
    }

    /** İki takım arasında ateşkes var mı. */
    public boolean truceBetween(TeamColor one, TeamColor other) {
        return truces.stream().anyMatch(truce -> truce.binds(one, other));
    }

    // --- Ateşkes

    public List<Truce> truces() {
        return truces;
    }

    /** Takım herhangi bir ateşkeste mi. */
    public boolean atPeace(TeamColor team) {
        return truces.stream().anyMatch(truce -> truce.teams().contains(team));
    }

    private List<TeamColor> standing() {
        return teams.stream().filter(team -> !team.eliminated).map(TeamState::color).toList();
    }

    /** Sahadaki bütün takımlar aynı ateşkeste mi. */
    public boolean allAtPeace() {
        List<TeamColor> standing = standing();
        return truces.stream().anyMatch(truce -> truce.teams().containsAll(standing));
    }

    /** Bu takımlar ateşkes yapabilir mi. Üç ve daha çok takımda yalnız ikisinin ateşkesi raunt başına birdir. */
    public boolean mayTruce(List<TeamColor> parties) {
        if (!rules.truces || phase != Phase.BATTLE || paused || parties.size() < 2 || parties.stream().anyMatch(this::atPeace)) {
            return false;
        }
        return parties.containsAll(standing()) || parties.stream().noneMatch(color -> team(color).pairTruce);
    }

    public boolean startTruce(List<TeamColor> parties) {
        if (!mayTruce(parties)) {
            return false;
        }
        if (!parties.containsAll(standing())) {
            parties.forEach(color -> team(color).pairTruce = true);
        }
        truces.add(new Truce(parties, rules.truceTime));
        events().add(new MatchEvent.TruceChanged(List.copyOf(parties), MatchEvent.TruceStep.STARTED));
        return true;
    }

    public Truce truceOf(TeamColor team) {
        return truces.stream().filter(truce -> truce.teams().contains(team)).findFirst().orElse(null);
    }

    public void prolongTruce(TeamColor team) {
        Truce truce = truceOf(team);
        if (truce != null) {
            truce.left += rules.truceTime;
            events().add(new MatchEvent.TruceChanged(truce.teams(), MatchEvent.TruceStep.LONGER));
        }
    }

    /** Erken bitirme: 30 saniye önceden duyurulur. */
    public boolean endTruce(TeamColor team) {
        Truce truce = truceOf(team);
        if (truce == null || truce.left <= 600) {
            return false;
        }
        truce.left = 600;
        events().add(new MatchEvent.TruceChanged(truce.teams(), MatchEvent.TruceStep.ENDING));
        return true;
    }

    private void tickTruces() {
        for (Truce truce : List.copyOf(truces)) {
            if (--truce.left == 200) {
                events().add(new MatchEvent.TruceChanged(truce.teams(), MatchEvent.TruceStep.ENDING));
            } else if (truce.left <= 0) {
                truces.remove(truce);
                events().add(new MatchEvent.TruceChanged(truce.teams(), MatchEvent.TruceStep.OVER));
            }
        }
    }

    // --- Atölye

    /** Eylemin puanı kasaya girer; geride olan takım yarım kat fazla alır. */
    public int award(TeamColor color, int points) {
        TeamState team = color == null ? null : team(color);
        if (!rules.shop || team == null || team.eliminated || phase != Phase.BATTLE || points <= 0) {
            return 0;
        }
        int earned = behind(color) ? (points * 3 + 1) / 2 : points;
        team.points += earned;
        return earned;
    }

    /** Oylamayla veya rakipsiz testte istenen tam puanı kasaya ekler. */
    public int grantPoints(TeamColor color, int points) {
        TeamState team = color == null ? null : team(color);
        if (!rules.shop || team == null || team.eliminated || !phase.running() || points <= 0) {
            return 0;
        }
        team.points += points;
        return points;
    }

    public int price(TeamColor color, Good good) {
        if (good == Good.BREACH_TNT) {
            return Math.max(1, rules.breachTntPrice);
        }
        return good == Good.CLIP && team(color).has(Path.ATTACK, 1) ? 2 : good.price();
    }

    public Deal offer(UUID id, Good good) {
        PlayerState player = players.get(id);
        if (!rules.shop || player == null || !player.alive() || phase != Phase.BATTLE || paused) {
            return Deal.CLOSED;
        }
        TeamState team = team(player.team());
        if (team.bought(good) || good == Good.CLONE && !rules.clones || good == Good.CLIP && !rules.guns) {
            return Deal.SOLD_OUT;
        }
        if (good == Good.LIFE && team.lives * 2 >= team.cap) {
            return Deal.NOT_YET;
        }
        return team.points < price(player.team(), good) ? Deal.POOR : Deal.DONE;
    }

    /** Parayı düşer; malı oyun tarafı verir. */
    public Deal buy(UUID id, Good good) {
        Deal deal = offer(id, good);
        if (deal == Deal.DONE) {
            TeamState team = team(players.get(id).team());
            team.points -= price(team.color(), good);
            team.buy(good);
            if (good == Good.LIFE) {
                gain(team.color(), 1, MatchEvent.Gain.SHOP);
            }
        }
        return deal;
    }

    /** Verilemeyen malın parası geri döner. */
    public void refund(TeamColor color, Good good) {
        team(color).points += price(color, good);
    }

    public Deal upgrade(UUID id, Path path) {
        PlayerState player = players.get(id);
        if (!rules.shop || player == null || !player.alive() || phase != Phase.BATTLE || paused) {
            return Deal.CLOSED;
        }
        TeamState team = team(player.team());
        if (team.path != null && team.path != path) {
            return Deal.OTHER_PATH;
        }
        if (team.tier >= 2) {
            return Deal.SOLD_OUT;
        }
        int cost = team.tier == 0 ? Path.FIRST : Path.SECOND;
        if (team.points < cost) {
            return Deal.POOR;
        }
        team.points -= cost;
        team.path = path;
        team.tier++;
        return Deal.DONE;
    }

    // --- Roller

    public boolean chooseRole(UUID id, Role role) {
        PlayerState player = players.get(id);
        if (!rules.roles || player == null || phase != Phase.BUILD && phase != Phase.COUNTDOWN && phase != Phase.LOBBY) {
            return false;
        }
        if (role != null && members(player.team()).stream().anyMatch(mate -> mate != player && mate.role() == role)) {
            return false;
        }
        player.setRole(role);
        return true;
    }

    private boolean plays(UUID id, Role role) {
        PlayerState player = id == null ? null : players.get(id);
        return rules.roles && player != null && player.role() == role;
    }

    /** Bu oyuncunun birini kaldırma veya kurtarma süresi. */
    public int helpTime(UUID friend, boolean prison) {
        int time = prison ? rules.rescueTime : rules.reviveTime;
        PlayerState player = friend == null ? null : players.get(friend);
        if (player == null) {
            return time;
        }
        if (!prison && player.quickRevives > 0) {
            return Math.min(time, 40);
        }
        return plays(friend, Role.RESCUER) || !prison && team(player.team()).has(Path.ENDURE, 2) ? Math.min(time, 60) : time;
    }

    public int fixTime(UUID friend) {
        PlayerState player = friend == null ? null : players.get(friend);
        boolean fast = plays(friend, Role.ENGINEER) || player != null && team(player.team()).has(Path.CASTLE, 1);
        return fast ? Math.min(rules.generatorFix, 200) : rules.generatorFix;
    }

    // --- İkmal ve gözetleme

    public List<Crate> crates() {
        return crates;
    }

    /** Yeni ikmal zamanı geldiyse bir kez true. */
    public boolean crateDue() {
        if (!rules.shop || crateTimer < rules.crateEvery - rules.crateNotice) {
            return false;
        }
        crateTimer = -rules.crateNotice;
        return true;
    }

    public TeamColor watchOwner() {
        return watchOwner;
    }

    public TeamColor objectiveOwner() {
        return objectiveOwner;
    }

    public TeamColor watchWorker() {
        return watchWorker;
    }

    public int watchWork() {
        return watchWork;
    }

    public boolean watchContested() {
        return watchContested;
    }

    /**
     * Gözetleme kulesindeki takımlar; sıfırlanmayan çekişmeli (tug-of-war) ele geçirme.
     *
     * @return bu tick'te ele geçirildiyse takımın kazandığı puan, yoksa 0
     */
    public int holdWatch(Set<TeamColor> present) {
        if (!rules.watch || phase != Phase.BATTLE || paused) {
            return 0;
        }
        if (present.size() >= 2) {
            watchContested = true;
            return 0;
        }
        watchContested = false;
        if (present.isEmpty()) {
            return 0;
        }
        TeamColor only = present.iterator().next();
        if (watchWorker == null || watchWork <= 0) {
            if (only == watchOwner) {
                watchWorker = null;
                watchWork = 0;
                return 0;
            }
            watchWorker = only;
            watchWork = 1;
        } else if (watchWorker == only) {
            watchWork++;
        } else {
            watchWork--;
            if (watchWork <= 0) {
                watchWork = 0;
                watchWorker = only == watchOwner ? null : only;
            }
            return 0;
        }
        if (watchWorker != null && watchWork >= rules.watchHold) {
            watchOwner = watchWorker;
            watchWorker = null;
            watchWork = 0;
            watchContested = false;
            watchTimer = 0;
            events().add(new MatchEvent.WatchTaken(watchOwner));
            events().add(new MatchEvent.WatchReveal(watchOwner));
            return award(watchOwner, rules.pointsCapture);
        }
        return 0;
    }

    /** Karakol ve kule yeni raunda sahipsiz, yarım ilerlemesi olmadan başlar. */
    private void clearPoints() {
        watchOwner = null;
        watchWorker = null;
        watchWork = 0;
        watchContested = false;
        watchTimer = 0;
        objectiveOwner = null;
        idleHolder = null;
        idleTicks = 0;
        idleContested = false;
        holdPointsTimer = 0;
    }

    private void tickSupplies() {
        if (!allAtPeace()) {
            crateTimer++;
            if (watchOwner != null && !team(watchOwner).eliminated && ++watchTimer >= rules.watchEvery) {
                watchTimer = 0;
                events().add(new MatchEvent.WatchReveal(watchOwner));
            }
        }
        if (rules.shop && ++pointsTimer >= rules.pointsEvery) {
            pointsTimer = 0;
            for (TeamState team : teams) {
                team.points += team.eliminated ? 0 : 1;
            }
        }
        if (rules.shop && rules.pointsHold > 0 && rules.pointsHoldEvery > 0 && !allAtPeace() && ++holdPointsTimer >= rules.pointsHoldEvery) {
            holdPointsTimer = 0;
            if (watchOwner != null && !team(watchOwner).eliminated) {
                award(watchOwner, rules.pointsHold);
            }
            if (objectiveOwner != null && !team(objectiveOwner).eliminated) {
                award(objectiveOwner, rules.pointsHold);
            }
        }
        for (TeamState team : teams) {
            team.fortress = Math.max(0, team.fortress - 1);
            if (team.generatorDown > 0 && team.spares > 0) {
                team.spares--;
                team.generatorDown = 0;
                team.generatorWork = 0;
                events().add(new MatchEvent.GeneratorChanged(team.color(), true, null));
            }
        }
    }

    public ArenaSettings arena() {
        return arena;
    }

    public int originX() {
        return originX;
    }

    public int originZ() {
        return originZ;
    }

    public MatchOptions options() {
        return options;
    }

    public Rules rules() {
        return rules;
    }

    /** Kurallar yapımda değişebilir; savaş başlarken bir kez daha yazılır, sonra sabittir. */
    public void setOptions(MatchOptions next) {
        options = next;
    }

    public void setRules(Rules next) {
        rules = next;
    }

    public boolean paused() {
        return paused;
    }

    public int resumeLeft() {
        return resumeLeft;
    }

    public int nextRoundLeft() {
        return nextRoundLeft;
    }

    /** Son raunt bitti mi. */
    public boolean finalRound() {
        return rules.rounds > 0 && round >= rules.rounds;
    }

    public List<Relic> relics() {
        return relics;
    }

    public Relic banner(TeamColor owner) {
        for (Relic relic : relics) {
            if (relic.kind() == Relic.Kind.BANNER && relic.owner() == owner) {
                return relic;
            }
        }
        return null;
    }

    /** Hedef Karakolu savaşın ilk anından sonuna kadar açıktır; yalnız ayardan kapatılır. */
    public boolean idleOpen() {
        return rules.objective && phase == Phase.BATTLE;
    }

    public TeamColor idleHolder() {
        return idleHolder;
    }

    public int idleTicks() {
        return idleTicks;
    }

    public boolean idleContested() {
        return idleContested;
    }

    public Phase phase() {
        return phase;
    }

    public int timer() {
        return timer;
    }

    public int round() {
        return round;
    }

    public long clock() {
        return clock;
    }

    public TeamColor winner() {
        return winner;
    }

    /** Tek takımla başlatılmış deneme; kazanan aranmaz. */
    public boolean practice() {
        return practice;
    }

    public boolean arenaReady() {
        return arenaReady;
    }

    public void setArenaReady(boolean ready) {
        arenaReady = ready;
    }

    /** Orta duvar tamamen indi mi. Savaş ancak o zaman başlar. */
    public boolean wallDown() {
        return wallDown;
    }

    public void setWallDown(boolean down) {
        wallDown = down;
    }

    public List<TeamState> teams() {
        return teams;
    }

    public TeamState team(TeamColor color) {
        for (TeamState team : teams) {
            if (team.color() == color) {
                return team;
            }
        }
        return null;
    }

    public Collection<PlayerState> players() {
        return players.values();
    }

    public PlayerState player(UUID id) {
        return players.get(id);
    }

    public List<PlayerState> members(TeamColor color) {
        List<PlayerState> result = new ArrayList<>();
        for (PlayerState player : players.values()) {
            if (player.team() == color) {
                result.add(player);
            }
        }
        return result;
    }

    public int aliveCount(TeamColor color) {
        int count = 0;
        for (PlayerState player : players.values()) {
            if (player.team() == color && player.alive()) {
                count++;
            }
        }
        return count;
    }

    /** Bütün takımlar dışarıdan izleyiciye izin verdi mi. */
    public boolean outsiders() {
        return outsiders;
    }

    public void setOutsiders(boolean allowed) {
        outsiders = allowed;
    }

    public ArenaLayout layout() {
        if (layout == null) {
            TeamColor[] colors = new TeamColor[ArenaLayout.slotCount(arena.teams())];
            for (TeamState team : teams) {
                colors[team.slot()] = team.color();
            }
            layout = new ArenaLayout(arena, originX, originZ, java.util.Arrays.asList(colors));
        }
        return layout;
    }

    public Zone zoneAt(int x, int y, int z) {
        return layout().zoneAt(x, y, z, phase.wallStanding());
    }

    /** Bildirilmemiş olayları verir ve listeyi boşaltır. */
    public List<MatchEvent> drainEvents() {
        if (events == null || events.isEmpty()) {
            events = new ArrayList<>();
            return List.of();
        }
        List<MatchEvent> result = events;
        events = new ArrayList<>();
        return result;
    }

    // --- Aşamalar

    /**
     * Yapımı başlatır. Oyuncusu olan takımlar bölmelere sırayla yerleşir.
     *
     * @param allowSingle kurucunun tek başına denemesi için tek takıma izin verir
     */
    public StartProblem startBuild(Roster roster, Collection<UUID> online, boolean allowSingle) {
        return startBuild(roster, online, allowSingle, false);
    }

    /**
     * @param staggered parçalı yapım: tek takımda kayıtlı oyuncu olsa da (ya da hiç olmasa da) deneme değil,
     *                  gerçek çok takımlı yapım başlar; sonradan gelenler yapım sürerken katılabilir
     */
    public StartProblem startBuild(Roster roster, Collection<UUID> online, boolean allowSingle, boolean staggered) {
        if (phase != Phase.LOBBY) {
            return StartProblem.WRONG_PHASE;
        }
        if (!arenaReady) {
            return StartProblem.ARENA_NOT_READY;
        }
        List<Team> filled = new ArrayList<>();
        for (Team team : roster.teams()) {
            if (!team.members().isEmpty()) {
                filled.add(team);
            }
        }
        if (filled.size() > arena.teams()) {
            return StartProblem.TOO_MANY_TEAMS;
        }
        boolean partial = staggered && !allowSingle && filled.size() < 2;
        List<Team> chosen = filled;
        if (partial) {
            // Parçalı yapım: arenadaki takımlar, üyesi olmasa da, kendi bölmeleriyle maça girer.
            chosen = new ArrayList<>();
            for (Team team : roster.teams()) {
                if (chosen.size() < arena.teams()) {
                    chosen.add(team);
                }
            }
            if (!filled.isEmpty() && !chosen.contains(filled.get(0))) {
                chosen.set(chosen.size() - 1, filled.get(0));
            }
        }
        if (!partial && (filled.isEmpty() || filled.size() < 2 && !allowSingle)) {
            return StartProblem.NOT_ENOUGH_TEAMS;
        }
        if (partial && chosen.isEmpty()) {
            return StartProblem.NOT_ENOUGH_TEAMS;
        }
        practice = !partial && filled.size() < 2;
        teams.clear();
        players.clear();
        for (Team team : chosen) {
            teams.add(new TeamState(team.color(), team.name(), teams.size()));
            team.members().forEach((id, name) -> {
                PlayerState player = new PlayerState(id, name, team.color());
                player.online = online.contains(id);
                players.put(id, player);
            });
        }
        layout = null;
        moveTo(Phase.BUILD, 0);
        return StartProblem.NONE;
    }

    /** Yapım sürerken takıma oyuncu katar. */
    public PlayerState addPlayer(UUID id, String name, TeamColor color, boolean online) {
        if (phase != Phase.BUILD || team(color) == null) {
            return null;
        }
        PlayerState player = new PlayerState(id, name, color);
        player.online = online;
        players.put(id, player);
        return player;
    }

    /** Yapım sürerken oyuncuyu maçtan çıkarır. */
    public boolean removePlayer(UUID id) {
        if (phase != Phase.BUILD) {
            return false;
        }
        return players.remove(id) != null;
    }

    /** Hazır oyunu değiştirir. Aşama uygun değilse false döner. */
    public boolean setReady(UUID id, boolean ready) {
        PlayerState player = players.get(id);
        if (player == null || phase != Phase.BUILD && phase != Phase.COUNTDOWN) {
            return false;
        }
        player.ready = ready;
        if (phase == Phase.COUNTDOWN && !ready) {
            cancelCountdown();
        } else if (phase == Phase.BUILD && allReady()) {
            moveTo(Phase.COUNTDOWN, options.countdown());
        }
        return true;
    }

    /** Takımın çevrimiçi bütün oyuncuları onayladıysa takım hazırdır. */
    public boolean teamReady(TeamColor color) {
        boolean any = false;
        for (PlayerState player : players.values()) {
            if (player.team() == color && player.online) {
                if (!player.ready) {
                    return false;
                }
                any = true;
            }
        }
        return any;
    }

    /** Kontrolde sorunu çıkan takımın hazır oyunu geri alır; öteki takımların oyu durur. */
    public void clearReady(TeamColor color) {
        for (PlayerState player : members(color)) {
            player.ready = false;
        }
        if (phase == Phase.COUNTDOWN) {
            cancelCountdown();
        }
    }

    private boolean allReady() {
        for (TeamState team : teams) {
            if (!teamReady(team.color())) {
                return false;
            }
        }
        return !teams.isEmpty();
    }

    private void cancelCountdown() {
        moveTo(Phase.BUILD, 0);
        events().add(new MatchEvent.CountdownCancelled());
    }

    /** Aynı kulelerle yeni raunt: orta duvar geri gelir, tamir için yapıma dönülür. */
    public boolean nextRound() {
        if (phase != Phase.ENDED) {
            return false;
        }
        round++;
        nextRoundLeft = -1;
        winner = null;
        for (TeamState team : teams) {
            team.eliminated = false;
            team.emptyTicks = 0;
            team.closeShop(rules.pointsCarry);
        }
        truces.clear();
        crates.clear();
        clearPoints();
        for (PlayerState player : players.values()) {
            stand(player);
            player.quickRevives = 0;
            player.ready = false;
            player.protection = 0;
        }
        moveTo(Phase.BUILD, 0);
        return true;
    }

    private static void stand(PlayerState player) {
        player.status = PlayerState.Status.ALIVE;
        player.downs = 0;
        player.lastStand = 0;
        player.clearFall();
    }

    public boolean stoppedByHand() {
        return stoppedByHand;
    }

    public Phase phaseBeforeStop() {
        return phaseBeforeStop;
    }

    /** Kurucunun maçı kazanansız bitirmesi. */
    public boolean stop() {
        if (!phase.running()) {
            return false;
        }
        phaseBeforeStop = phase;
        stoppedByHand = true;
        finish(null);
        nextRoundLeft = -1;
        return true;
    }

    /** Arşiv kaydından maçı kaldığı aşamaya ve mevcut takım/puan/hak durumuna geri döndürür. */
    public void resumeFromArchive() {
        Phase target = phase;
        if (phase == Phase.ENDED) {
            if (phaseBeforeStop == Phase.BATTLE) {
                target = Phase.BATTLE;
            } else {
                target = Phase.BUILD;
            }
        } else if (phase == Phase.COUNTDOWN || phase == Phase.OPENING || phase == Phase.LOBBY) {
            target = Phase.BUILD;
        }
        phase = target;
        winner = null;
        nextRoundLeft = -1;
        paused = false;
        resumeLeft = -1;
        votes.clear();
        if (target == Phase.BUILD) {
            wallDown = false;
            for (PlayerState player : players.values()) {
                player.ready = false;
            }
        } else if (target == Phase.BATTLE) {
            wallDown = true;
        }
        events().clear();
    }

    // --- Oylama

    public List<Vote> votes() {
        return votes;
    }

    public Vote vote(int number) {
        for (Vote vote : votes) {
            if (vote.id() == number) {
                return vote;
            }
        }
        return null;
    }

    /**
     * Oylama açar. Sorulacak başka takım yoksa hemen geçer.
     *
     * @param asked oyu beklenen takımlar; başlatan takım kabul etmiş sayılır
     * @return aynı türde ve içerikte açık bir oylama varsa null
     */
    public Vote openVote(Vote.Kind kind, TeamColor starter, String payload, int ticks, List<TeamColor> asked) {
        for (Vote open : votes) {
            if (open.kind() == kind && open.payload().equals(payload)) {
                return null;
            }
        }
        Vote vote = new Vote(nextVote++, kind, starter, payload, ticks, asked);
        if (vote.passed()) {
            events().add(new MatchEvent.VoteClosed(vote, true));
        } else {
            votes.add(vote);
            events().add(new MatchEvent.VoteOpened(vote));
        }
        return vote;
    }

    /** Takımın son verdiği cevap geçerlidir. */
    public boolean answerVote(int number, TeamColor team, boolean yes) {
        Vote vote = vote(number);
        if (vote == null || !vote.give(team, yes)) {
            return false;
        }
        if (vote.rejected() || vote.passed()) {
            votes.remove(vote);
            events().add(new MatchEvent.VoteClosed(vote, vote.passed()));
        }
        return true;
    }

    private void tickVotes() {
        for (Vote vote : List.copyOf(votes)) {
            if (vote.tick()) {
                votes.remove(vote);
                events().add(new MatchEvent.VoteClosed(vote, false));
            }
        }
    }

    public void tick() {
        tickVotes();
        if (paused) {
            tickPause();
            return;
        }
        clock++;
        switch (phase) {
            case COUNTDOWN -> {
                if (!allReady()) {
                    cancelCountdown();
                    return;
                }
                if (timer % 20 == 0 && timer > 0) {
                    events().add(new MatchEvent.CountdownSecond(timer / 20));
                }
                if (--timer <= 0) {
                    beginOpening();
                }
            }
            case OPENING -> {
                timer = Math.max(0, timer - 1);
                if (timer == 0 && wallDown) {
                    battleStarted = clock;
                    moveTo(Phase.BATTLE, 0);
                }
            }
            case BATTLE -> tickBattle();
            case ENDED -> {
                if (nextRoundLeft >= 0 && nextRoundLeft-- == 0) {
                    nextRound();
                }
            }
            default -> {
            }
        }
    }

    // --- Durdurma

    /** Bütün takımların kabul ettiği durdurma. Süreler, yanan TNT ve oyuncular olduğu yerde kalır. */
    public boolean pause() {
        if (paused || phase != Phase.BATTLE) {
            return false;
        }
        paused = true;
        resumeLeft = -1;
        for (TeamState team : teams) {
            team.resumeReady = false;
        }
        events().add(new MatchEvent.Paused());
        return true;
    }

    /** Takımın devam oyunu değiştirir. Çevrimiçi oyuncusu olan bütün takımlar hazır olunca sayım başlar. */
    public boolean setResumeReady(TeamColor color, boolean ready) {
        TeamState team = team(color);
        if (!paused || team == null) {
            return false;
        }
        team.resumeReady = ready;
        resumeLeft = canResume() ? rules.resumeCountdown : -1;
        return true;
    }

    private boolean canResume() {
        boolean any = false;
        for (TeamState team : teams) {
            boolean online = members(team.color()).stream().anyMatch(PlayerState::online);
            if (!team.eliminated && online) {
                if (!team.resumeReady) {
                    return false;
                }
                any = true;
            }
        }
        return any;
    }

    private void tickPause() {
        if (resumeLeft < 0) {
            return;
        }
        if (!canResume()) {
            resumeLeft = -1;
            return;
        }
        if (resumeLeft % 20 == 0 && resumeLeft > 0) {
            events().add(new MatchEvent.CountdownSecond(resumeLeft / 20));
        }
        if (resumeLeft-- == 0) {
            paused = false;
            events().add(new MatchEvent.Resumed());
        }
    }

    private void beginOpening() {
        int largest = 0;
        for (TeamState team : teams) {
            largest = Math.max(largest, members(team.color()).size());
        }
        relics.clear();
        // Eski sürümden kalan yarım ilerleme de burada silinir.
        clearPoints();
        stoppedByHand = false;
        players.values().forEach(PlayerState::beginRound);
        for (TeamState team : teams) {
            team.cap = largest * options.livesPerPlayer();
            team.lives = team.withdrawn ? 0 : team.cap;
            team.eliminated = team.withdrawn;
            team.emptyTicks = 0;
            team.lastStandUsed = false;
            team.startRound(rules);
            if (rules.banners && !team.withdrawn) {
                relics.add(new Relic(Relic.Kind.BANNER, team.color(), null, Relic.State.HOME));
            }
        }
        moveTo(Phase.OPENING, options.opening());
    }

    private void tickBattle() {
        for (PlayerState player : List.copyOf(players.values())) {
            tickPlayer(player);
            if (phase != Phase.BATTLE) {
                return;
            }
        }
        for (TeamState team : teams) {
            if (team.eliminated || aliveCount(team.color()) > 0 || team.lives <= 0) {
                team.emptyTicks = 0;
                continue;
            }
            if (++team.emptyTicks >= options.autoRespawn()) {
                for (PlayerState player : members(team.color())) {
                    if (player.online && player.dead()) {
                        revive(team, player, true);
                        break;
                    }
                }
            }
        }
        if (rules.guns && ++rackTimer >= rules.clipEvery) {
            rackTimer = 0;
            players.values().forEach(player -> player.supply(rules.clipMax));
        }
        for (TeamState team : teams) {
            team.generatorSafe = Math.max(0, team.generatorSafe - 1);
            if (team.generatorDown > 0 && --team.generatorDown == 0) {
                team.generatorWork = 0;
                events().add(new MatchEvent.GeneratorChanged(team.color(), true, null));
            }
        }
        tickRelics();
        tickTruces();
        tickSupplies();
        tickLastStand();
    }

    /** Çevrimdışı oyuncunun hiçbir süresi ilerlemez. */
    private void tickPlayer(PlayerState player) {
        if (!player.online) {
            return;
        }
        player.protection = Math.max(0, player.protection - 1);
        player.fireGrace = Math.max(0, player.fireGrace - 1);
        player.lastStand = Math.max(0, player.lastStand - 1);
        player.roleWait = Math.max(0, player.roleWait - 1);
        player.cloneWait = Math.max(0, player.cloneWait - 1);
        if (player.status == PlayerState.Status.DOWNED && atPeace(player.team())
                || player.status == PlayerState.Status.CAPTIVE && truceBetween(player.team(), player.captor)) {
            return;
        }
        if (player.status == PlayerState.Status.DOWNED && --player.left <= 0) {
            kill(player);
        } else if (player.status == PlayerState.Status.CAPTIVE && --player.left <= 0) {
            player.downedBy = player.captor;
            player.downer = null;
            kill(player);
        }
    }

    // --- Savaş

    /**
     * Canı biten oyuncu: yere düşer veya ölür.
     *
     * @param by     düşüren oyuncu; yoksa null
     * @param byTeam ölümün yazılacağı takım; bilinmiyorsa null
     * @param trap   tuzak, redstone TNT'si veya rakip alandaki ortam hasarı mı
     */
    public boolean fall(UUID victim, UUID by, TeamColor byTeam, boolean trap) {
        PlayerState player = players.get(victim);
        if (phase != Phase.BATTLE || player == null || !player.alive()) {
            return false;
        }
        PlayerState source = by == null ? null : players.get(by);
        TeamColor credit = source != null ? source.team() : byTeam;
        boolean enemy = credit != null && credit != player.team();
        player.downedBy = enemy ? credit : null;
        player.downer = enemy && source != null ? by : null;
        player.protection = 0;
        player.lastStand = 0;
        boolean solo = members(player.team()).size() == 1 && !rules.soloDowned;
        boolean hope = aliveCount(player.team()) > 1 || team(player.team()).lives > 0;
        if (!rules.downed || solo || !hope || player.downs >= rules.downsPerLife) {
            kill(player);
            return true;
        }
        player.status = PlayerState.Status.DOWNED;
        player.downs++;
        player.trapped = trap && enemy;
        player.left = player.trapped ? rules.trapDownTime : rules.downTime;
        player.helpTicks = 0;
        player.enemyTicks = 0;
        player.count(Stat.DOWNS, 1);
        if (player.trapped && !team(credit).eliminated && clock - player.rewardedAt >= rules.repeatKill) {
            award(credit, rules.pointsTrap);
            player.trapPaid = credit;
        }
        events().add(new MatchEvent.PlayerDowned(victim, player.downer, player.downedBy, player.trapped));
        dropCarried(player.id());
        checkHopeless(player.team());
        return true;
    }

    /** Yerdeki veya esir oyuncunun yanındakiler. Her tick çağrılır. */
    public void attend(UUID id, UUID friend, int friendTime, UUID enemy, boolean capture) {
        PlayerState player = players.get(id);
        if (phase != Phase.BATTLE || player == null) {
            return;
        }
        if (enemy != null && truceBetween(player.team(), players.get(enemy).team())) {
            enemy = null;
        }
        if (player.status == PlayerState.Status.DOWNED) {
            player.near(friend != null, enemy != null);
            if (player.helpTicks >= friendTime) {
                rescue(player, friend, false);
            } else if (player.enemyTicks >= rules.finishTime) {
                PlayerState source = players.get(enemy);
                if (capture && rules.captives && carriedBy(enemy) == null && team(source.team()).post(PostKind.DUNGEON) != null) {
                    player.status = PlayerState.Status.CARRIED;
                    player.carrier = enemy;
                    player.helpTicks = 0;
                    player.enemyTicks = 0;
                    events().add(new MatchEvent.PlayerCarried(id, enemy));
                } else {
                    player.downedBy = source.team();
                    player.downer = enemy;
                    kill(player);
                }
            }
        } else if (player.status == PlayerState.Status.CAPTIVE) {
            player.near(friend != null, false);
            if (player.helpTicks >= friendTime) {
                rescue(player, friend, true);
            }
        }
    }

    private void rescue(PlayerState player, UUID helper, boolean prison) {
        player.status = PlayerState.Status.ALIVE;
        player.clearFall();
        player.fireGrace = rules.fireGrace;
        PlayerState friend = players.get(helper);
        if (friend != null) {
            friend.count(prison ? Stat.RESCUES : Stat.REVIVES, 1);
            award(friend.team(), prison ? rules.pointsRescue : rules.pointsRevive);
            if (!prison) {
                friend.quickRevives = Math.max(0, friend.quickRevives - 1);
            }
        }
        if (player.trapPaid != null) {
            player.trapPaid = null;
        }
        events().add(new MatchEvent.PlayerRescued(player.id(), helper, prison));
    }

    /** Bu oyuncunun taşıdığı esir; yoksa null. */
    public PlayerState carriedBy(UUID carrier) {
        for (PlayerState player : players.values()) {
            if (player.status == PlayerState.Status.CARRIED && carrier.equals(player.carrier)) {
                return player;
            }
        }
        return null;
    }

    /** Taşıyan kendi zindanına vardı. */
    public boolean imprison(UUID id) {
        PlayerState player = players.get(id);
        if (player == null || player.status != PlayerState.Status.CARRIED) {
            return false;
        }
        PlayerState carrier = players.get(player.carrier);
        carrier.count(Stat.CAPTURES, 1);
        player.captor = carrier.team();
        player.carrier = null;
        player.status = PlayerState.Status.CAPTIVE;
        player.left = rules.holdTime;
        player.helpTicks = 0;
        events().add(new MatchEvent.PlayerImprisoned(id, player.captor));
        checkHopeless(player.team());
        return true;
    }

    /** Taşıyan düştü, çıktı veya bıraktı: esir yerde, kalan süresiyle sürer. */
    public void dropCarried(UUID carrier) {
        PlayerState player = carriedBy(carrier);
        if (player != null) {
            player.status = PlayerState.Status.DOWNED;
            player.carrier = null;
            events().add(new MatchEvent.PlayerDropped(player.id()));
            checkHopeless(player.team());
        }
    }

    /** Ayakta arkadaşı ve takımının hakkı kalmayan yerdeki oyuncu beklemeden ölür. */
    private void checkHopeless(TeamColor color) {
        TeamState team = team(color);
        if (phase != Phase.BATTLE || aliveCount(color) > 0 || team.lives > 0) {
            return;
        }
        for (PlayerState player : members(color)) {
            if (player.status == PlayerState.Status.DOWNED) {
                kill(player);
            }
        }
    }

    /** Ölüm: hak kazancının doğduğu tek yer. */
    private void kill(PlayerState player) {
        TeamColor credit = player.downedBy;
        UUID killer = player.downer;
        dropCarried(player.id());
        player.clearFall();
        player.status = PlayerState.Status.DEAD;
        player.deaths++;
        player.count(Stat.DEATHS, 1);
        player.protection = 0;
        player.lastStand = 0;
        PlayerState by = killer == null ? null : players.get(killer);
        if (by != null) {
            by.kills++;
            by.count(Stat.KILLS, 1);
            by.addClips(rules.clipsPerKill);
        }
        events().add(new MatchEvent.PlayerDied(player.id(), killer, credit));
        if (credit != null && !team(credit).eliminated && clock - player.rewardedAt >= rules.repeatKill) {
            player.rewardedAt = clock;
            award(credit, player.trapPaid == credit ? Math.max(0, rules.pointsKill - rules.pointsTrap) : rules.pointsKill);
            gain(credit, behind(credit) ? rules.killRewardBehind : rules.killReward, MatchEvent.Gain.KILL);
        }
        player.trapPaid = null;
        if (rules.dogTags && members(player.team()).size() > 1) {
            Relic tag = new Relic(Relic.Kind.TAG, player.team(), player.id(), Relic.State.DROPPED);
            tag.left = rules.dogTagTime;
            relics.add(tag);
            events().add(new MatchEvent.RelicChanged(tag, null, null));
        }
        checkHopeless(player.team());
        if (phase == Phase.BATTLE) {
            checkElimination();
        }
    }

    /** Havuzu, elenmemiş takımların ortalamasından düşük mü. */
    public boolean behind(TeamColor color) {
        int total = 0;
        int count = 0;
        for (TeamState team : teams) {
            if (!team.eliminated) {
                total += team.lives;
                count++;
            }
        }
        return count > 0 && team(color).lives * count < total;
    }

    /** Havuza hak ekler; başlangıç sayısını aşmaz. */
    public void gain(TeamColor color, int amount, MatchEvent.Gain why) {
        TeamState team = team(color);
        int before = team.lives;
        team.gain(amount);
        if (team.lives > before) {
            events().add(new MatchEvent.LivesGained(color, team.lives - before, why));
        }
    }

    public boolean canRespawn(UUID id) {
        PlayerState player = players.get(id);
        return phase == Phase.BATTLE && !paused && player != null && player.dead() && team(player.team()).lives > 0;
    }

    public boolean respawn(UUID id) {
        if (!canRespawn(id)) {
            return false;
        }
        PlayerState player = players.get(id);
        revive(team(player.team()), player, false);
        return true;
    }

    /** Yerdeki oyuncu beklemeyi bırakır: ölür ve hak varsa hemen canlanır. */
    public boolean giveUp(UUID id) {
        PlayerState player = players.get(id);
        if (phase != Phase.BATTLE || paused || player == null || player.status != PlayerState.Status.DOWNED) {
            return false;
        }
        kill(player);
        respawn(id);
        return true;
    }

    /** Hapis tuzağında kalan oyuncu bir hak harcayıp üssüne döner; kimse ödül almaz. */
    public boolean leavePrison(UUID id) {
        PlayerState player = players.get(id);
        if (phase != Phase.BATTLE || paused || player == null || !player.alive() || team(player.team()).lives <= 0) {
            return false;
        }
        player.status = PlayerState.Status.DEAD;
        revive(team(player.team()), player, false);
        return true;
    }

    private void revive(TeamState team, PlayerState player, boolean automatic) {
        team.lives--;
        returnToLife(team, player, automatic, false);
    }

    private void returnToLife(TeamState team, PlayerState player, boolean automatic, boolean free) {
        team.emptyTicks = 0;
        stand(player);
        player.protection = options.spawnProtection();
        player.protectionBreaks = true;
        relics.removeIf(relic -> {
            boolean own = relic.kind() == Relic.Kind.TAG && player.id().equals(relic.player());
            if (own) {
                events().add(new MatchEvent.RelicChanged(relic, relic.state(), null));
            }
            return own;
        });
        events().add(new MatchEvent.PlayerRespawned(player.id(), automatic, free, team.lives));
    }

    // --- Künye ve sancak

    /** Künyenin veya sancağın yeri değişti: yere düştüğü noktayı yazar. */
    public void placeRelic(Relic relic, double x, double y, double z) {
        relic.x = x;
        relic.y = y;
        relic.z = z;
    }

    /** Oyuncu bir görev eşyasına ulaştı. Kendi sancağına dokunan onu yerine gönderir. */
    public boolean touch(UUID id, Relic relic) {
        PlayerState player = players.get(id);
        if (player == null || !player.alive() || relic.state == Relic.State.CARRIED || relic.state == Relic.State.AWAY) {
            return false;
        }
        boolean own = player.team() == relic.owner();
        if (relic.kind() == Relic.Kind.TAG && !own || relic.kind() == Relic.Kind.BANNER && own && relic.state == Relic.State.HOME) {
            return false;
        }
        Relic.State from = relic.state;
        if (relic.kind() == Relic.Kind.BANNER && own) {
            relic.state = Relic.State.HOME;
        } else {
            relic.state = Relic.State.CARRIED;
            relic.carrier = id;
        }
        events().add(new MatchEvent.RelicChanged(relic, from, id));
        return true;
    }

    public List<Relic> relicsOf(UUID carrier) {
        return relics.stream().filter(relic -> relic.state == Relic.State.CARRIED && carrier.equals(relic.carrier)).toList();
    }

    /** Taşıyan öldü, düştü veya çıktı. */
    public void dropRelics(UUID carrier, double x, double y, double z) {
        for (Relic relic : relicsOf(carrier)) {
            relic.drop(x, y, z);
            if (relic.kind() == Relic.Kind.BANNER) {
                relic.left = rules.bannerDropReturn;
            }
            events().add(new MatchEvent.RelicChanged(relic, Relic.State.CARRIED, null));
        }
    }

    /** Taşıyan kendi üssüne vardı: künyenin sahibi canlanır, sancak hak kazandırır. */
    public void deliver(UUID carrier) {
        PlayerState player = players.get(carrier);
        for (Relic relic : relicsOf(carrier)) {
            if (relic.kind() == Relic.Kind.TAG) {
                PlayerState owner = players.get(relic.player());
                if (owner != null && owner.dead()) {
                    player.count(Stat.TAGS, 1);
                    award(player.team(), rules.pointsRevive);
                    returnToLife(team(owner.team()), owner, false, true);
                } else {
                    relics.remove(relic);
                }
            } else {
                relic.state = Relic.State.AWAY;
                relic.carrier = null;
                relic.left = rules.bannerAway;
                player.count(Stat.BANNERS, 1);
                award(player.team(), rules.pointsBanner);
                events().add(new MatchEvent.RelicChanged(relic, Relic.State.CARRIED, carrier));
                gain(player.team(), rules.bannerReward, MatchEvent.Gain.BANNER);
            }
        }
    }

    private void tickRelics() {
        for (Relic relic : List.copyOf(relics)) {
            boolean counts = relic.kind() == Relic.Kind.TAG || relic.state == Relic.State.DROPPED || relic.state == Relic.State.AWAY;
            if (!counts || --relic.left > 0) {
                continue;
            }
            Relic.State from = relic.state;
            if (relic.kind() == Relic.Kind.TAG) {
                relics.remove(relic);
                relic.state = Relic.State.AWAY;
            } else {
                relic.state = Relic.State.HOME;
            }
            events().add(new MatchEvent.RelicChanged(relic, from, null));
        }
    }

    // --- Jeneratör

    public boolean generatorWorks(TeamColor color) {
        TeamState team = team(color);
        return team != null && team.generatorDown == 0 && team.post(PostKind.GENERATOR) != null;
    }

    /**
     * Jeneratörün yanındakiler; her tick çağrılır. Çalışanı rakip bozar, bozuğu sahibi onarır. İkisi
     * birden oradaysa iş ilerlemez.
     *
     * @param fixTime onaranın süresi; mühendis daha hızlıdır
     */
    public void tendGenerator(TeamColor color, UUID enemy, UUID friend, int fixTime) {
        TeamState team = team(color);
        if (phase != Phase.BATTLE || paused || team.post(PostKind.GENERATOR) == null) {
            return;
        }
        boolean works = team.generatorDown == 0;
        UUID worker = works ? enemy : friend;
        UUID guard = works ? friend : enemy;
        if (works && enemy != null && truceBetween(color, players.get(enemy).team())) {
            worker = null;
        }
        if (worker == null || guard != null || works && team.generatorSafe > 0) {
            team.generatorWork = 0;
            return;
        }
        if (++team.generatorWork < (works ? rules.generatorBreak : fixTime)) {
            return;
        }
        team.generatorWork = 0;
        if (works) {
            team.generatorDown = rules.generatorDown;
            team.generatorSafe = rules.generatorSafe;
            players.get(worker).count(Stat.SABOTAGES, 1);
            award(players.get(worker).team(), rules.pointsSabotage);
        } else {
            team.generatorDown = 0;
        }
        events().add(new MatchEvent.GeneratorChanged(color, !works, worker));
    }

    /** 3 aşamalı devre kesme mini oyunu tamamlanınca rakip jeneratörü anında bozar. */
    public boolean sabotageGenerator(TeamColor color, UUID enemy) {
        TeamState team = team(color);
        PlayerState attacker = enemy == null ? null : players.get(enemy);
        if (phase != Phase.BATTLE || paused || team == null || attacker == null || !attacker.alive()
                || attacker.team() == color || team.post(PostKind.GENERATOR) == null
                || team.generatorDown > 0 || team.generatorSafe > 0 || truceBetween(color, attacker.team())) {
            return false;
        }
        team.generatorWork = 0;
        team.generatorDown = rules.generatorDown;
        team.generatorSafe = rules.generatorSafe;
        attacker.count(Stat.SABOTAGES, 1);
        award(attacker.team(), rules.pointsSabotage);
        events().add(new MatchEvent.GeneratorChanged(color, false, enemy));
        return true;
    }

    // --- Hedef Karakolu ve son direniş

    /**
     * Hedef Karakolu'ndaki takımlar; sıfırlanmayan çekişmeli (tug-of-war) ele geçirme.
     *
     * @return bu tick'te ele geçirildiyse takımın kazandığı puan, yoksa 0
     */
    public int holdIdle(Set<TeamColor> standing) {
        if (!idleOpen() || paused) {
            return 0;
        }
        if (standing.size() >= 2) {
            idleContested = true;
            return 0;
        }
        idleContested = false;
        if (standing.isEmpty()) {
            return 0;
        }
        TeamColor only = standing.iterator().next();
        if (idleHolder == null || idleTicks <= 0) {
            if (only == objectiveOwner) {
                idleHolder = null;
                idleTicks = 0;
                return 0;
            }
            idleHolder = only;
            idleTicks = 1;
        } else if (idleHolder == only) {
            idleTicks++;
        } else {
            idleTicks--;
            if (idleTicks <= 0) {
                idleTicks = 0;
                idleHolder = only == objectiveOwner ? null : only;
            }
            return 0;
        }
        if (idleHolder != null && idleTicks >= rules.idleHold) {
            TeamColor winner = idleHolder;
            idleHolder = null;
            idleTicks = 0;
            idleContested = false;
            objectiveOwner = winner;
            int points = award(winner, rules.pointsCapture);
            gain(winner, rules.idleReward, MatchEvent.Gain.IDLE);
            members(winner).forEach(player -> player.addClips(1));
            return points;
        }
        return 0;
    }

    private void tickLastStand() {
        if (!rules.lastStand || options.livesPerPlayer() == 0) {
            return;
        }
        for (TeamState team : teams) {
            if (team.eliminated || team.lastStandUsed || team.lives > 0 || aliveCount(team.color()) != 1) {
                continue;
            }
            for (PlayerState player : members(team.color())) {
                if (player.alive() && player.online) {
                    team.lastStandUsed = true;
                    player.lastStand = rules.lastStandTime;
                    events().add(new MatchEvent.LastStand(player.id()));
                }
            }
        }
    }

    // --- Elenme

    /** Dönmeyen takım çekilmiş sayılır. */
    public boolean withdraw(TeamColor color) {
        TeamState team = team(color);
        if (team == null || team.withdrawn || phase == Phase.LOBBY || phase == Phase.ENDED) {
            return false;
        }
        team.withdrawn = true;
        team.lives = 0;
        if (phase == Phase.BATTLE) {
            for (PlayerState player : members(color)) {
                player.clearFall();
                player.status = PlayerState.Status.DEAD;
            }
            checkElimination();
        }
        return true;
    }

    private void checkElimination() {
        List<TeamState> standing = new ArrayList<>();
        for (TeamState team : teams) {
            if (team.eliminated) {
                continue;
            }
            // Çevrimdışı ama yaşayan oyuncu ayakta sayılır.
            if (aliveCount(team.color()) == 0 && team.lives <= 0) {
                team.eliminated = true;
                for (PlayerState player : members(team.color())) {
                    player.clearFall();
                    player.status = PlayerState.Status.DEAD;
                }
                events().add(new MatchEvent.TeamEliminated(team.color()));
            } else {
                standing.add(team);
            }
        }
        if (standing.isEmpty()) {
            finish(null);
        } else if (standing.size() == 1 && !practice) {
            finish(standing.get(0).color());
        }
    }

    private void finish(TeamColor winningTeam) {
        winner = winningTeam;
        paused = false;
        if (winningTeam != null) {
            team(winningTeam).wins++;
        }
        nextRoundLeft = rules.rounds > 0 && round < rules.rounds ? rules.nextRoundDelay : -1;
        moveTo(Phase.ENDED, 0);
        events().add(new MatchEvent.Finished(winningTeam));
    }

    // --- Çıkma ve dönme

    public void setOnline(UUID id, boolean online) {
        PlayerState player = players.get(id);
        if (player == null) {
            return;
        }
        player.online = online;
        if (!online) {
            player.ready = false;
            dropCarried(id);
        }
        if (phase == Phase.COUNTDOWN && !allReady()) {
            cancelCountdown();
        }
    }

    /** Oyuna dönen oyuncuyu, yakınında rakip varsa kısa süre korur. */
    public void protectReturning(UUID id) {
        PlayerState player = players.get(id);
        if (phase == Phase.BATTLE && player != null && player.alive()) {
            player.protection = Math.max(player.protection, options.returnProtection());
            player.protectionBreaks = false;
        }
    }

    /** Canlanma koruması vurunca biter. Oyuna dönenin koruması bitmez, o yüzden vuramaz. */
    public void strike(UUID attacker) {
        PlayerState player = players.get(attacker);
        if (player != null && player.protectionBreaks) {
            player.protection = 0;
        }
    }

    /**
     * Hasar geçer mi.
     *
     * @param attacker hasarı veren oyuncu; ortamdan geliyorsa null
     */
    public boolean damageAllowed(UUID victim, UUID attacker) {
        PlayerState target = players.get(victim);
        if (target == null || phase != Phase.BATTLE || paused || !target.alive() || target.protection > 0) {
            return false;
        }
        if (attacker == null || attacker.equals(victim)) {
            return true;
        }
        PlayerState source = players.get(attacker);
        // Yere düşen veya esir olan vuramaz; ölmeden önce attığı ok ve TNT etkilidir.
        if (source == null || source.protection > 0 || source.status != PlayerState.Status.ALIVE && source.status != PlayerState.Status.DEAD) {
            return false;
        }
        return (options.friendlyFire() || source.team() != target.team()) && !truceBetween(source.team(), target.team());
    }

    private List<MatchEvent> events() {
        if (events == null) {
            events = new ArrayList<>();
        }
        return events;
    }

    private void moveTo(Phase next, int ticks) {
        Phase previous = phase;
        phase = next;
        timer = ticks;
        events().add(new MatchEvent.PhaseChanged(previous, next));
    }
}
