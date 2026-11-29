package com.artisyn.tournamentiq.schedule.domain;

import java.time.Instant;
import java.util.Comparator;
import java.util.UUID;

public record ProposedMatch(UUID firstTeamId, UUID secondTeamId, UUID fieldId,
                            Instant startsAt, Instant endsAt) {
    public static final Comparator<ProposedMatch> CANONICAL_ORDER = Comparator
            .comparing(ProposedMatch::startsAt, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(ProposedMatch::endsAt, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(ProposedMatch::canonicalFixtureKey)
            .thenComparing(ProposedMatch::fieldId, Comparator.nullsLast(Fixture.UUID_ORDER));

    public ProposedMatch {
        startsAt = ScheduleTime.toDatabasePrecision(startsAt);
        endsAt = ScheduleTime.toDatabasePrecision(endsAt);
    }

    public Fixture fixture() {
        if (firstTeamId == null || secondTeamId == null || firstTeamId.equals(secondTeamId)) return null;
        return new Fixture(firstTeamId, secondTeamId);
    }

    public String canonicalFixtureKey() {
        Fixture validFixture = fixture();
        if (validFixture != null) return "0:" + validFixture.key();
        return "1:" + rawId(firstTeamId) + ":" + rawId(secondTeamId);
    }

    private String rawId(UUID value) {
        return value == null ? "~" : value.toString();
    }
}
