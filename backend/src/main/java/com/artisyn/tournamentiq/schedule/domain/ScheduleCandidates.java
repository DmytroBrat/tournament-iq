package com.artisyn.tournamentiq.schedule.domain;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class ScheduleCandidates {
    private ScheduleCandidates() {}

    public static List<ScheduleCandidate> generate(NormalizedScheduleConfiguration configuration) {
        List<ScheduleCandidate> candidates = new ArrayList<>();
        for (PlayingWindow window : configuration.windows()) {
            for (Instant startsAt = window.startsAt();
                 !startsAt.plus(configuration.matchDuration()).isAfter(window.endsAt());
                 startsAt = startsAt.plus(1, ChronoUnit.MINUTES)) {
                Instant endsAt = startsAt.plus(configuration.matchDuration());
                for (UUID fieldId : configuration.fieldIds()) {
                    candidates.add(new ScheduleCandidate(startsAt, endsAt, fieldId));
                }
            }
        }
        candidates.sort(ScheduleCandidate.CANONICAL_ORDER);
        return List.copyOf(candidates);
    }

    public static long requireWithinCap(int fixtureCount, List<ScheduleCandidate> candidates,
                                        ScheduleExecutionPolicy policy) {
        if (fixtureCount < 0 || candidates == null || policy == null) {
            throw ScheduleFailureException.invalidConfiguration("Candidate-domain inputs are invalid.");
        }
        try {
            long aggregateCount = Math.multiplyExact((long) fixtureCount, candidates.size());
            if (aggregateCount > policy.maxCandidateCount()) {
                throw ScheduleFailureException.invalidConfiguration(
                        "The aggregate fixture candidate count exceeds the configured limit."
                );
            }
            return aggregateCount;
        } catch (ArithmeticException failure) {
            throw ScheduleFailureException.invalidConfiguration(
                    "The aggregate fixture candidate count exceeds the configured limit."
            );
        }
    }
}
