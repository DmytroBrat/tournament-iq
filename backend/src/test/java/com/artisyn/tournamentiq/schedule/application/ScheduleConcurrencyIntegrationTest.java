package com.artisyn.tournamentiq.schedule.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("demo")
class ScheduleConcurrencyIntegrationTest {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired DataSource dataSource;
    @Autowired JdbcTemplate jdbc;

    @Test
    void generatedSaveTimesOutAtTheCalibratedTournamentLockAndWritesNothing() throws Exception {
        Setup setup = setup();
        byte[] proposal = preview(setup);

        try (Connection gate = dataSource.getConnection()) {
            gate.setAutoCommit(false);
            try (PreparedStatement lock = gate.prepareStatement("select id from tournaments where id = ? for update")) {
                lock.setObject(1, setup.tournamentId());
                lock.executeQuery().close();
            }
            long started = System.nanoTime();
            MvcResult save = postJson(setup.base() + "/schedule", proposal);
            long elapsedMillis = java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);

            assertThat(responseStatus(save)).isEqualTo(409);
            JsonNode problem = json.readTree(save.getResponse().getContentAsByteArray());
            assertThat(problem.path("code").asText()).isEqualTo("SCHEDULE_STATE_CONFLICT");
            assertThat(problem.path("reason").asText()).isEqualTo("LOCK_TIMEOUT");
            assertThat(elapsedMillis).isBetween(1_750L, 3_000L);
            gate.rollback();
        }
        assertThat(scheduleSize(setup.base())).isZero();
    }

    @Test
    void postgresDeadlockAbortsGeneratedSaveWithoutPartialRows() throws Exception {
        Setup setup = setup();
        byte[] proposal = preview(setup);
        jdbc.execute("""
                create function block_schedule_insert() returns trigger language plpgsql as $$
                begin
                    perform pg_advisory_xact_lock(7001);
                    return new;
                end;
                $$
                """);
        try {
            jdbc.execute("""
                    create trigger block_schedule_insert before insert on matches
                    for each row execute function block_schedule_insert()
                    """);
            try (ExecutorService executor = Executors.newSingleThreadExecutor();
                 Connection gate = dataSource.getConnection();
                 Connection observer = dataSource.getConnection()) {
                gate.setAutoCommit(false);
                try (var statement = gate.createStatement()) {
                    statement.execute("set local deadlock_timeout = '5s'");
                    statement.execute("select pg_advisory_xact_lock(7001)");
                }
                var save = CompletableFuture.supplyAsync(
                        () -> unchecked(() -> postJson(setup.base() + "/schedule", proposal)), executor);
                awaitLockWaiters(observer, 1, "wait_event = 'advisory'");
                try (var lock = gate.prepareStatement("select id from tournaments where id = ? for update")) {
                    lock.setObject(1, setup.tournamentId());
                    lock.executeQuery().close();
                }
                gate.rollback();
                assertConflict(save.get(5, java.util.concurrent.TimeUnit.SECONDS), "DEADLOCK");
            }
            assertThat(scheduleSize(setup.base())).isZero();
        } finally {
            jdbc.execute("drop trigger if exists block_schedule_insert on matches");
            jdbc.execute("drop function block_schedule_insert()");
        }
    }

    @Test
    void simultaneousManualMatchesSharingATeamCommitOnlyOnce() throws Exception {
        Setup setup = setup();
        byte[] first = manual(setup);
        var second = (com.fasterxml.jackson.databind.node.ObjectNode) json.readTree(first);
        second.put("homeTeamId", setup.teamIds().get(2));
        second.put("awayTeamId", setup.teamIds().get(0));
        byte[] competing = json.writeValueAsBytes(second);

        List<MvcResult> results = orderedRace(setup,
                () -> postJson(setup.base() + "/matches", first),
                () -> postJson(setup.base() + "/matches", competing));

        assertThat(results).extracting(this::responseStatus).containsExactly(201, 400);
        JsonNode problem = json.readTree(results.getLast().getResponse().getContentAsByteArray());
        assertThat(problem.path("code").asText()).isEqualTo("VALIDATION_FAILED");
        assertThat(problem.path("errors").path(0).path("field").asText()).isEqualTo("startsAt");
        assertThat(scheduleSize(setup.base())).isEqualTo(1);
        assertPersistedMatches(setup, results);
    }

    @Test
    void twoGeneratedSavesProduceOneCompleteWinnerAndOneConflict() throws Exception {
        Setup setup = setup();
        byte[] proposal = preview(setup);

        List<MvcResult> results = race(
                () -> postJson(setup.base() + "/schedule", proposal),
                () -> postJson(setup.base() + "/schedule", proposal)
        );

        assertThat(results).extracting(this::responseStatus).containsExactlyInAnyOrder(201, 409);
        assertConflict(results.stream().filter(result -> responseStatus(result) == 409).findFirst().orElseThrow(),
                "MATCH_SCHEDULE_EXISTS");
        assertThat(scheduleSize(setup.base())).isEqualTo(3);
        assertPersistedMatches(setup, results);
    }

    @Test
    void manualWriterQueuedFirstCommitsAndGeneratedSaveConflicts() throws Exception {
        Setup setup = setup();
        byte[] proposal = preview(setup);
        byte[] manual = manual(setup);

        List<MvcResult> results = orderedRace(setup,
                () -> postJson(setup.base() + "/matches", manual),
                () -> postJson(setup.base() + "/schedule", proposal)
        );

        assertThat(responseStatus(results.get(0))).isEqualTo(201);
        assertThat(responseStatus(results.get(1))).isEqualTo(409);
        assertConflict(results.get(1), "MATCH_SCHEDULE_EXISTS");
        assertThat(scheduleSize(setup.base())).isEqualTo(1);
        assertPersistedMatches(setup, results);
    }

    @Test
    void generatedSaveQueuedFirstThenCompatibleManualWriterAlsoCommits() throws Exception {
        Setup setup = setup();
        byte[] proposal = preview(setup);
        byte[] manual = manual(setup);

        List<MvcResult> results = orderedRace(setup,
                () -> postJson(setup.base() + "/schedule", proposal),
                () -> postJson(setup.base() + "/matches", manual)
        );

        assertThat(results).extracting(this::responseStatus).containsExactly(201, 201);
        assertThat(scheduleSize(setup.base())).isEqualTo(4);
        assertPersistedMatches(setup, results);
    }

    @Test
    void registrationQueuedFirstCommitsAndGeneratedSaveConflicts() throws Exception {
        Setup setup = setup();
        byte[] proposal = preview(setup);
        byte[] registration = json.writeValueAsBytes(Map.of("name", "Delta"));

        List<MvcResult> results = orderedRace(setup,
                () -> postJson(setup.base() + "/teams", registration),
                () -> postJson(setup.base() + "/schedule", proposal));

        assertThat(results).extracting(this::responseStatus).containsExactly(201, 409);
        assertConflict(results.get(1), "TOURNAMENT_STATE_CHANGED");
        assertThat(teamCount(setup.base())).isEqualTo(4);
        assertPersistedRegistration(setup, "teams", results.getFirst());
        assertThat(scheduleSize(setup.base())).isZero();
    }

    @Test
    void generatedSaveQueuedFirstThenCompatibleRegistrationAlsoCommits() throws Exception {
        Setup setup = setup();
        byte[] proposal = preview(setup);
        byte[] registration = json.writeValueAsBytes(Map.of("name", "Delta"));

        List<MvcResult> results = orderedRace(setup,
                () -> postJson(setup.base() + "/schedule", proposal),
                () -> postJson(setup.base() + "/teams", registration));

        assertThat(results).extracting(this::responseStatus).containsExactly(201, 201);
        assertThat(teamCount(setup.base())).isEqualTo(4);
        assertThat(scheduleSize(setup.base())).isEqualTo(3);
        assertPersistedRegistration(setup, "teams", results.getLast());
        assertPersistedMatches(setup, List.of(results.getFirst()));
    }

    @Test
    void fieldRegistrationQueuedFirstThenGeneratedSaveUsesTheSelectedFieldSnapshot() throws Exception {
        Setup setup = setup();
        byte[] proposal = preview(setup);
        byte[] registration = json.writeValueAsBytes(Map.of("name", "Second Pitch"));

        List<MvcResult> results = orderedRace(setup,
                () -> postJson(setup.base() + "/fields", registration),
                () -> postJson(setup.base() + "/schedule", proposal));

        assertThat(results).extracting(this::responseStatus).containsExactly(201, 201);
        assertThat(fieldCount(setup.base())).isEqualTo(2);
        assertThat(scheduleSize(setup.base())).isEqualTo(3);
        assertPersistedRegistration(setup, "fields", results.getFirst());
        assertPersistedMatches(setup, List.of(results.getLast()));
    }

    @Test
    void generatedSaveQueuedFirstThenCompatibleFieldRegistrationAlsoCommits() throws Exception {
        Setup setup = setup();
        byte[] proposal = preview(setup);
        byte[] registration = json.writeValueAsBytes(Map.of("name", "Second Pitch"));

        List<MvcResult> results = orderedRace(setup,
                () -> postJson(setup.base() + "/schedule", proposal),
                () -> postJson(setup.base() + "/fields", registration));

        assertThat(results).extracting(this::responseStatus).containsExactly(201, 201);
        assertThat(fieldCount(setup.base())).isEqualTo(2);
        assertThat(scheduleSize(setup.base())).isEqualTo(3);
        assertPersistedRegistration(setup, "fields", results.getLast());
        assertPersistedMatches(setup, List.of(results.getFirst()));
    }

    private List<MvcResult> race(ThrowingAction first, ThrowingAction second) throws Exception {
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            CompletableFuture<MvcResult> one = CompletableFuture.supplyAsync(() -> unchecked(first), executor);
            CompletableFuture<MvcResult> two = CompletableFuture.supplyAsync(() -> unchecked(second), executor);
            return List.of(one.get(), two.get());
        }
    }

    private List<MvcResult> orderedRace(Setup setup, ThrowingAction first, ThrowingAction second) throws Exception {
        try (Connection gate = dataSource.getConnection();
             Connection observer = dataSource.getConnection();
             ExecutorService executor = Executors.newFixedThreadPool(2)) {
            gate.setAutoCommit(false);
            try (PreparedStatement lock = gate.prepareStatement("select id from tournaments where id = ? for update")) {
                lock.setObject(1, setup.tournamentId());
                lock.executeQuery();
            }

            CompletableFuture<MvcResult> one = CompletableFuture.supplyAsync(() -> unchecked(first), executor);
            awaitLockWaiters(observer, 1, "query ilike '%for%update%'");
            CompletableFuture<MvcResult> two = CompletableFuture.supplyAsync(() -> unchecked(second), executor);
            awaitLockWaiters(observer, 2, "query ilike '%for%update%'");
            gate.commit();
            return List.of(one.get(), two.get());
        }
    }

    private void awaitLockWaiters(Connection observer, int expected, String lockFilter) throws Exception {
        long deadline = System.nanoTime() + java.time.Duration.ofSeconds(5).toNanos();
        while (System.nanoTime() < deadline) {
            try (PreparedStatement query = observer.prepareStatement("""
                    select count(*)
                    from pg_stat_activity
                    where datname = current_database()
                      and wait_event_type = 'Lock'
                      and %s
                    """.formatted(lockFilter))) {
                try (ResultSet rows = query.executeQuery()) {
                    rows.next();
                    if (rows.getInt(1) >= expected) return;
                }
            }
            Thread.sleep(10);
        }
        throw new AssertionError("Expected " + expected + " writer(s) waiting on the tournament lock.");
    }

    private void assertConflict(MvcResult result, String reason) throws Exception {
        assertThat(responseStatus(result)).isEqualTo(409);
        JsonNode problem = json.readTree(result.getResponse().getContentAsByteArray());
        assertThat(problem.path("code").asText()).isEqualTo("SCHEDULE_STATE_CONFLICT");
        assertThat(problem.path("reason").asText()).isEqualTo(reason);
    }

    private MvcResult unchecked(ThrowingAction action) {
        try {
            return action.run();
        } catch (Exception exception) {
            throw new RuntimeException(exception);
        }
    }

    private Setup setup() throws Exception {
        String tournamentId = id(postObject("/api/tournaments", Map.of("name", "Race Cup")));
        String base = "/api/tournaments/" + tournamentId;
        List<String> teams = new ArrayList<>();
        teams.add(id(postObject(base + "/teams", Map.of("name", "Alpha"))));
        teams.add(id(postObject(base + "/teams", Map.of("name", "Bravo"))));
        teams.add(id(postObject(base + "/teams", Map.of("name", "Charlie"))));
        String field = id(postObject(base + "/fields", Map.of("name", "Pitch")));
        return new Setup(UUID.fromString(tournamentId), base, List.copyOf(teams), field);
    }

    private byte[] manual(Setup setup) throws Exception {
        return json.writeValueAsBytes(Map.of(
                "homeTeamId", setup.teamIds().get(0), "awayTeamId", setup.teamIds().get(1),
                "fieldId", setup.fieldId(), "startsAt", "2026-06-02T09:00:00Z",
                "endsAt", "2026-06-02T10:00:00Z"));
    }

    private byte[] preview(Setup setup) throws Exception {
        return postJson(setup.base() + "/schedule/preview", json.writeValueAsBytes(Map.of(
                "startDate", "2026-06-01", "endDate", "2026-06-01", "dailyStart", "09:00",
                "dailyEnd", "18:00", "zoneId", "UTC", "fieldIds", List.of(setup.fieldId()),
                "matchDurationMinutes", 60, "minimumRestMinutes", 30))).getResponse().getContentAsByteArray();
    }

    private JsonNode postObject(String path, Object body) throws Exception {
        MvcResult result = postJson(path, json.writeValueAsBytes(body));
        assertThat(responseStatus(result)).isEqualTo(201);
        return json.readTree(result.getResponse().getContentAsByteArray());
    }

    private MvcResult postJson(String path, byte[] body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();
    }

    private int scheduleSize(String base) throws Exception {
        MvcResult result = mvc.perform(get(base + "/schedule"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andReturn();
        return json.readTree(result.getResponse().getContentAsByteArray()).size();
    }

    private void assertPersistedMatches(Setup setup, List<MvcResult> writers) throws Exception {
        List<JsonNode> committed = new ArrayList<>();
        for (MvcResult writer : writers) {
            if (responseStatus(writer) != 201) continue;
            JsonNode body = json.readTree(writer.getResponse().getContentAsByteArray());
            if (body.isArray()) body.forEach(committed::add);
            else committed.add(body);
        }
        assertThat(readWorkspaceList(setup.base() + "/schedule"))
                .containsExactlyInAnyOrderElementsOf(committed);
        assertThat(committed).allSatisfy(match ->
                assertThat(match.path("field").path("id").asText()).isEqualTo(setup.fieldId()));
    }

    private void assertPersistedRegistration(Setup setup, String collection, MvcResult writer) throws Exception {
        JsonNode registered = json.readTree(writer.getResponse().getContentAsByteArray());
        assertThat(readWorkspaceList(setup.base() + "/" + collection)).contains(registered);
    }

    private List<JsonNode> readWorkspaceList(String path) throws Exception {
        var result = mvc.perform(get(path)).andExpect(status().isOk()).andReturn();
        List<JsonNode> entries = new ArrayList<>();
        json.readTree(result.getResponse().getContentAsByteArray()).forEach(entries::add);
        return entries;
    }

    private int teamCount(String base) throws Exception {
        MvcResult result = mvc.perform(get(base + "/teams")).andExpect(status().isOk()).andReturn();
        return json.readTree(result.getResponse().getContentAsByteArray()).size();
    }

    private int fieldCount(String base) throws Exception {
        MvcResult result = mvc.perform(get(base + "/fields")).andExpect(status().isOk()).andReturn();
        return json.readTree(result.getResponse().getContentAsByteArray()).size();
    }

    private int responseStatus(MvcResult result) {
        return result.getResponse().getStatus();
    }

    private String id(JsonNode node) {
        return node.get("id").asText();
    }

    private record Setup(UUID tournamentId, String base, List<String> teamIds, String fieldId) {}

    @FunctionalInterface
    private interface ThrowingAction {
        MvcResult run() throws Exception;
    }
}
