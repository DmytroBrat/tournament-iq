package com.artisyn.tournamentiq.schedule.domain;

import java.time.Instant;
import java.util.Comparator;
import java.util.Map;
import java.util.UUID;

public record ValidationViolation(
        ViolationCode code,
        String path,
        String fixtureKey,
        String relatedFixtureKey,
        UUID teamId,
        UUID fieldId,
        Instant startsAt,
        Instant endsAt,
        Map<String, Object> parameters
) {
    private static final Comparator<String> NULLABLE_TEXT = Comparator.nullsLast(Comparator.naturalOrder());
    private static final Comparator<UUID> NULLABLE_UUID = Comparator.nullsLast(Fixture.UUID_ORDER);
    private static final Comparator<Instant> NULLABLE_INSTANT = Comparator.nullsLast(Comparator.naturalOrder());

    public static final Comparator<ValidationViolation> CANONICAL_ORDER = Comparator
            .comparing(ValidationViolation::code)
            .thenComparing(ValidationViolation::fixtureKey, NULLABLE_TEXT)
            .thenComparing(ValidationViolation::relatedFixtureKey, NULLABLE_TEXT)
            .thenComparing(ValidationViolation::teamId, NULLABLE_UUID)
            .thenComparing(ValidationViolation::fieldId, NULLABLE_UUID)
            .thenComparing(ValidationViolation::startsAt, NULLABLE_INSTANT)
            .thenComparing(ValidationViolation::endsAt, NULLABLE_INSTANT)
            .thenComparing(ValidationViolation::path, NULLABLE_TEXT);

    public ValidationViolation {
        if (code == null || path == null || path.isBlank()) {
            throw new IllegalArgumentException("A violation requires a code and path.");
        }
        startsAt = ScheduleTime.toDatabasePrecision(startsAt);
        endsAt = ScheduleTime.toDatabasePrecision(endsAt);
        parameters = parameters == null ? Map.of() : Map.copyOf(parameters);
    }
}
