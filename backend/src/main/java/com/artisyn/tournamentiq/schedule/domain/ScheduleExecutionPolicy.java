package com.artisyn.tournamentiq.schedule.domain;

import java.time.Duration;

public record ScheduleExecutionPolicy(
        int maxDateSpanDays,
        int maxDailyWindowMinutes,
        int maxFieldCount,
        long maxCandidateCount,
        long maxCandidateAttempts,
        Duration safetyDeadline
) {
    public static final ScheduleExecutionPolicy CALIBRATED = new ScheduleExecutionPolicy(
            14,
            16 * 60,
            8,
            1_000_000,
            2_000_000,
            Duration.ofSeconds(5)
    );

    public ScheduleExecutionPolicy {
        if (maxDateSpanDays < 1 || maxDailyWindowMinutes < 1 || maxFieldCount < 1
                || maxCandidateCount < 1 || maxCandidateAttempts < 1
                || safetyDeadline == null || safetyDeadline.isZero() || safetyDeadline.isNegative()) {
            throw new IllegalArgumentException("Scheduling execution limits must be positive.");
        }
    }

    public ScheduleExecutionPolicy withMaxCandidateAttempts(long attempts) {
        return new ScheduleExecutionPolicy(maxDateSpanDays, maxDailyWindowMinutes, maxFieldCount,
                maxCandidateCount, attempts, safetyDeadline);
    }

    public ScheduleExecutionPolicy withMaxCandidateCount(long candidates) {
        return new ScheduleExecutionPolicy(maxDateSpanDays, maxDailyWindowMinutes, maxFieldCount,
                candidates, maxCandidateAttempts, safetyDeadline);
    }
}
