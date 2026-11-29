package com.artisyn.tournamentiq.schedule.domain;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.FIELD_A;
import static com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.FIELD_B;
import static com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.normalized;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class ScheduleCapacityTest {
    @Test
    void calculatesBothBranchesOfTheFieldSlotFormula() {
        assertThat(ScheduleCapacity.slots(Duration.ofMinutes(59), Duration.ofMinutes(60))).isZero();
        assertThat(ScheduleCapacity.slots(Duration.ofMinutes(60), Duration.ofMinutes(60))).isEqualTo(1);
        assertThat(ScheduleCapacity.slots(Duration.ofMinutes(125), Duration.ofMinutes(60))).isEqualTo(2);
    }

    @Test
    void sumsCapacityAcrossSelectedFieldsAndDates() {
        assertThat(ScheduleCapacity.totalSlots(normalized(List.of(FIELD_A, FIELD_B)))).isEqualTo(16);
    }

    @Test
    void insufficientCapacityIsOnlyANecessaryLowerBoundFailure() {
        assertThatExceptionOfType(ScheduleFailureException.class)
                .isThrownBy(() -> ScheduleCapacity.requireEnough(normalized(List.of(FIELD_A)), 9))
                .satisfies(failure -> assertThat(failure.code())
                        .isEqualTo(ScheduleOutcome.INSUFFICIENT_THEORETICAL_CAPACITY));

        ScheduleCapacity.requireEnough(normalized(List.of(FIELD_A)), 8);
    }
}
