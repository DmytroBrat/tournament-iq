package com.artisyn.tournamentiq.schedule.domain;

import java.util.List;

public record ValidationReport(boolean valid, List<ValidationViolation> violations) {
    public ValidationReport {
        violations = violations == null
                ? List.of()
                : violations.stream().sorted(ValidationViolation.CANONICAL_ORDER).toList();
        valid = violations.isEmpty();
    }

    public static ValidationReport from(List<ValidationViolation> violations) {
        return new ValidationReport(violations == null || violations.isEmpty(), violations);
    }
}
