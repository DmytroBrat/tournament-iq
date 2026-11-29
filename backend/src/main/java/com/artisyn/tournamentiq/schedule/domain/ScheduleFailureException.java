package com.artisyn.tournamentiq.schedule.domain;

import java.util.List;

public final class ScheduleFailureException extends RuntimeException {
    private final ScheduleOutcome code;
    private final List<ValidationViolation> violations;

    public ScheduleFailureException(ScheduleOutcome code, String message) {
        this(code, message, List.of());
    }

    public ScheduleFailureException(ScheduleOutcome code, String message,
                                    List<ValidationViolation> violations) {
        super(message);
        if (code == null || code == ScheduleOutcome.SUCCESS) {
            throw new IllegalArgumentException("A failure must have a non-success outcome code.");
        }
        this.code = code;
        this.violations = violations == null
                ? List.of()
                : violations.stream().sorted(ValidationViolation.CANONICAL_ORDER).toList();
    }

    public ScheduleOutcome code() {
        return code;
    }

    public List<ValidationViolation> violations() {
        return violations;
    }

    public static ScheduleFailureException of(ScheduleOutcome code, String message) {
        return new ScheduleFailureException(code, message);
    }

    public static ScheduleFailureException of(ScheduleOutcome code, String message,
                                              List<ValidationViolation> violations) {
        return new ScheduleFailureException(code, message, violations);
    }

    static ScheduleFailureException invalidConfiguration(String message) {
        return new ScheduleFailureException(ScheduleOutcome.INVALID_CONFIGURATION, message);
    }
}
