package com.artisyn.tournamentiq.schedule.domain;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

public final class ScheduleTime {
    private ScheduleTime() {}

    public static Instant toDatabasePrecision(Instant value) {
        return value == null ? null : value.truncatedTo(ChronoUnit.MICROS);
    }
}
