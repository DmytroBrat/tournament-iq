package com.artisyn.tournamentiq.schedule.domain;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import static com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.FIELD_A;
import static com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.FIELD_B;
import static com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.normalized;
import static com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.policy;
import static com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.teams;
import static org.assertj.core.api.Assertions.assertThat;

class ConstraintScheduleGeneratorTest {
    @Test
    void replayProducesTheSameCanonicalScheduleAndAttemptCount() throws Exception {
        ConstraintScheduleGenerator generator = new ConstraintScheduleGenerator(policy(), () -> false);

        GenerationResult first = generator.generate(teams(4), normalized(List.of(FIELD_A, FIELD_B)));
        GenerationResult second = generator.generate(teams(4), normalized(List.of(FIELD_A, FIELD_B)));

        assertThat(first.outcome()).isEqualTo(ScheduleOutcome.SUCCESS);
        assertThat(second).isEqualTo(first);
        assertThat(first.matches()).isSortedAccordingTo(ProposedMatch.CANONICAL_ORDER);
        ObjectMapper json = new ObjectMapper().findAndRegisterModules();
        assertThat(json.writeValueAsBytes(second)).containsExactly(json.writeValueAsBytes(first));
    }

    @Test
    void generatedMatchesRespectEveryHardTemporalConstraint() {
        NormalizedScheduleConfiguration configuration = new ScheduleConfiguration(
                LocalDate.parse("2026-06-01"), LocalDate.parse("2026-06-02"),
                LocalTime.parse("09:00"), LocalTime.parse("18:00"), "UTC",
                List.of(FIELD_A, FIELD_B), 60, 30
        ).normalize(Set.of(FIELD_A, FIELD_B), policy());
        GenerationResult result = new ConstraintScheduleGenerator(policy(), () -> false)
                .generate(teams(6), configuration);

        assertThat(result.outcome()).isEqualTo(ScheduleOutcome.SUCCESS);
        assertThat(result.matches()).allSatisfy(match -> {
            assertThat(java.time.Duration.between(match.startsAt(), match.endsAt()))
                    .isEqualTo(configuration.matchDuration());
            assertThat(configuration.windows()).anySatisfy(window ->
                    assertThat(window.contains(match.startsAt(), match.endsAt())).isTrue());
        });
        for (int first = 0; first < result.matches().size(); first++) {
            for (int second = first + 1; second < result.matches().size(); second++) {
                ProposedMatch earlier = result.matches().get(first);
                ProposedMatch later = result.matches().get(second);
                if (sharesTeam(earlier, later)) {
                    assertThat(later.startsAt()).isAfterOrEqualTo(
                            earlier.endsAt().plus(configuration.minimumRest()));
                }
                if (earlier.fieldId().equals(later.fieldId())) {
                    assertThat(later.startsAt()).isAfterOrEqualTo(
                            earlier.endsAt().plus(ScheduleCapacity.FIELD_TURNAROUND));
                }
            }
        }
    }

    @Test
    void completeRootExhaustionIsDifferentFromTheDeterministicWorkLimit() {
        NormalizedScheduleConfiguration impossible = TestConfigurations.impossibleButCapacitySufficient();

        GenerationResult proven = new ConstraintScheduleGenerator(policy().withMaxCandidateAttempts(Long.MAX_VALUE), () -> false)
                .generate(teams(4), impossible);
        GenerationResult limited = new ConstraintScheduleGenerator(policy().withMaxCandidateAttempts(1), () -> false)
                .generate(teams(4), impossible);

        assertThat(proven.outcome()).isEqualTo(ScheduleOutcome.PROVEN_INFEASIBLE);
        assertThat(limited.outcome()).isEqualTo(ScheduleOutcome.SEARCH_LIMIT_EXHAUSTED);
        assertThat(limited.attempts()).isEqualTo(1);
    }

    @Test
    void wallClockSafetySignalIsAlwaysInternalFailure() {
        AtomicBoolean stop = new AtomicBoolean(true);

        GenerationResult result = new ConstraintScheduleGenerator(policy(), stop::get)
                .generate(teams(4), normalized(List.of(FIELD_A)));

        assertThat(result.outcome()).isEqualTo(ScheduleOutcome.INTERNAL_FAILURE);
        assertThat(result.outcome()).isNotIn(ScheduleOutcome.PROVEN_INFEASIBLE, ScheduleOutcome.SEARCH_LIMIT_EXHAUSTED);
    }

    @Test
    void safetyStopDuringDomainScanPreventsCandidateAttempts() {
        var checks = new java.util.concurrent.atomic.AtomicInteger();
        GenerationResult result = new ConstraintScheduleGenerator(policy(), () -> checks.incrementAndGet() >= 3)
                .generate(teams(4), normalized(List.of(FIELD_A, FIELD_B)));

        assertThat(result.outcome()).isEqualTo(ScheduleOutcome.INTERNAL_FAILURE);
        assertThat(result.attempts()).isZero();
    }

    @Test
    void candidateCapFailsBeforeAnySearchAttempt() {
        ScheduleExecutionPolicy capped = policy().withMaxCandidateCount(1);

        GenerationResult result = new ConstraintScheduleGenerator(capped, () -> false)
                .generate(teams(4), normalized(List.of(FIELD_A)));

        assertThat(result.outcome()).isEqualTo(ScheduleOutcome.INVALID_CONFIGURATION);
        assertThat(result.attempts()).isZero();
    }

    private boolean sharesTeam(ProposedMatch first, ProposedMatch second) {
        return first.firstTeamId().equals(second.firstTeamId())
                || first.firstTeamId().equals(second.secondTeamId())
                || first.secondTeamId().equals(second.firstTeamId())
                || first.secondTeamId().equals(second.secondTeamId());
    }
}
