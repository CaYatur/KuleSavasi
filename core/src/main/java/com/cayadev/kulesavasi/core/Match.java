package com.cayadev.kulesavasi.core;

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
    private int originX;
    private int originZ;
    private boolean arenaReady;
    private boolean wallDown;
    private MatchOptions options;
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

    public Set<String> askedItems() {
        return askedItems;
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
        if (filled.isEmpty() || filled.size() < 2 && !allowSingle) {
            return StartProblem.NOT_ENOUGH_TEAMS;
        }
        practice = filled.size() < 2;
        teams.clear();
        players.clear();
        for (Team team : filled) {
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
        winner = null;
        for (TeamState team : teams) {
            team.eliminated = false;
            team.emptyTicks = 0;
        }
        for (PlayerState player : players.values()) {
            player.status = PlayerState.Status.ALIVE;
            player.ready = false;
            player.protection = 0;
        }
        moveTo(Phase.BUILD, 0);
        return true;
    }

    /** Kurucunun maçı kazanansız bitirmesi. */
    public boolean stop() {
        if (!phase.running()) {
            return false;
        }
        finish(null);
        return true;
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
        clock++;
        tickVotes();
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
                    moveTo(Phase.BATTLE, 0);
                }
            }
            case BATTLE -> tickBattle();
            default -> {
            }
        }
    }

    private void beginOpening() {
        int largest = 0;
        for (TeamState team : teams) {
            largest = Math.max(largest, members(team.color()).size());
        }
        for (TeamState team : teams) {
            team.lives = largest * options.livesPerPlayer();
            team.eliminated = false;
            team.emptyTicks = 0;
        }
        moveTo(Phase.OPENING, options.opening());
    }

    private void tickBattle() {
        for (PlayerState player : players.values()) {
            if (player.online && player.protection > 0) {
                player.protection--;
            }
        }
        for (TeamState team : teams) {
            if (team.eliminated || aliveCount(team.color()) > 0 || team.lives <= 0) {
                team.emptyTicks = 0;
                continue;
            }
            if (++team.emptyTicks >= options.autoRespawn()) {
                for (PlayerState player : members(team.color())) {
                    if (player.online) {
                        revive(team, player, true);
                        break;
                    }
                }
            }
        }
    }

    // --- Savaş

    /**
     * Oyuncunun ölümünü yazar.
     *
     * @param killer     öldüren oyuncu; yoksa null
     * @param killerTeam ölümün yazılacağı takım; bilinmiyorsa null
     */
    public boolean die(UUID victim, UUID killer, TeamColor killerTeam) {
        PlayerState player = players.get(victim);
        if (phase != Phase.BATTLE || player == null || !player.alive()) {
            return false;
        }
        player.status = PlayerState.Status.DEAD;
        player.deaths++;
        player.protection = 0;
        PlayerState by = killer == null ? null : players.get(killer);
        TeamColor credit = by != null ? by.team() : killerTeam;
        if (by != null && by.team() != player.team()) {
            by.kills++;
        }
        events().add(new MatchEvent.PlayerDied(victim, killer, credit == player.team() ? null : credit));
        checkElimination();
        return true;
    }

    public boolean canRespawn(UUID id) {
        PlayerState player = players.get(id);
        return phase == Phase.BATTLE && player != null && !player.alive() && team(player.team()).lives > 0;
    }

    public boolean respawn(UUID id) {
        if (!canRespawn(id)) {
            return false;
        }
        PlayerState player = players.get(id);
        revive(team(player.team()), player, false);
        return true;
    }

    private void revive(TeamState team, PlayerState player, boolean automatic) {
        team.lives--;
        team.emptyTicks = 0;
        player.status = PlayerState.Status.ALIVE;
        player.protection = options.spawnProtection();
        events().add(new MatchEvent.PlayerRespawned(player.id(), automatic, team.lives));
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
        }
    }

    /**
     * Hasar geçer mi.
     *
     * @param attacker hasarı veren oyuncu; ortamdan geliyorsa null
     */
    public boolean damageAllowed(UUID victim, UUID attacker) {
        PlayerState target = players.get(victim);
        if (target == null || phase != Phase.BATTLE || !target.alive() || target.protection > 0) {
            return false;
        }
        if (attacker == null || attacker.equals(victim)) {
            return true;
        }
        PlayerState source = players.get(attacker);
        if (source == null || source.protection > 0) {
            return false;
        }
        return options.friendlyFire() || source.team() != target.team();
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
