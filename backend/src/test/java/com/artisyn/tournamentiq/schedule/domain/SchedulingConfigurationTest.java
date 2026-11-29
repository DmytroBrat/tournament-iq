package com.artisyn.tournamentiq.schedule.domain;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import static com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.FIELD_A;
import static com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.FOREIGN_FIELD;
import static com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.configuration;
import static com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.policy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class SchedulingConfigurationTest {
    @Test
    void normalizesFieldOrderAndResolvedWindows() {
        NormalizedScheduleConfiguration normalized = configuration(List.of(FOREIGN_FIELD, FIELD_A))
                .normalize(Set.of(FIELD_A, FOREIGN_FIELD), policy());

        assertThat(normalized.fieldIds()).containsExactly(FIELD_A, FOREIGN_FIELD);
        assertThat(normalized.windows()).hasSize(1);
        assertThat(normalized.windows().getFirst().startsAt()).isBefore(normalized.windows().getFirst().endsAt());
    }

    @Test
    void rejectsAFieldOutsideTheTournament() {
        assertInvalid(() -> configuration(List.of(FOREIGN_FIELD)).normalize(Set.of(FIELD_A), policy()));
    }

    @Test
    void rejectsADaylightSavingGapAtAWindowBoundary() {
        ScheduleConfiguration configuration = new ScheduleConfiguration(
                LocalDate.parse("2026-03-29"), LocalDate.parse("2026-03-29"),
                LocalTime.parse("02:30"), LocalTime.parse("04:30"), "Europe/Berlin",
                List.of(FIELD_A), 60, 0);

        assertInvalid(() -> configuration.normalize(Set.of(FIELD_A), policy()));
    }

    @Test
    void rejectsAnAmbiguousDaylightSavingBoundary() {
        ScheduleConfiguration configuration = new ScheduleConfiguration(
                LocalDate.parse("2026-10-25"), LocalDate.parse("2026-10-25"),
                LocalTime.parse("02:30"), LocalTime.parse("04:30"), "Europe/Berlin",
                List.of(FIELD_A), 60, 0);

        assertInvalid(() -> configuration.normalize(Set.of(FIELD_A), policy()));
    }

    @Test
    void rejectsMissingOrFixedOffsetTimeZones() {
        List<String> invalidZones = java.util.Arrays.asList(null, "", "+02:00");

        assertThat(invalidZones).allSatisfy(zone -> {
            ScheduleConfiguration configuration = new ScheduleConfiguration(
                    LocalDate.parse("2026-06-01"), LocalDate.parse("2026-06-01"),
                    LocalTime.parse("09:00"), LocalTime.parse("18:00"), zone,
                    List.of(FIELD_A), 60, 0);
            assertInvalid(() -> configuration.normalize(Set.of(FIELD_A), policy()));
        });
    }

    @Test
    void rejectsNullFieldEntriesAsInvalidConfiguration() {
        ScheduleConfiguration configuration = new ScheduleConfiguration(
                LocalDate.parse("2026-06-01"), LocalDate.parse("2026-06-01"),
                LocalTime.parse("09:00"), LocalTime.parse("18:00"), "UTC",
                java.util.Arrays.asList(FIELD_A, null), 60, 0);

        assertInvalid(() -> configuration.normalize(Set.of(FIELD_A), policy()));
    }

    @Test
    void rejectsSemanticAndPolicyLimitViolationsBeforeSearch() {
        List<ScheduleConfiguration> invalid = List.of(
                new ScheduleConfiguration(LocalDate.parse("2026-06-02"), LocalDate.parse("2026-06-01"),
                        LocalTime.parse("09:00"), LocalTime.parse("18:00"), "UTC", List.of(FIELD_A), 60, 30),
                new ScheduleConfiguration(LocalDate.parse("2026-06-01"), LocalDate.parse("2026-06-01"),
                        LocalTime.parse("18:00"), LocalTime.parse("09:00"), "UTC", List.of(FIELD_A), 60, 30),
                new ScheduleConfiguration(LocalDate.parse("2026-06-01"), LocalDate.parse("2026-06-01"),
                        LocalTime.parse("09:00"), LocalTime.parse("18:00"), "Not/AZone", List.of(FIELD_A), 60, 30),
                new ScheduleConfiguration(LocalDate.parse("2026-06-01"), LocalDate.parse("2026-06-01"),
                        LocalTime.parse("09:00"), LocalTime.parse("18:00"), "UTC", List.of(), 60, 30),
                new ScheduleConfiguration(LocalDate.parse("2026-06-01"), LocalDate.parse("2026-06-01"),
                        LocalTime.parse("09:00"), LocalTime.parse("18:00"), "UTC", List.of(FIELD_A), 0, 30),
                new ScheduleConfiguration(LocalDate.parse("2026-06-01"), LocalDate.parse("2026-06-01"),
                        LocalTime.parse("09:00"), LocalTime.parse("18:00"), "UTC", List.of(FIELD_A), 60, -1)
        );

        assertThat(invalid).allSatisfy(value -> assertInvalid(() -> value.normalize(Set.of(FIELD_A), policy())));
    }

    @Test
    void rejectsEachDateWindowAndFieldCapIndependentlyBeforeAPlacementAttempt() {
        ScheduleConfiguration tooManyDays = new ScheduleConfiguration(
                LocalDate.parse("2026-06-01"), LocalDate.parse("2026-06-02"),
                LocalTime.parse("09:00"), LocalTime.parse("11:00"), "UTC",
                List.of(FIELD_A), 30, 0);
        assertInvalid(() -> tooManyDays.normalize(Set.of(FIELD_A),
                new ScheduleExecutionPolicy(1, 16 * 60, 8, 1_000_000, 100, Duration.ofSeconds(5))));

        ScheduleConfiguration tooLongWindow = new ScheduleConfiguration(
                LocalDate.parse("2026-06-01"), LocalDate.parse("2026-06-01"),
                LocalTime.parse("09:00"), LocalTime.parse("11:00"), "UTC",
                List.of(FIELD_A), 30, 0);
        assertInvalid(() -> tooLongWindow.normalize(Set.of(FIELD_A),
                new ScheduleExecutionPolicy(14, 60, 8, 1_000_000, 100, Duration.ofSeconds(5))));

        ScheduleConfiguration tooManyFields = new ScheduleConfiguration(
                LocalDate.parse("2026-06-01"), LocalDate.parse("2026-06-01"),
                LocalTime.parse("09:00"), LocalTime.parse("11:00"), "UTC",
                List.of(FIELD_A, FOREIGN_FIELD), 30, 0);
        assertInvalid(() -> tooManyFields.normalize(Set.of(FIELD_A, FOREIGN_FIELD),
                new ScheduleExecutionPolicy(14, 16 * 60, 1, 1_000_000, 100, Duration.ofSeconds(5))));
    }

    @Test
    void createsCanonicalWholeMinuteCandidatesAndAppliesTheAggregateCapBeforeSearch() {
        NormalizedScheduleConfiguration normalized = configuration(List.of(FOREIGN_FIELD, FIELD_A))
                .normalize(Set.of(FIELD_A, FOREIGN_FIELD), policy());

        List<ScheduleCandidate> candidates = ScheduleCandidates.generate(normalized);

        assertThat(candidates).hasSize(962).isSortedAccordingTo(ScheduleCandidate.CANONICAL_ORDER);
        assertThat(candidates.getFirst()).isEqualTo(new ScheduleCandidate(
                Instant.parse("2026-06-01T09:00:00Z"), Instant.parse("2026-06-01T10:00:00Z"), FIELD_A));
        assertThat(candidates.get(1).fieldId()).isEqualTo(FOREIGN_FIELD);
        assertThat(candidates.getLast().startsAt()).isEqualTo(Instant.parse("2026-06-01T17:00:00Z"));
        assertThat(ScheduleCandidates.requireWithinCap(6, candidates, policy())).isEqualTo(5_772);
        assertInvalid(() -> ScheduleCandidates.requireWithinCap(6, candidates,
                policy().withMaxCandidateCount(5_771)));
    }

    @Test
    void normalizesProposalInstantsToPostgresMicrosecondPrecision() {
        ProposedMatch match = new ProposedMatch(
                com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.TEAM_A,
                com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.TEAM_B,
                FIELD_A,
                Instant.parse("2026-06-01T09:00:00.123456789Z"),
                Instant.parse("2026-06-01T10:00:00.987654321Z")
        );

        assertThat(match.startsAt()).isEqualTo(Instant.parse("2026-06-01T09:00:00.123456Z"));
        assertThat(match.endsAt()).isEqualTo(Instant.parse("2026-06-01T10:00:00.987654Z"));
    }

    private void assertInvalid(Runnable action) {
        assertThatExceptionOfType(ScheduleFailureException.class)
                .isThrownBy(action::run)
                .satisfies(failure -> assertThat(failure.code()).isEqualTo(ScheduleOutcome.INVALID_CONFIGURATION));
    }
}
