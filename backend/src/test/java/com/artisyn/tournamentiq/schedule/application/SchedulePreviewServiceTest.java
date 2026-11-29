package com.artisyn.tournamentiq.schedule.application;

import com.artisyn.tournamentiq.field.persistence.FieldEntity;
import com.artisyn.tournamentiq.field.persistence.FieldRepository;
import com.artisyn.tournamentiq.match.persistence.MatchRepository;
import com.artisyn.tournamentiq.schedule.domain.GenerationResult;
import com.artisyn.tournamentiq.schedule.domain.ScheduleFailureException;
import com.artisyn.tournamentiq.schedule.domain.ScheduleOutcome;
import com.artisyn.tournamentiq.schedule.domain.ValidationReport;
import com.artisyn.tournamentiq.schedule.domain.ValidationViolation;
import com.artisyn.tournamentiq.schedule.domain.ViolationCode;
import com.artisyn.tournamentiq.team.persistence.TeamEntity;
import com.artisyn.tournamentiq.team.persistence.TeamRepository;
import com.artisyn.tournamentiq.tournament.application.TournamentService;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import static com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.FIELD_A;
import static com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.TEAM_A;
import static com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.TEAM_B;
import static com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.TEAM_C;
import static com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.configuration;
import static com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.match;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SchedulePreviewServiceTest {
    @ParameterizedTest
    @EnumSource(value = ScheduleOutcome.class, names = {
            "PROVEN_INFEASIBLE", "SEARCH_LIMIT_EXHAUSTED", "INTERNAL_FAILURE"
    })
    void propagatesBoundedAndOperationalGenerationOutcomesWithoutWrites(ScheduleOutcome outcome) {
        Harness harness = harness((teamIds, normalized) -> new GenerationResult(outcome, List.of(), 7),
                (normalized, teams, fields, matches) -> ValidationReport.from(List.of()));

        assertThatExceptionOfType(ScheduleFailureException.class)
                .isThrownBy(() -> harness.service().preview(harness.tournamentId(), configuration(List.of(FIELD_A))))
                .satisfies(failure -> assertThat(failure.code()).isEqualTo(outcome));
        verify(harness.matches(), never()).saveAll(org.mockito.ArgumentMatchers.any());
        verify(harness.matches(), never()).flush();
    }

    @Test
    void generatedOutputRejectedByIndependentValidationBecomesInternalFailure() {
        AtomicBoolean validationCalled = new AtomicBoolean();
        Harness harness = harness(
                (teamIds, normalized) -> new GenerationResult(ScheduleOutcome.SUCCESS, List.of(
                        match(TEAM_A, TEAM_B, FIELD_A, 0),
                        match(TEAM_A, TEAM_C, FIELD_A, 90),
                        match(TEAM_B, TEAM_C, FIELD_A, 180)), 3),
                (normalized, teams, fields, matches) -> {
                    validationCalled.set(true);
                    return ValidationReport.from(List.of(new ValidationViolation(
                            ViolationCode.TEAM_OVERLAP, "matches/0", "fixture", null,
                            TEAM_A, null, matches.getFirst().startsAt(), matches.getFirst().endsAt(), Map.of())));
                });

        assertThatExceptionOfType(ScheduleFailureException.class)
                .isThrownBy(() -> harness.service().preview(harness.tournamentId(), configuration(List.of(FIELD_A))))
                .satisfies(failure -> assertThat(failure.code()).isEqualTo(ScheduleOutcome.INTERNAL_FAILURE));
        assertThat(validationCalled).isTrue();
        verify(harness.matches(), never()).saveAll(org.mockito.ArgumentMatchers.any());
        verify(harness.matches(), never()).flush();
    }

    private Harness harness(SchedulePreviewService.Generation generation,
                            SchedulePreviewService.Validation validation) {
        TournamentService tournaments = mock(TournamentService.class);
        TeamRepository teams = mock(TeamRepository.class);
        FieldRepository fields = mock(FieldRepository.class);
        MatchRepository matches = mock(MatchRepository.class);
        java.util.UUID tournamentId = java.util.UUID.randomUUID();

        TeamEntity first = mock(TeamEntity.class);
        TeamEntity second = mock(TeamEntity.class);
        TeamEntity third = mock(TeamEntity.class);
        when(first.getId()).thenReturn(TEAM_A);
        when(second.getId()).thenReturn(TEAM_B);
        when(third.getId()).thenReturn(TEAM_C);
        FieldEntity field = mock(FieldEntity.class);
        when(field.getId()).thenReturn(FIELD_A);
        when(teams.findByTournamentIdOrderByNameAscIdAsc(tournamentId)).thenReturn(List.of(first, second, third));
        when(fields.findByTournamentIdOrderByNameAscIdAsc(tournamentId)).thenReturn(List.of(field));
        when(matches.existsByTournamentId(tournamentId)).thenReturn(false);

        return new Harness(new SchedulePreviewService(
                tournaments, teams, fields, matches, generation, validation), tournamentId, matches);
    }

    private record Harness(SchedulePreviewService service, java.util.UUID tournamentId,
                           MatchRepository matches) {}
}
