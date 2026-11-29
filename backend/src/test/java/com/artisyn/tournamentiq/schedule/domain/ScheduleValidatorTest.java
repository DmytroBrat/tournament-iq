package com.artisyn.tournamentiq.schedule.domain;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

import static com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.DAY_START;
import static com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.FIELD_A;
import static com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.FIELD_B;
import static com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.FOREIGN_FIELD;
import static com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.FOREIGN_TEAM;
import static com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.TEAM_A;
import static com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.TEAM_B;
import static com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.TEAM_C;
import static com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.TEAM_D;
import static com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.match;
import static com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.normalized;
import static org.assertj.core.api.Assertions.assertThat;

class ScheduleValidatorTest {
    private final ScheduleValidator validator = new ScheduleValidator();
    private final NormalizedScheduleConfiguration configuration = normalized(List.of(FIELD_A, FIELD_B));
    private final Set<UUID> teams = Set.of(TEAM_A, TEAM_B, TEAM_C);
    private final Set<UUID> fields = Set.of(FIELD_A, FIELD_B);

    @Test
    void acceptsACompleteValidSchedule() {
        assertThat(validate(validSchedule()).valid()).isTrue();
    }

    @ParameterizedTest(name = "detects {0}")
    @MethodSource("mutations")
    void detectsEveryStableViolationCode(Mutation mutation) {
        ValidationReport report = validate(mutation.apply(validSchedule()));

        assertThat(report.violations()).extracting(ValidationViolation::code).contains(mutation.code());
    }

    @Test
    void reportIsIndependentOfProposalInsertionOrder() throws Exception {
        List<ProposedMatch> invalid = List.of(
                match(TEAM_B, TEAM_C, FIELD_A, 75),
                match(TEAM_A, TEAM_B, FIELD_A, 0),
                match(TEAM_A, TEAM_C, FIELD_A, 150)
        );
        ValidationReport expected = validate(invalid);
        ObjectMapper json = new ObjectMapper().findAndRegisterModules();

        for (int seed = 0; seed < 20; seed++) {
            List<ProposedMatch> permutation = new ArrayList<>(invalid);
            Collections.shuffle(permutation, new java.util.Random(seed));
            ValidationReport actual = validate(permutation);
            assertThat(actual).isEqualTo(expected);
            assertThat(json.writeValueAsBytes(actual)).containsExactly(json.writeValueAsBytes(expected));
        }
        assertThat(expected.violations().stream().filter(v -> v.code() == ViolationCode.TEAM_REST_VIOLATION))
                .hasSizeGreaterThanOrEqualTo(2);
        assertThat(expected.violations()).isSortedAccordingTo(ValidationViolation.CANONICAL_ORDER);
    }

    @Test
    void fieldPredecessorAndSuccessorChecksIgnoreInsertionOrder() {
        Set<UUID> fourTeams = Set.of(TEAM_A, TEAM_B, TEAM_C, TEAM_D);
        List<ProposedMatch> chronological = List.of(
                match(TEAM_A, TEAM_B, FIELD_A, 0),
                match(TEAM_C, TEAM_D, FIELD_A, 30),
                match(TEAM_A, TEAM_C, FIELD_A, 90)
        );
        List<ProposedMatch> outOfOrder = List.of(chronological.get(2), chronological.get(0), chronological.get(1));

        ValidationReport expected = validator.validate(configuration, fourTeams, fields, chronological);
        ValidationReport actual = validator.validate(configuration, fourTeams, fields, outOfOrder);

        assertThat(actual).isEqualTo(expected);
        assertThat(actual.violations()).extracting(ValidationViolation::code)
                .contains(ViolationCode.FIELD_OVERLAP, ViolationCode.FIELD_TURNAROUND_VIOLATION);
        assertThat(actual.violations().stream()
                .filter(violation -> violation.code() == ViolationCode.FIELD_OVERLAP
                        || violation.code() == ViolationCode.FIELD_TURNAROUND_VIOLATION))
                .allSatisfy(violation -> {
                    assertThat(violation.fieldId()).isEqualTo(FIELD_A);
                    assertThat(violation.fixtureKey()).isNotBlank();
                    assertThat(violation.relatedFixtureKey()).isNotBlank();
                    assertThat(violation.startsAt()).isNotNull();
                    assertThat(violation.endsAt()).isNotNull();
                });
    }

    @Test
    void structuredReferencesPathsAndTotalOrderAreStable() {
        ValidationReport report = validate(List.of(
                match(TEAM_A, TEAM_C, FIELD_A, 75),
                match(TEAM_A, TEAM_B, FIELD_A, 0),
                match(TEAM_B, TEAM_C, FIELD_A, 150)
        ));

        assertThat(report.violations()).extracting(ValidationViolation::code).containsExactly(
                ViolationCode.TEAM_REST_VIOLATION,
                ViolationCode.TEAM_REST_VIOLATION);
        assertThat(report.violations()).extracting(ValidationViolation::teamId).containsExactly(TEAM_A, TEAM_C);
        assertThat(report.violations()).allSatisfy(violation -> {
            assertThat(violation.path()).startsWith("matches/");
            assertThat(violation.code()).isNotNull();
            assertThat(violation.fixtureKey()).isNotBlank();
            assertThat(violation.relatedFixtureKey()).isNotBlank();
            assertThat(violation.startsAt()).isNotNull();
            assertThat(violation.endsAt()).isNotNull();
        });
    }

    @Test
    void malformedFixtureTiesStillProducePermutationIndependentPaths() throws Exception {
        List<ProposedMatch> malformed = List.of(
                match(TEAM_B, TEAM_B, FIELD_A, 0),
                match(TEAM_A, TEAM_A, FIELD_A, 0),
                new ProposedMatch(null, TEAM_C, FIELD_A, DAY_START, DAY_START.plusSeconds(60 * 60))
        );
        ValidationReport expected = validate(malformed);
        ObjectMapper json = new ObjectMapper().findAndRegisterModules();

        for (int seed = 0; seed < 20; seed++) {
            List<ProposedMatch> permutation = new ArrayList<>(malformed);
            Collections.shuffle(permutation, new java.util.Random(seed));
            assertThat(json.writeValueAsBytes(validate(permutation)))
                    .containsExactly(json.writeValueAsBytes(expected));
        }
    }

    @Test
    void invalidIntervalAlsoReportsWrongDurationIndependently() {
        ValidationReport report = validate(replace(validSchedule(), 0,
                new ProposedMatch(TEAM_A, TEAM_B, FIELD_A, DAY_START, DAY_START)));

        assertThat(report.violations()).extracting(ValidationViolation::code)
                .contains(ViolationCode.INVALID_INTERVAL, ViolationCode.WRONG_DURATION);
    }

    @Test
    void fixtureMutationsProduceTheExactIndependentMultisetViolations() {
        ValidationReport duplicate = validate(List.of(
                validSchedule().get(0), validSchedule().get(0), validSchedule().get(2)));
        assertThat(fixtureViolations(duplicate)).containsExactly(
                ViolationCode.DUPLICATE_FIXTURE, ViolationCode.MISSING_FIXTURE);

        ValidationReport missing = validate(validSchedule().subList(0, 2));
        assertThat(fixtureViolations(missing)).containsExactly(ViolationCode.MISSING_FIXTURE);

        ValidationReport unexpected = validate(replace(validSchedule(), 0,
                match(TEAM_A, FOREIGN_TEAM, FIELD_A, 0)));
        assertThat(fixtureViolations(unexpected)).containsExactly(
                ViolationCode.MISSING_FIXTURE, ViolationCode.UNEXPECTED_FIXTURE);
    }

    @Test
    void overlapChecksAllPairsWhileRestAndTurnaroundCheckAdjacentPairs() {
        List<ProposedMatch> longInterval = List.of(
                new ProposedMatch(TEAM_A, TEAM_B, FIELD_A, DAY_START, DAY_START.plusSeconds(180 * 60L)),
                match(TEAM_A, TEAM_C, FIELD_A, 30),
                match(TEAM_A, TEAM_D, FIELD_A, 120)
        );
        ValidationReport report = validator.validate(
                configuration, Set.of(TEAM_A, TEAM_B, TEAM_C, TEAM_D), fields, longInterval);

        assertThat(report.violations().stream().filter(v -> v.code() == ViolationCode.TEAM_OVERLAP))
                .hasSize(2)
                .allSatisfy(violation -> assertThat(violation.teamId()).isEqualTo(TEAM_A));
        assertThat(report.violations().stream().filter(v -> v.code() == ViolationCode.TEAM_REST_VIOLATION))
                .hasSize(1);
        assertThat(report.violations().stream().filter(v -> v.code() == ViolationCode.FIELD_OVERLAP))
                .hasSize(2);
        assertThat(report.violations().stream()
                .filter(v -> v.code() == ViolationCode.FIELD_TURNAROUND_VIOLATION))
                .hasSize(1);
    }

    @Test
    void validatesACompleteMaximumTeamProposal() {
        List<UUID> maximumTeams = com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.teams(12);
        List<UUID> maximumFields = List.of(
                FIELD_A,
                FIELD_B,
                UUID.fromString("30000000-0000-4000-8000-000000000003"),
                UUID.fromString("30000000-0000-4000-8000-000000000004")
        );
        NormalizedScheduleConfiguration maximumConfiguration = new ScheduleConfiguration(
                LocalDate.parse("2026-06-01"), LocalDate.parse("2026-06-02"),
                LocalTime.MIDNIGHT, LocalTime.parse("16:00"), "UTC",
                maximumFields, 60, 30
        ).normalize(Set.copyOf(maximumFields), ScheduleExecutionPolicy.CALIBRATED);
        GenerationResult generated = new ConstraintScheduleGenerator(
                ScheduleExecutionPolicy.CALIBRATED, () -> false)
                .generate(maximumTeams, maximumConfiguration);

        ValidationReport report = validator.validate(
                maximumConfiguration, Set.copyOf(maximumTeams), Set.copyOf(maximumFields), generated.matches());

        assertThat(generated.outcome()).isEqualTo(ScheduleOutcome.SUCCESS);
        assertThat(generated.matches()).hasSize(66);
        assertThat(report.valid()).isTrue();
    }

    private ValidationReport validate(List<ProposedMatch> proposal) {
        return validator.validate(configuration, teams, fields, proposal);
    }

    private List<ViolationCode> fixtureViolations(ValidationReport report) {
        return report.violations().stream()
                .map(ValidationViolation::code)
                .filter(code -> code == ViolationCode.DUPLICATE_FIXTURE
                        || code == ViolationCode.MISSING_FIXTURE
                        || code == ViolationCode.UNEXPECTED_FIXTURE)
                .toList();
    }

    private List<ProposedMatch> validSchedule() {
        return List.of(
                match(TEAM_A, TEAM_B, FIELD_A, 0),
                match(TEAM_A, TEAM_C, FIELD_B, 90),
                match(TEAM_B, TEAM_C, FIELD_A, 180)
        );
    }

    static Stream<Mutation> mutations() {
        return Stream.of(
                new Mutation(ViolationCode.UNKNOWN_TEAM, matches -> replace(matches, 0,
                        match(FOREIGN_TEAM, TEAM_B, FIELD_A, 0))),
                new Mutation(ViolationCode.UNKNOWN_FIELD, matches -> replace(matches, 0,
                        match(TEAM_A, TEAM_B, FOREIGN_FIELD, 0))),
                new Mutation(ViolationCode.SELF_MATCH, matches -> replace(matches, 0,
                        match(TEAM_A, TEAM_A, FIELD_A, 0))),
                new Mutation(ViolationCode.INVALID_INTERVAL, matches -> replace(matches, 0,
                        new ProposedMatch(TEAM_A, TEAM_B, FIELD_A, DAY_START, DAY_START))),
                new Mutation(ViolationCode.WRONG_DURATION, matches -> replace(matches, 0,
                        new ProposedMatch(TEAM_A, TEAM_B, FIELD_A, DAY_START, DAY_START.plusSeconds(30 * 60)))),
                new Mutation(ViolationCode.OUTSIDE_PLAYING_WINDOW, matches -> replace(matches, 0,
                        new ProposedMatch(TEAM_A, TEAM_B, FIELD_A, DAY_START.minusSeconds(60), DAY_START.plusSeconds(3599)))),
                new Mutation(ViolationCode.DUPLICATE_FIXTURE, matches -> List.of(matches.get(0), matches.get(0), matches.get(2))),
                new Mutation(ViolationCode.MISSING_FIXTURE, matches -> matches.subList(0, 2)),
                new Mutation(ViolationCode.UNEXPECTED_FIXTURE, matches -> replace(matches, 0,
                        match(TEAM_A, FOREIGN_TEAM, FIELD_A, 0))),
                new Mutation(ViolationCode.TEAM_OVERLAP, matches -> replace(matches, 1,
                        match(TEAM_A, TEAM_C, FIELD_B, 30))),
                new Mutation(ViolationCode.TEAM_REST_VIOLATION, matches -> replace(matches, 1,
                        match(TEAM_A, TEAM_C, FIELD_B, 75))),
                new Mutation(ViolationCode.FIELD_OVERLAP, matches -> replace(matches, 1,
                        match(TEAM_A, TEAM_C, FIELD_A, 30))),
                new Mutation(ViolationCode.FIELD_TURNAROUND_VIOLATION, matches -> replace(matches, 1,
                        match(TEAM_A, TEAM_C, FIELD_A, 62)))
        );
    }

    private static List<ProposedMatch> replace(List<ProposedMatch> matches, int index, ProposedMatch replacement) {
        List<ProposedMatch> copy = new ArrayList<>(matches);
        copy.set(index, replacement);
        return List.copyOf(copy);
    }

    record Mutation(ViolationCode code, UnaryOperator<List<ProposedMatch>> operation) {
        List<ProposedMatch> apply(List<ProposedMatch> matches) {
            return operation.apply(matches);
        }

        @Override
        public String toString() {
            return code.name();
        }
    }
}
