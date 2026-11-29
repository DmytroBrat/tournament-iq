package com.artisyn.tournamentiq.schedule.domain;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

import static com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.FIELD_A;
import static com.artisyn.tournamentiq.schedule.support.ScheduleContractFixtures.policy;

final class TestConfigurations {
    private TestConfigurations() {}

    static NormalizedScheduleConfiguration impossibleButCapacitySufficient() {
        return new ScheduleConfiguration(
                LocalDate.parse("2026-06-01"), LocalDate.parse("2026-06-01"),
                LocalTime.parse("09:00"), LocalTime.parse("15:30"), "UTC",
                List.of(FIELD_A), 60, 180
        ).normalize(Set.of(FIELD_A), policy());
    }
}
