package com.artisyn.tournamentiq.schedule.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ScheduleFailureTest {
    @Test
    void exposesTheApprovedStableOutcomeCodes() {
        assertThat(ScheduleOutcome.values()).extracting(Enum::name).containsExactly(
                "SUCCESS",
                "INVALID_CONFIGURATION",
                "INSUFFICIENT_THEORETICAL_CAPACITY",
                "PROVEN_INFEASIBLE",
                "SEARCH_LIMIT_EXHAUSTED",
                "SCHEDULE_INVALID",
                "SCHEDULE_STATE_CONFLICT",
                "INTERNAL_FAILURE"
        );
    }

    @Test
    void exposesAllViolationCodesInContractOrder() {
        assertThat(ViolationCode.values()).extracting(Enum::name).containsExactly(
                "UNKNOWN_TEAM", "UNKNOWN_FIELD", "SELF_MATCH", "INVALID_INTERVAL", "WRONG_DURATION",
                "OUTSIDE_PLAYING_WINDOW", "DUPLICATE_FIXTURE", "MISSING_FIXTURE", "UNEXPECTED_FIXTURE",
                "TEAM_OVERLAP", "TEAM_REST_VIOLATION", "FIELD_OVERLAP", "FIELD_TURNAROUND_VIOLATION"
        );
    }

    @Test
    void failureDefensivelyCopiesAndCanonicallyOrdersViolations() {
        ValidationViolation rest = violation(ViolationCode.TEAM_REST_VIOLATION, "matches/1");
        ValidationViolation overlap = violation(ViolationCode.TEAM_OVERLAP, "matches/0");
        List<ValidationViolation> mutable = new ArrayList<>(List.of(rest, overlap));

        ScheduleFailureException failure = ScheduleFailureException.of(
                ScheduleOutcome.SCHEDULE_INVALID, "Invalid schedule.", mutable);
        mutable.clear();

        assertThat(failure.violations()).containsExactly(overlap, rest);
        assertThat(failure.violations()).isUnmodifiable();
    }

    private ValidationViolation violation(ViolationCode code, String path) {
        return new ValidationViolation(code, path, "fixture", null, null, null,
                Instant.parse("2026-06-01T09:00:00Z"), Instant.parse("2026-06-01T10:00:00Z"), null);
    }
}
