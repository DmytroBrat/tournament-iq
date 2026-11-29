package com.artisyn.tournamentiq.schedule.domain;

import com.artisyn.tournamentiq.tournament.application.TournamentLockProperties;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.io.ClassPathResource;
import org.testcontainers.containers.PostgreSQLContainer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

class SchedulingCalibrationTest {
    @org.junit.jupiter.api.Test
    void rejectsLockDurationsThatPostgresCannotApplyExactly() {
        for (Duration invalid : List.of(Duration.ZERO, Duration.ofNanos(999_999),
                Duration.ofNanos(1_500_000), Duration.ofMillis(Integer.MAX_VALUE + 1L))) {
            org.assertj.core.api.Assertions.assertThatIllegalArgumentException()
                    .isThrownBy(() -> new TournamentLockProperties(invalid));
        }
    }
    private static final Duration CORPUS_PASS_THRESHOLD = Duration.ofSeconds(5);

    public static void main(String[] args) throws Exception {
        SchedulingCalibrationTest calibration = new SchedulingCalibrationTest();
        calibration.referenceCorpusFitsFrozenPolicy();
        calibration.checkedInLockTimeoutMatchesFrozenPolicy();
        calibration.postgresLockTimeoutMatchesFrozenPolicy();
    }

    @Test
    void referenceCorpusFitsFrozenPolicy() {
        ScheduleExecutionPolicy policy = ScheduleExecutionPolicy.CALIBRATED;
        List<Scenario> corpus = List.of(
                new Scenario("minimum-2", 2, 1, 120, 1, 60, 0, SearchOutcome.FEASIBLE),
                new Scenario("odd-5", 5, 1, 600, 2, 60, 30, SearchOutcome.FEASIBLE),
                new Scenario("typical-8", 8, 2, 600, 3, 60, 30, SearchOutcome.FEASIBLE),
                new Scenario("maximum-12", 12, 2, 960, 4, 60, 30, SearchOutcome.FEASIBLE),
                new Scenario("adversarial-4", 4, 1, 390, 1, 60, 180, SearchOutcome.PROVEN_INFEASIBLE)
        );

        for (Scenario scenario : corpus) {
            SearchResult result = referenceSearch(scenario, policy.maxCandidateAttempts());
            require(result.candidateCount() <= policy.maxCandidateCount(), scenario.name() + " candidate cap");
            require(result.attempts() <= policy.maxCandidateAttempts(), scenario.name() + " attempt budget");
            require(result.elapsed().compareTo(CORPUS_PASS_THRESHOLD) < 0, scenario.name() + " pass threshold");
            require(result.outcome() == scenario.expectedOutcome(), scenario.name() + " expected "
                    + scenario.expectedOutcome() + " but was " + result.outcome());
            System.out.printf("CALIBRATION scenario=%s candidates=%d attempts=%d outcome=%s elapsedMs=%d%n",
                    scenario.name(), result.candidateCount(), result.attempts(), result.outcome(),
                    result.elapsed().toMillis());
        }
    }

    @Test
    void checkedInLockTimeoutMatchesFrozenPolicy() throws Exception {
        MutablePropertySources sources = new MutablePropertySources();
        new YamlPropertySourceLoader()
                .load("application.yml", new ClassPathResource("application.yml"))
                .forEach(sources::addLast);
        TournamentLockProperties properties = new Binder(ConfigurationPropertySources.from(sources))
                .bind("tournament.lock", Bindable.of(TournamentLockProperties.class))
                .orElseThrow(() -> new AssertionError("tournament.lock is not configured"));
        require(TournamentLockProperties.CALIBRATED_WAIT_TIMEOUT.equals(properties.waitTimeout()),
                "checked-in lock timeout must equal calibrated timeout");
    }

    @Test
    void postgresLockTimeoutMatchesFrozenPolicy() throws Exception {
        Duration expected = TournamentLockProperties.CALIBRATED_WAIT_TIMEOUT;
        try (PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine")) {
            postgres.start();
            try (Connection holder = DriverManager.getConnection(
                    postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
                 Connection waiter = DriverManager.getConnection(
                         postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())) {
                try (Statement statement = holder.createStatement()) {
                    statement.execute("create table calibration_lock (id integer primary key)");
                    statement.execute("insert into calibration_lock values (1)");
                }
                holder.setAutoCommit(false);
                try (Statement statement = holder.createStatement()) {
                    statement.executeQuery("select id from calibration_lock where id = 1 for update");
                }
                try (Statement statement = waiter.createStatement()) {
                    statement.execute("set lock_timeout = '" + expected.toMillis() + "ms'");
                    long started = System.nanoTime();
                    try {
                        statement.executeQuery("select id from calibration_lock where id = 1 for update");
                        throw new AssertionError("Expected PostgreSQL lock timeout.");
                    } catch (SQLException failure) {
                        Duration elapsed = Duration.ofNanos(System.nanoTime() - started);
                        require("55P03".equals(failure.getSQLState()), "lock timeout SQL state");
                        require(elapsed.compareTo(expected.minusMillis(250)) >= 0, "lock timeout lower tolerance");
                        require(elapsed.compareTo(expected.plusSeconds(1)) <= 0, "lock timeout upper tolerance");
                        System.out.printf("CALIBRATION lockTimeoutMs=%d observedMs=%d sqlState=%s%n",
                                expected.toMillis(), elapsed.toMillis(), failure.getSQLState());
                    }
                } finally {
                    holder.rollback();
                }
            }
        }
    }

    private SearchResult referenceSearch(Scenario scenario, long maxAttempts) {
        List<Fixture> fixtures = bergerFixtures(scenario.teams());
        List<Candidate> candidates = new ArrayList<>();
        for (int day = 0; day < scenario.days(); day++) {
            for (int minute = 0; minute + scenario.duration() <= scenario.windowMinutes(); minute++) {
                for (int field = 0; field < scenario.fields(); field++) {
                    candidates.add(new Candidate(day * 24 * 60 + minute, field));
                }
            }
        }
        long candidateCount = (long) fixtures.size() * candidates.size();
        State state = new State(fixtures.size(), maxAttempts);
        long started = System.nanoTime();
        SearchOutcome outcome = place(fixtures, candidates, scenario, state);
        return new SearchResult(outcome, candidateCount, state.attempts,
                Duration.ofNanos(System.nanoTime() - started));
    }

    private List<Fixture> bergerFixtures(int teamCount) {
        int circleSize = teamCount % 2 == 0 ? teamCount : teamCount + 1;
        List<Integer> circle = new ArrayList<>(circleSize);
        for (int team = 0; team < teamCount; team++) circle.add(team);
        if (circleSize > teamCount) circle.add(-1);

        List<Fixture> fixtures = new ArrayList<>(teamCount * (teamCount - 1) / 2);
        for (int round = 0; round < circleSize - 1; round++) {
            for (int pair = 0; pair < circleSize / 2; pair++) {
                int first = circle.get(pair);
                int second = circle.get(circleSize - 1 - pair);
                if (first >= 0 && second >= 0) {
                    fixtures.add(new Fixture(Math.min(first, second), Math.max(first, second)));
                }
            }
            Integer last = circle.remove(circleSize - 1);
            circle.add(1, last);
        }
        return fixtures;
    }

    private SearchOutcome place(List<Fixture> fixtures, List<Candidate> candidates, Scenario scenario, State state) {
        int selected = -1;
        List<Candidate> selectedDomain = List.of();
        for (int fixtureIndex = 0; fixtureIndex < fixtures.size(); fixtureIndex++) {
            if (state.assignments[fixtureIndex] != null) continue;
            int currentFixture = fixtureIndex;
            List<Candidate> remaining = candidates.stream()
                    .filter(candidate -> allowed(fixtures.get(currentFixture), candidate, fixtures, scenario, state))
                    .toList();
            if (remaining.isEmpty()) return SearchOutcome.PROVEN_INFEASIBLE;
            if (selected < 0 || remaining.size() < selectedDomain.size()) {
                selected = fixtureIndex;
                selectedDomain = remaining;
            }
        }
        if (selected < 0) return SearchOutcome.FEASIBLE;
        for (Candidate candidate : selectedDomain) {
            if (state.attempts >= state.maxAttempts) return SearchOutcome.SEARCH_LIMIT_EXHAUSTED;
            state.attempts++;
            state.assignments[selected] = candidate;
            SearchOutcome outcome = place(fixtures, candidates, scenario, state);
            if (outcome == SearchOutcome.FEASIBLE) return outcome;
            state.assignments[selected] = null;
            if (outcome == SearchOutcome.SEARCH_LIMIT_EXHAUSTED) return outcome;
        }
        return SearchOutcome.PROVEN_INFEASIBLE;
    }

    private boolean allowed(Fixture fixture, Candidate candidate, List<Fixture> fixtures,
                            Scenario scenario, State state) {
        for (int index = 0; index < state.assignments.length; index++) {
            Candidate assigned = state.assignments[index];
            if (assigned == null) continue;
            Fixture other = fixtures.get(index);
            int separation = Math.abs(candidate.startMinute() - assigned.startMinute());
            boolean sharesTeam = fixture.first() == other.first() || fixture.first() == other.second()
                    || fixture.second() == other.first() || fixture.second() == other.second();
            if (sharesTeam && separation < scenario.duration() + scenario.rest()) return false;
            if (candidate.field() == assigned.field() && separation < scenario.duration() + 5) return false;
        }
        return true;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError("Calibration failed: " + message);
    }

    private record Scenario(String name, int teams, int days, int windowMinutes, int fields,
                            int duration, int rest, SearchOutcome expectedOutcome) {}

    private record Fixture(int first, int second) {}

    private record Candidate(int startMinute, int field) {}

    private record SearchResult(SearchOutcome outcome, long candidateCount, long attempts, Duration elapsed) {}

    private enum SearchOutcome {
        FEASIBLE,
        PROVEN_INFEASIBLE,
        SEARCH_LIMIT_EXHAUSTED
    }

    private static final class State {
        private final Candidate[] assignments;
        private final long maxAttempts;
        private long attempts;

        private State(int fixtureCount, long maxAttempts) {
            this.assignments = new Candidate[fixtureCount];
            this.maxAttempts = maxAttempts;
            Arrays.fill(assignments, null);
        }
    }
}
