package com.artisyn.tournamentiq.schedule.domain;

import java.util.Comparator;
import java.util.UUID;

public record Fixture(UUID firstTeamId, UUID secondTeamId) implements Comparable<Fixture> {
    public static final Comparator<UUID> UUID_ORDER = (first, second) -> {
        int mostSignificant = Long.compareUnsigned(first.getMostSignificantBits(), second.getMostSignificantBits());
        return mostSignificant != 0
                ? mostSignificant
                : Long.compareUnsigned(first.getLeastSignificantBits(), second.getLeastSignificantBits());
    };

    public Fixture {
        if (firstTeamId == null || secondTeamId == null || firstTeamId.equals(secondTeamId)) {
            throw ScheduleFailureException.invalidConfiguration("A fixture requires two distinct teams.");
        }
        if (UUID_ORDER.compare(firstTeamId, secondTeamId) > 0) {
            UUID swap = firstTeamId;
            firstTeamId = secondTeamId;
            secondTeamId = swap;
        }
    }

    public String key() {
        return firstTeamId + ":" + secondTeamId;
    }

    @Override
    public int compareTo(Fixture other) {
        int first = UUID_ORDER.compare(firstTeamId, other.firstTeamId);
        return first != 0 ? first : UUID_ORDER.compare(secondTeamId, other.secondTeamId);
    }
}
