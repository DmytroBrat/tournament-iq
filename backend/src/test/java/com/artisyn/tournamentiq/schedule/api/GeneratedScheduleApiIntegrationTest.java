package com.artisyn.tournamentiq.schedule.api;

import com.artisyn.tournamentiq.match.persistence.MatchRepository;
import com.artisyn.tournamentiq.schedule.domain.ProposedMatch;
import com.artisyn.tournamentiq.schedule.domain.ScheduleConfiguration;
import com.artisyn.tournamentiq.schedule.domain.ScheduleExecutionPolicy;
import com.artisyn.tournamentiq.schedule.domain.ScheduleValidator;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.Set;
import java.util.UUID;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("demo")
class GeneratedScheduleApiIntegrationTest {
    private static final String TOURNAMENTS = "/api/tournaments";
    private static final String EXISTING_SCHEDULE = TOURNAMENTS + "/10000000-0000-4000-8000-000000000001";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @MockitoSpyBean MatchRepository matchRepository;

    @Test
    void previewIsCompleteCanonicalAndReadOnly() throws Exception {
        TournamentSetup setup = emptyTournament();

        MvcResult result = submit(setup.path() + "/schedule/preview", configuration(setup.fieldId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.registeredTeamIds.length()").value(3))
                .andExpect(jsonPath("$.matches.length()").value(3))
                .andExpect(jsonPath("$.matches[0].id").doesNotExist())
                .andExpect(jsonPath("$.validation.valid").value(true))
                .andReturn();

        assertCanonicalProposal(json.readTree(result.getResponse().getContentAsByteArray()).get("matches"));
        mvc.perform(get(setup.path() + "/schedule"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void previewRejectsAnExistingMatchBeforeGeneration() throws Exception {
        submit(EXISTING_SCHEDULE + "/schedule/preview", configuration("30000000-0000-4000-8000-000000000001"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("SCHEDULE_STATE_CONFLICT"))
                .andExpect(jsonPath("$.reason").value("MATCH_SCHEDULE_EXISTS"));
    }

    @Test
    void savePersistsTheCompletePreviewAtomically() throws Exception {
        TournamentSetup setup = emptyTournament();
        byte[] preview = submit(setup.path() + "/schedule/preview", configuration(setup.fieldId()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();

        mvc.perform(post(setup.path() + "/schedule").contentType(MediaType.APPLICATION_JSON).content(preview))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].id").isNotEmpty());
        mvc.perform(get(setup.path() + "/schedule"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    void reportsInsufficientTheoreticalCapacityWithoutWritingMatches() throws Exception {
        TournamentSetup setup = emptyTournament();
        Map<String, Object> request = configuration(setup.fieldId());
        request.put("dailyEnd", "10:00");

        submit(setup.path() + "/schedule/preview", request)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_THEORETICAL_CAPACITY"));
        mvc.perform(get(setup.path() + "/schedule"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void rejectsAlteredAndStaleSaveProposalsWithoutPartialRows() throws Exception {
        TournamentSetup alteredSetup = emptyTournament();
        JsonNode altered = preview(alteredSetup);
        ((com.fasterxml.jackson.databind.node.ObjectNode) altered.get("matches").get(0))
                .put("awayTeamId", altered.get("matches").get(0).get("homeTeamId").asText());

        mvc.perform(post(alteredSetup.path() + "/schedule")
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(altered)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SCHEDULE_INVALID"));
        assertScheduleSize(alteredSetup.path(), 0);

        TournamentSetup staleTeamSetup = emptyTournament();
        JsonNode staleTeamPreview = preview(staleTeamSetup);
        register(staleTeamSetup.path() + "/teams", "Late registration");
        mvc.perform(post(staleTeamSetup.path() + "/schedule")
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(staleTeamPreview)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SCHEDULE_STATE_CONFLICT"))
                .andExpect(jsonPath("$.reason").value("TOURNAMENT_STATE_CHANGED"));
        assertScheduleSize(staleTeamSetup.path(), 0);

        TournamentSetup staleFieldSetup = emptyTournament();
        JsonNode staleFieldPreview = preview(staleFieldSetup);
        ((com.fasterxml.jackson.databind.node.ArrayNode) staleFieldPreview.get("configuration").get("fieldIds"))
                .set(0, json.getNodeFactory().textNode("3fffffff-0000-4000-8000-000000000001"));
        mvc.perform(post(staleFieldSetup.path() + "/schedule")
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(staleFieldPreview)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.reason").value("TOURNAMENT_STATE_CHANGED"));
        assertScheduleSize(staleFieldSetup.path(), 0);
    }

    @Test
    void saveRejectsAMatchCreatedAfterPreview() throws Exception {
        TournamentSetup setup = emptyTournament();
        JsonNode preview = preview(setup);
        submit(setup.path() + "/matches", Map.of(
                "homeTeamId", setup.teamIds().get(0),
                "awayTeamId", setup.teamIds().get(1),
                "fieldId", setup.fieldId(),
                "startsAt", "2026-06-02T09:00:00Z",
                "endsAt", "2026-06-02T10:00:00Z"))
                .andExpect(status().isCreated());

        mvc.perform(post(setup.path() + "/schedule")
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(preview)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SCHEDULE_STATE_CONFLICT"))
                .andExpect(jsonPath("$.reason").value("MATCH_SCHEDULE_EXISTS"));
        assertScheduleSize(setup.path(), 1);
    }

    @Test
    void normalizesSubMicrosecondProposalAndValidatesTheReloadedRows() throws Exception {
        TournamentSetup setup = emptyTournament();
        JsonNode proposal = preview(setup);
        List<Instant> expectedStarts = new ArrayList<>();
        for (JsonNode match : proposal.path("matches")) {
            var mutable = (com.fasterxml.jackson.databind.node.ObjectNode) match;
            for (String endpoint : List.of("startsAt", "endsAt")) {
                Instant shifted = Instant.parse(match.path(endpoint).asText()).plusNanos(123_456_789);
                mutable.put(endpoint, shifted.toString());
                if (endpoint.equals("startsAt")) expectedStarts.add(shifted.truncatedTo(ChronoUnit.MICROS));
            }
        }
        mvc.perform(post(setup.path() + "/schedule").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(proposal)))
                .andExpect(status().isCreated());
        byte[] payload = mvc.perform(get(setup.path() + "/schedule")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        List<ProposedMatch> reloaded = new ArrayList<>();
        for (JsonNode match : json.readTree(payload)) {
            Instant start = Instant.parse(match.path("startsAt").asText());
            Instant end = Instant.parse(match.path("endsAt").asText());
            assertThat(start.getNano()).isEqualTo(123_456_000);
            assertThat(end.getNano()).isEqualTo(123_456_000);
            reloaded.add(new ProposedMatch(UUID.fromString(match.path("homeTeam").path("id").asText()),
                    UUID.fromString(match.path("awayTeam").path("id").asText()),
                    UUID.fromString(match.path("field").path("id").asText()), start, end));
        }
        assertThat(reloaded).extracting(ProposedMatch::startsAt).containsExactlyElementsOf(expectedStarts);
        UUID field = UUID.fromString(setup.fieldId());
        LocalDate day = LocalDate.parse("2026-06-01");
        var normalized = new ScheduleConfiguration(day, day, LocalTime.of(9, 0), LocalTime.of(18, 0),
                "UTC", List.of(field), 60, 30).normalize(Set.of(field), ScheduleExecutionPolicy.CALIBRATED);
        var validation = new ScheduleValidator().validate(normalized,
                Set.copyOf(setup.teamIds().stream().map(UUID::fromString).toList()), Set.of(field), reloaded);
        assertThat(validation.valid()).isTrue();
    }

    @Test
    void savesAllSixtySixMatchesForTwelveTeams() throws Exception {
        TournamentSetup setup = emptyTournament();
        for (int team = 4; team <= 12; team++) register(setup.path() + "/teams", "Team " + team);
        var request = configuration(setup.fieldId());
        request.put("fieldIds", List.of(setup.fieldId(), register(setup.path() + "/fields", "Pitch 2"),
                register(setup.path() + "/fields", "Pitch 3"), register(setup.path() + "/fields", "Pitch 4")));
        request.put("endDate", "2026-06-02");
        request.put("dailyStart", "00:00");
        request.put("dailyEnd", "16:00");
        byte[] proposal = submit(setup.path() + "/schedule/preview", request)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matches.length()").value(66))
                .andReturn().getResponse().getContentAsByteArray();

        mvc.perform(post(setup.path() + "/schedule").contentType(MediaType.APPLICATION_JSON).content(proposal))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(66));
        assertScheduleSize(setup.path(), 66);
    }

    @Test
    void deferredDatabaseFailureRollsBackAtCommit() throws Exception {
        TournamentSetup setup = emptyTournament();
        JsonNode proposal = preview(setup);
        jdbc.execute("""
                create function reject_schedule_commit() returns trigger language plpgsql as $$
                begin
                    raise exception 'deferred test failure';
                end;
                $$
                """);
        try {
            jdbc.execute("""
                    create constraint trigger reject_schedule_commit after insert on matches
                    deferrable initially deferred for each row execute function reject_schedule_commit()
                    """);
            mvc.perform(post(setup.path() + "/schedule").contentType(MediaType.APPLICATION_JSON)
                            .content(json.writeValueAsBytes(proposal)))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value("INTERNAL_FAILURE"))
                    .andExpect(jsonPath("$.detail").value("Schedule persistence failed. Try again."));
            assertScheduleSize(setup.path(), 0);
        } finally {
            jdbc.execute("drop trigger if exists reject_schedule_commit on matches");
            jdbc.execute("drop function reject_schedule_commit()");
        }
    }

    @Test
    void injectedPersistenceFailureRollsBackEveryGeneratedMatch() throws Exception {
        TournamentSetup setup = emptyTournament();
        JsonNode preview = preview(setup);
        doThrow(new DataIntegrityViolationException("injected batch failure")).when(matchRepository).flush();

        mvc.perform(post(setup.path() + "/schedule")
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(preview)))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_FAILURE"))
                .andExpect(jsonPath("$.detail").value("Schedule persistence failed. Try again."))
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("injected"))));

        Integer count = jdbc.queryForObject(
                "select count(*) from matches where tournament_id = ?", Integer.class,
                java.util.UUID.fromString(setup.path().substring(setup.path().lastIndexOf('/') + 1)));
        assertThat(count).isZero();
    }

    @Test
    void mapsInvalidConfigurationWithoutLeakingImplementationDetails() throws Exception {
        TournamentSetup setup = emptyTournament();
        Map<String, Object> invalid = configuration(setup.fieldId());
        invalid.put("zoneId", "Not/AZone");

        submit(setup.path() + "/schedule/preview", invalid)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_CONFIGURATION"))
                .andExpect(jsonPath("$.detail").isNotEmpty())
                .andExpect(jsonPath("$.exception").doesNotExist())
                .andExpect(jsonPath("$.sql").doesNotExist());
    }

    private TournamentSetup emptyTournament() throws Exception {
        String tournamentId = id(submit(TOURNAMENTS, Map.of("name", "Generated Cup"))
                .andExpect(status().isCreated()).andReturn());
        String path = TOURNAMENTS + "/" + tournamentId;
        List<String> teamIds = List.of(
                register(path + "/teams", "Alpha"),
                register(path + "/teams", "Bravo"),
                register(path + "/teams", "Charlie"));
        String fieldId = register(path + "/fields", "Main Pitch");
        return new TournamentSetup(path, teamIds, fieldId);
    }

    private JsonNode preview(TournamentSetup setup) throws Exception {
        return json.readTree(submit(setup.path() + "/schedule/preview", configuration(setup.fieldId()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());
    }

    private void assertScheduleSize(String path, int size) throws Exception {
        mvc.perform(get(path + "/schedule"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(size));
    }

    private String register(String path, String name) throws Exception {
        return id(submit(path, Map.of("name", name)).andExpect(status().isCreated()).andReturn());
    }

    private String id(MvcResult result) throws Exception {
        return json.readTree(result.getResponse().getContentAsByteArray()).get("id").asText();
    }

    private org.springframework.test.web.servlet.ResultActions submit(String path, Object body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(body)));
    }

    private Map<String, Object> configuration(String fieldId) {
        return new java.util.LinkedHashMap<>(Map.of(
                "startDate", "2026-06-01", "endDate", "2026-06-01",
                "dailyStart", "09:00", "dailyEnd", "18:00", "zoneId", "UTC",
                "fieldIds", List.of(fieldId), "matchDurationMinutes", 60, "minimumRestMinutes", 30
        ));
    }

    private void assertCanonicalProposal(JsonNode matches) {
        List<String> keys = new ArrayList<>();
        matches.forEach(match -> {
            String home = match.get("homeTeamId").asText();
            String away = match.get("awayTeamId").asText();
            String fixture = home.compareTo(away) <= 0 ? home + ":" + away : away + ":" + home;
            keys.add(String.join("|", match.get("startsAt").asText(), match.get("endsAt").asText(),
                    fixture, match.get("fieldId").asText()));
        });
        assertThat(keys).isSorted();
    }

    private record TournamentSetup(String path, List<String> teamIds, String fieldId) {}
}
