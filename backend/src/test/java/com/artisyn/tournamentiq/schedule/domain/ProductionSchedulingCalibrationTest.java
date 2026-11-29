package com.artisyn.tournamentiq.schedule.domain;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class ProductionSchedulingCalibrationTest {
    private static final Duration PASS_THRESHOLD = Duration.ofSeconds(5);

    @Test
    void productionEngineReplaysTheFrozenReferenceCorpus() {
        List<Scenario> corpus = List.of(
                new Scenario("minimum-2", 2, 1, 120, 1, 60, 0,
                        ScheduleOutcome.SUCCESS, 1),
                new Scenario("odd-5", 5, 1, 600, 2, 60, 30,
                        ScheduleOutcome.SUCCESS, 10),
                new Scenario("typical-8", 8, 2, 600, 3, 60, 30,
                        ScheduleOutcome.SUCCESS, 28),
                new Scenario("maximum-12", 12, 2, 960, 4, 60, 30,
                        ScheduleOutcome.SUCCESS, 66),
                new Scenario("adversarial-4", 4, 1, 390, 1, 60, 180,
                        ScheduleOutcome.PROVEN_INFEASIBLE, 8_703)
        );

        for (Scenario scenario : corpus) {
            List<UUID> fields = ids("30000000-0000-4000-8000-", scenario.fields());
            NormalizedScheduleConfiguration configuration = new ScheduleConfiguration(
                    LocalDate.parse("2026-06-01"),
                    LocalDate.parse("2026-06-01").plusDays(scenario.days() - 1L),
                    LocalTime.MIDNIGHT,
                    LocalTime.MIDNIGHT.plusMinutes(scenario.windowMinutes()),
                    "UTC",
                    fields,
                    scenario.durationMinutes(),
                    scenario.restMinutes()
            ).normalize(Set.copyOf(fields), ScheduleExecutionPolicy.CALIBRATED);

            long started = System.nanoTime();
            GenerationResult result = new ConstraintScheduleGenerator(
                    ScheduleExecutionPolicy.CALIBRATED, () -> false)
                    .generate(ids("20000000-0000-4000-8000-", scenario.teams()), configuration);
            Duration elapsed = Duration.ofNanos(System.nanoTime() - started);

            assertThat(result.outcome()).as(scenario.name()).isEqualTo(scenario.expectedOutcome());
            assertThat(result.attempts()).as(scenario.name()).isEqualTo(scenario.expectedAttempts());
            assertThat(elapsed).as(scenario.name()).isLessThan(PASS_THRESHOLD);
        }
    }

    private List<UUID> ids(String prefix, int count) {
        return IntStream.rangeClosed(1, count)
                .mapToObj(value -> UUID.fromString(prefix + "%012d".formatted(value)))
                .toList();
    }

    private record Scenario(String name, int teams, int days, int windowMinutes, int fields,
                            int durationMinutes, int restMinutes,
                            ScheduleOutcome expectedOutcome, long expectedAttempts) {}
}
