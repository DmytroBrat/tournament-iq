package com.artisyn.tournamentiq.schedule.application;

import com.artisyn.tournamentiq.schedule.domain.NormalizedScheduleConfiguration;
import com.artisyn.tournamentiq.schedule.domain.ProposedMatch;
import com.artisyn.tournamentiq.schedule.domain.ValidationReport;

import java.util.List;
import java.util.UUID;

public record SchedulePreview(
        NormalizedScheduleConfiguration configuration,
        List<UUID> registeredTeamIds,
        List<ProposedMatch> matches,
        ValidationReport validation
) {
    public SchedulePreview {
        registeredTeamIds = List.copyOf(registeredTeamIds);
        matches = matches.stream().sorted(ProposedMatch.CANONICAL_ORDER).toList();
    }
}
