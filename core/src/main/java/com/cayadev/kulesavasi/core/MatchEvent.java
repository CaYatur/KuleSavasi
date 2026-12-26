package com.cayadev.kulesavasi.core;

import java.util.UUID;

/** Maçın dışarıya bildirdiği olaylar. Oyun tarafı bunlara göre dünyayı ve oyuncuları değiştirir. */
public sealed interface MatchEvent {
    record PhaseChanged(Phase from, Phase to) implements MatchEvent {
    }

    record CountdownSecond(int secondsLeft) implements MatchEvent {
    }

    record CountdownCancelled() implements MatchEvent {
    }

    record PlayerDied(UUID player, UUID killer, TeamColor killerTeam) implements MatchEvent {
    }

    /** @param free hak harcanmadan (künyeyle) canlandıysa true */
    record PlayerRespawned(UUID player, boolean automatic, boolean free, int livesLeft) implements MatchEvent {
    }

    record PlayerDowned(UUID player, UUID downer, TeamColor by, boolean trap) implements MatchEvent {
    }

    /** Kaldırılan veya esirlikten kurtarılan oyuncu yeniden ayakta. */
    record PlayerRescued(UUID player, UUID helper, boolean fromPrison) implements MatchEvent {
    }

    record PlayerCarried(UUID player, UUID carrier) implements MatchEvent {
    }

    /** Taşıyan bırakmak zorunda kaldı; oyuncu yine yerde. */
    record PlayerDropped(UUID player) implements MatchEvent {
    }

    record PlayerImprisoned(UUID player, TeamColor captor) implements MatchEvent {
    }

    record LivesGained(TeamColor team, int amount, Gain why) implements MatchEvent {
    }

    enum Gain {
        KILL, IDLE, BANNER, SHOP
    }

    record LastStand(UUID player) implements MatchEvent {
    }

    record IdleObjective(boolean open) implements MatchEvent {
    }

    record RelicChanged(Relic relic, Relic.State from, UUID by) implements MatchEvent {
    }

    /** Jeneratör bozuldu (false) veya çalışır oldu; kendiliğinden düzeldiyse by null. */
    record GeneratorChanged(TeamColor team, boolean works, UUID by) implements MatchEvent {
    }

    /** Ateşkesin adımları. */
    enum TruceStep {
        STARTED, LONGER, ENDING, OVER
    }

    record TruceChanged(java.util.List<TeamColor> teams, TruceStep step) implements MatchEvent {
    }

    /** Gözetleme noktası el değiştirdi. */
    record WatchTaken(TeamColor team) implements MatchEvent {
    }

    /** Noktayı tutan takım rakipleri kısa süre görür. */
    record WatchReveal(TeamColor team) implements MatchEvent {
    }

    record Paused() implements MatchEvent {
    }

    record Resumed() implements MatchEvent {
    }

    record TeamEliminated(TeamColor team) implements MatchEvent {
    }

    record VoteOpened(Vote vote) implements MatchEvent {
    }

    record VoteClosed(Vote vote, boolean passed) implements MatchEvent {
    }

    /** Kazanan yoksa berabere bitmiştir. */
    record Finished(TeamColor winner) implements MatchEvent {
    }
}
