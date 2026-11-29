package com.artisyn.tournamentiq.schedule.domain;

public final class ScheduleStateConflictException extends RuntimeException {
    private final StateConflictReason reason;

    public ScheduleStateConflictException(StateConflictReason reason, String message) {
        super(message);
        if (reason == null) throw new IllegalArgumentException("A state conflict reason is required.");
        this.reason = reason;
    }

    public StateConflictReason reason() {
        return reason;
    }
}
