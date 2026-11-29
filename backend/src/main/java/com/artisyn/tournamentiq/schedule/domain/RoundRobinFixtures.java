package com.artisyn.tournamentiq.schedule.domain;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

public final class RoundRobinFixtures {
    private static final int MIN_TEAMS = 2;
    private static final int MAX_TEAMS = 12;

    private RoundRobinFixtures() {}

    public static List<Fixture> generate(List<UUID> teamIds) {
        if (teamIds == null || teamIds.size() < MIN_TEAMS || teamIds.size() > MAX_TEAMS
                || teamIds.stream().anyMatch(java.util.Objects::isNull)
                || new HashSet<>(teamIds).size() != teamIds.size()) {
            throw ScheduleFailureException.invalidConfiguration("A schedule requires 2 to 12 distinct teams.");
        }

        List<UUID> circle = new ArrayList<>(teamIds.stream().sorted(Fixture.UUID_ORDER).toList());
        if (circle.size() % 2 != 0) circle.add(null);
        int circleSize = circle.size();
        List<Fixture> fixtures = new ArrayList<>(teamIds.size() * (teamIds.size() - 1) / 2);

        for (int round = 0; round < circleSize - 1; round++) {
            for (int pair = 0; pair < circleSize / 2; pair++) {
                UUID first = circle.get(pair);
                UUID second = circle.get(circleSize - 1 - pair);
                if (first != null && second != null) fixtures.add(new Fixture(first, second));
            }
            UUID last = circle.remove(circleSize - 1);
            circle.add(1, last);
        }

        int expected = teamIds.size() * (teamIds.size() - 1) / 2;
        if (fixtures.size() != expected || new HashSet<>(fixtures).size() != expected) {
            throw new IllegalStateException("Round-robin fixture construction violated its invariant.");
        }
        return List.copyOf(fixtures);
    }
}
