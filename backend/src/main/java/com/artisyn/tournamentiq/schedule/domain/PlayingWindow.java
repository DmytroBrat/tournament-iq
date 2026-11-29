package com.artisyn.tournamentiq.schedule.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;

public record PlayingWindow(LocalDate date, Instant startsAt, Instant endsAt) {
    public PlayingWindow {
        if (date == null || startsAt == null || endsAt == null || !startsAt.isBefore(endsAt)) {
            throw ScheduleFailureException.invalidConfiguration("A playing window must have a positive interval.");
        }
        startsAt = ScheduleTime.toDatabasePrecision(startsAt);
        endsAt = ScheduleTime.toDatabasePrecision(endsAt);
    }

    public Duration duration() {
        return Duration.between(startsAt, endsAt);
    }

    public boolean contains(Instant start, Instant end) {
        return !start.isBefore(startsAt) && !end.isAfter(endsAt);
    }
}
