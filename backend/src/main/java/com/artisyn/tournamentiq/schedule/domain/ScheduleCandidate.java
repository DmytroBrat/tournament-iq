package com.artisyn.tournamentiq.schedule.domain;

import java.time.Instant;
import java.util.Comparator;
import java.util.UUID;

public record ScheduleCandidate(Instant startsAt, Instant endsAt, UUID fieldId) {
    public static final Comparator<ScheduleCandidate> CANONICAL_ORDER = Comparator
            .comparing(ScheduleCandidate::startsAt)
            .thenComparing(ScheduleCandidate::fieldId, Fixture.UUID_ORDER);

    public ScheduleCandidate {
        startsAt = ScheduleTime.toDatabasePrecision(startsAt);
        endsAt = ScheduleTime.toDatabasePrecision(endsAt);
        if (startsAt == null || endsAt == null || fieldId == null || !startsAt.isBefore(endsAt)) {
            throw ScheduleFailureException.invalidConfiguration("A candidate requires a positive interval and field.");
        }
    }
}
