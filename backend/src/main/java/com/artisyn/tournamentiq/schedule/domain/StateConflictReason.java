package com.artisyn.tournamentiq.schedule.domain;

public enum StateConflictReason {
    MATCH_SCHEDULE_EXISTS,
    TOURNAMENT_STATE_CHANGED,
    LOCK_TIMEOUT,
    DEADLOCK
}
