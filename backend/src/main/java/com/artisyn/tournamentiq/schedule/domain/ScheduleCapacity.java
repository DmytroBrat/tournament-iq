package com.artisyn.tournamentiq.schedule.domain;

import java.time.Duration;

public final class ScheduleCapacity {
    public static final Duration FIELD_TURNAROUND = Duration.ofMinutes(5);

    private ScheduleCapacity() {}

    public static long slots(Duration window, Duration matchDuration) {
        if (window == null || matchDuration == null || window.isNegative() || window.isZero()
                || matchDuration.isNegative() || matchDuration.isZero() || window.compareTo(matchDuration) < 0) {
            return 0;
        }
        long remaining = window.minus(matchDuration).toMinutes();
        long cycle = matchDuration.plus(FIELD_TURNAROUND).toMinutes();
        return 1 + remaining / cycle;
    }

    public static long totalSlots(NormalizedScheduleConfiguration configuration) {
        long perField = configuration.windows().stream()
                .mapToLong(window -> slots(window.duration(), configuration.matchDuration()))
                .sum();
        return Math.multiplyExact(perField, configuration.fieldIds().size());
    }

    public static void requireEnough(NormalizedScheduleConfiguration configuration, int fixtureCount) {
        if (fixtureCount < 0) throw ScheduleFailureException.invalidConfiguration("Fixture count cannot be negative.");
        if (totalSlots(configuration) < fixtureCount) {
            throw new ScheduleFailureException(
                    ScheduleOutcome.INSUFFICIENT_THEORETICAL_CAPACITY,
                    "The selected fields and playing windows cannot hold every fixture."
            );
        }
    }
}
