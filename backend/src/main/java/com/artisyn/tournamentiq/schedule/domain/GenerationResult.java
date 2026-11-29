package com.artisyn.tournamentiq.schedule.domain;

import java.util.List;

public record GenerationResult(ScheduleOutcome outcome, List<ProposedMatch> matches, long attempts) {
    public GenerationResult {
        if (outcome == null || attempts < 0) throw new IllegalArgumentException("Invalid generation result.");
        matches = matches == null
                ? List.of()
                : matches.stream().sorted(ProposedMatch.CANONICAL_ORDER).toList();
        if (outcome != ScheduleOutcome.SUCCESS && !matches.isEmpty()) {
            throw new IllegalArgumentException("A failed generation cannot contain proposed matches.");
        }
    }

    static GenerationResult failure(ScheduleOutcome outcome, long attempts) {
        return new GenerationResult(outcome, List.of(), attempts);
    }
}
