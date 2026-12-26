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

    record PlayerRespawned(UUID player, boolean automatic, int livesLeft) implements MatchEvent {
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
