package com.artisyn.tournamentiq.schedule.application;

import com.artisyn.tournamentiq.field.persistence.FieldRepository;
import com.artisyn.tournamentiq.match.persistence.MatchRepository;
import com.artisyn.tournamentiq.schedule.domain.ConstraintScheduleGenerator;
import com.artisyn.tournamentiq.schedule.domain.GenerationResult;
import com.artisyn.tournamentiq.schedule.domain.NormalizedScheduleConfiguration;
import com.artisyn.tournamentiq.schedule.domain.ScheduleConfiguration;
import com.artisyn.tournamentiq.schedule.domain.ScheduleExecutionPolicy;
import com.artisyn.tournamentiq.schedule.domain.ScheduleFailureException;
import com.artisyn.tournamentiq.schedule.domain.ScheduleOutcome;
import com.artisyn.tournamentiq.schedule.domain.ScheduleStateConflictException;
import com.artisyn.tournamentiq.schedule.domain.ScheduleValidator;
import com.artisyn.tournamentiq.schedule.domain.StateConflictReason;
import com.artisyn.tournamentiq.schedule.domain.ValidationReport;
import com.artisyn.tournamentiq.schedule.domain.ProposedMatch;
import com.artisyn.tournamentiq.team.persistence.TeamRepository;
import com.artisyn.tournamentiq.tournament.application.TournamentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class SchedulePreviewService {
    private final TournamentService tournaments;
    private final TeamRepository teams;
    private final FieldRepository fields;
    private final MatchRepository matches;
    private final ScheduleExecutionPolicy policy;
    private final Generation generation;
    private final Validation validation;

    @Autowired
    public SchedulePreviewService(TournamentService tournaments,
                                  TeamRepository teams,
                                  FieldRepository fields,
                                  MatchRepository matches) {
        this(tournaments, teams, fields, matches,
                (teamIds, configuration) -> {
                    ScheduleExecutionPolicy calibrated = ScheduleExecutionPolicy.CALIBRATED;
                    long deadline = System.nanoTime() + calibrated.safetyDeadline().toNanos();
                    return new ConstraintScheduleGenerator(
                            calibrated, () -> System.nanoTime() >= deadline).generate(teamIds, configuration);
                },
                new ScheduleValidator()::validate);
    }

    SchedulePreviewService(TournamentService tournaments,
                           TeamRepository teams,
                           FieldRepository fields,
                           MatchRepository matches,
                           Generation generation,
                           Validation validation) {
        this.tournaments = tournaments;
        this.teams = teams;
        this.fields = fields;
        this.matches = matches;
        this.policy = ScheduleExecutionPolicy.CALIBRATED;
        this.generation = generation;
        this.validation = validation;
    }

    public SchedulePreview preview(UUID tournamentId, ScheduleConfiguration request) {
        tournaments.requireExists(tournamentId);
        if (matches.existsByTournamentId(tournamentId)) {
            throw new ScheduleStateConflictException(
                    StateConflictReason.MATCH_SCHEDULE_EXISTS,
                    "A match schedule already exists for this tournament."
            );
        }

        List<UUID> teamIds = teams.findByTournamentIdOrderByNameAscIdAsc(tournamentId).stream()
                .map(com.artisyn.tournamentiq.team.persistence.TeamEntity::getId)
                .sorted(com.artisyn.tournamentiq.schedule.domain.Fixture.UUID_ORDER)
                .toList();
        Set<UUID> fieldIds = fields.findByTournamentIdOrderByNameAscIdAsc(tournamentId).stream()
                .map(com.artisyn.tournamentiq.field.persistence.FieldEntity::getId)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
        NormalizedScheduleConfiguration configuration = request.normalize(fieldIds, policy);

        GenerationResult generated = generation.generate(teamIds, configuration);
        if (generated.outcome() != ScheduleOutcome.SUCCESS) {
            throw ScheduleFailureException.of(generated.outcome(), generationMessage(generated.outcome()));
        }

        ValidationReport validationReport = validation.validate(
                configuration, Set.copyOf(teamIds), fieldIds, generated.matches());
        if (!validationReport.valid()) {
            throw ScheduleFailureException.of(
                    ScheduleOutcome.INTERNAL_FAILURE,
                    "Generated schedule failed independent validation."
            );
        }
        return new SchedulePreview(configuration, teamIds, generated.matches(), validationReport);
    }

    private String generationMessage(ScheduleOutcome outcome) {
        return switch (outcome) {
            case INVALID_CONFIGURATION -> "The scheduling configuration is invalid.";
            case INSUFFICIENT_THEORETICAL_CAPACITY -> "The selected fields and times cannot hold every fixture.";
            case PROVEN_INFEASIBLE -> "No schedule satisfies the configured constraints.";
            case SEARCH_LIMIT_EXHAUSTED -> "The deterministic scheduling work limit was reached.";
            case INTERNAL_FAILURE -> "Schedule generation failed. Try again.";
            default -> "Schedule generation failed.";
        };
    }

    @FunctionalInterface
    interface Generation {
        GenerationResult generate(List<UUID> teamIds, NormalizedScheduleConfiguration configuration);
    }

    @FunctionalInterface
    interface Validation {
        ValidationReport validate(NormalizedScheduleConfiguration configuration,
                                  Set<UUID> teamIds,
                                  Set<UUID> fieldIds,
                                  List<ProposedMatch> matches);
    }
}
