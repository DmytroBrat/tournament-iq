package com.artisyn.tournamentiq.schedule.support;

import com.artisyn.tournamentiq.schedule.domain.NormalizedScheduleConfiguration;
import com.artisyn.tournamentiq.schedule.domain.ProposedMatch;
import com.artisyn.tournamentiq.schedule.domain.ScheduleConfiguration;
import com.artisyn.tournamentiq.schedule.domain.ScheduleExecutionPolicy;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

public final class ScheduleContractFixtures {
    public static final UUID TEAM_A = id("20000000-0000-4000-8000-000000000001");
    public static final UUID TEAM_B = id("20000000-0000-4000-8000-000000000002");
    public static final UUID TEAM_C = id("20000000-0000-4000-8000-000000000003");
    public static final UUID TEAM_D = id("20000000-0000-4000-8000-000000000004");
    public static final UUID FOREIGN_TEAM = id("2fffffff-0000-4000-8000-000000000001");
    public static final UUID FIELD_A = id("30000000-0000-4000-8000-000000000001");
    public static final UUID FIELD_B = id("30000000-0000-4000-8000-000000000002");
    public static final UUID FOREIGN_FIELD = id("3fffffff-0000-4000-8000-000000000001");
    public static final Instant DAY_START = Instant.parse("2026-06-01T09:00:00Z");

    private ScheduleContractFixtures() {}

    public static ScheduleExecutionPolicy policy() {
        return new ScheduleExecutionPolicy(14, 16 * 60, 8, 1_000_000, 2_000_000, Duration.ofSeconds(5));
    }

    public static ScheduleConfiguration configuration(List<UUID> fields) {
        return new ScheduleConfiguration(
                LocalDate.parse("2026-06-01"),
                LocalDate.parse("2026-06-01"),
                LocalTime.parse("09:00"),
                LocalTime.parse("18:00"),
                "UTC",
                fields,
                60,
                30
        );
    }

    public static NormalizedScheduleConfiguration normalized(List<UUID> fields) {
        return configuration(fields).normalize(Set.copyOf(fields), policy());
    }

    public static List<UUID> teams(int count) {
        return IntStream.rangeClosed(1, count)
                .mapToObj(value -> id("20000000-0000-4000-8000-%012d".formatted(value)))
                .toList();
    }

    public static ProposedMatch match(UUID home, UUID away, UUID field, int startMinutes) {
        Instant startsAt = DAY_START.plusSeconds(startMinutes * 60L);
        return new ProposedMatch(home, away, field, startsAt, startsAt.plusSeconds(60 * 60L));
    }

    private static UUID id(String value) {
        return UUID.fromString(value);
    }
}
