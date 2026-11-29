package com.artisyn.tournamentiq.schedule.domain;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import static com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.teams;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class RoundRobinFixturesTest {
    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12})
    void emitsEveryUnorderedRealTeamPairExactlyOnce(int teamCount) {
        List<Fixture> fixtures = RoundRobinFixtures.generate(teams(teamCount));

        assertThat(fixtures).hasSize(teamCount * (teamCount - 1) / 2);
        assertThat(new HashSet<>(fixtures)).hasSameSizeAs(fixtures);
        assertThat(fixtures).allSatisfy(fixture -> {
            assertThat(fixture.firstTeamId()).isNotEqualTo(fixture.secondTeamId());
            assertThat(teams(teamCount)).contains(fixture.firstTeamId(), fixture.secondTeamId());
        });
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 5, 7, 9, 11})
    void oddTeamCountsNeverExposeTheInternalBye(int teamCount) {
        assertThat(RoundRobinFixtures.generate(teams(teamCount)))
                .allSatisfy(fixture -> {
                    assertThat(fixture.firstTeamId()).isNotNull();
                    assertThat(fixture.secondTeamId()).isNotNull();
                });
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 13})
    void rejectsTeamCountsOutsideTheSupportedRange(int teamCount) {
        assertThatExceptionOfType(ScheduleFailureException.class)
                .isThrownBy(() -> RoundRobinFixtures.generate(teams(teamCount)))
                .satisfies(failure -> assertThat(failure.code()).isEqualTo(ScheduleOutcome.INVALID_CONFIGURATION));
    }

    @org.junit.jupiter.api.Test
    void rejectsDuplicateTeamIdentifiers() {
        UUID team = teams(2).getFirst();
        assertThatExceptionOfType(ScheduleFailureException.class)
                .isThrownBy(() -> RoundRobinFixtures.generate(List.of(team, team)))
                .satisfies(failure -> assertThat(failure.code()).isEqualTo(ScheduleOutcome.INVALID_CONFIGURATION));
    }

    @org.junit.jupiter.api.Test
    void usesCanonicalTeamAndBergerRoundOrderIndependentlyOfInputOrder() {
        List<UUID> canonicalTeams = teams(4);
        List<Fixture> expected = List.of(
                new Fixture(canonicalTeams.get(0), canonicalTeams.get(3)),
                new Fixture(canonicalTeams.get(1), canonicalTeams.get(2)),
                new Fixture(canonicalTeams.get(0), canonicalTeams.get(2)),
                new Fixture(canonicalTeams.get(1), canonicalTeams.get(3)),
                new Fixture(canonicalTeams.get(0), canonicalTeams.get(1)),
                new Fixture(canonicalTeams.get(2), canonicalTeams.get(3))
        );

        assertThat(RoundRobinFixtures.generate(List.of(
                canonicalTeams.get(2), canonicalTeams.get(0), canonicalTeams.get(3), canonicalTeams.get(1))))
                .containsExactlyElementsOf(expected);
    }

    @org.junit.jupiter.api.Test
    void ordersIdentifiersByUnsignedHexadecimalValueAcrossTheHighBit() {
        UUID low = UUID.fromString("7fffffff-ffff-ffff-8000-000000000001");
        UUID high = UUID.fromString("80000000-0000-0000-8000-000000000001");

        assertThat(Fixture.UUID_ORDER.compare(low, high)).isNegative();
        assertThat(new Fixture(high, low)).isEqualTo(new Fixture(low, high));
        assertThat(RoundRobinFixtures.generate(List.of(high, low)))
                .containsExactly(new Fixture(low, high));
    }
}
