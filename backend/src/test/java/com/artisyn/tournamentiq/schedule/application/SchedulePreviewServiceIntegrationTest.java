package com.artisyn.tournamentiq.schedule.application;

import com.artisyn.tournamentiq.schedule.domain.ScheduleConfiguration;
import com.artisyn.tournamentiq.schedule.domain.ScheduleFailureException;
import com.artisyn.tournamentiq.schedule.domain.ScheduleOutcome;
import com.artisyn.tournamentiq.schedule.domain.ScheduleStateConflictException;
import com.artisyn.tournamentiq.schedule.domain.StateConflictReason;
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
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("demo")
class SchedulePreviewServiceIntegrationTest {
    private static final UUID EXISTING_TOURNAMENT = UUID.fromString("10000000-0000-4000-8000-000000000001");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired SchedulePreviewService previews;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;

    @Test
    void returnsAValidProposalWithoutWritingMatches() throws Exception {
        Setup setup = setup();
        int before = matchCount(setup.tournamentId());

        SchedulePreview preview = previews.preview(setup.tournamentId(), configuration(setup.fieldId()));

        assertThat(preview.matches()).hasSize(3);
        assertThat(preview.validation().valid()).isTrue();
        assertThat(matchCount(setup.tournamentId())).isEqualTo(before);
    }

    @Test
    void rejectsExistingMatchesBeforeInvokingGeneration() {
        assertThatExceptionOfType(ScheduleStateConflictException.class)
                .isThrownBy(() -> previews.preview(EXISTING_TOURNAMENT,
                        configuration(UUID.fromString("30000000-0000-4000-8000-000000000001"))))
                .satisfies(failure -> assertThat(failure.reason()).isEqualTo(StateConflictReason.MATCH_SCHEDULE_EXISTS));
    }

    @Test
    void invalidConfigurationAndCapacityFailureLeaveMatchesUnchanged() throws Exception {
        Setup invalidSetup = setup();
        ScheduleConfiguration invalid = new ScheduleConfiguration(
                LocalDate.parse("2026-06-01"), LocalDate.parse("2026-06-01"),
                LocalTime.parse("09:00"), LocalTime.parse("18:00"), "+02:00",
                List.of(invalidSetup.fieldId()), 60, 30);
        assertThatExceptionOfType(ScheduleFailureException.class)
                .isThrownBy(() -> previews.preview(invalidSetup.tournamentId(), invalid))
                .satisfies(failure -> assertThat(failure.code()).isEqualTo(ScheduleOutcome.INVALID_CONFIGURATION));
        assertThat(matchCount(invalidSetup.tournamentId())).isZero();

        Setup capacitySetup = setup();
        ScheduleConfiguration insufficient = new ScheduleConfiguration(
                LocalDate.parse("2026-06-01"), LocalDate.parse("2026-06-01"),
                LocalTime.parse("09:00"), LocalTime.parse("10:00"), "UTC",
                List.of(capacitySetup.fieldId()), 60, 30);
        assertThatExceptionOfType(ScheduleFailureException.class)
                .isThrownBy(() -> previews.preview(capacitySetup.tournamentId(), insufficient))
                .satisfies(failure -> assertThat(failure.code())
                        .isEqualTo(ScheduleOutcome.INSUFFICIENT_THEORETICAL_CAPACITY));
        assertThat(matchCount(capacitySetup.tournamentId())).isZero();
    }

    private Setup setup() throws Exception {
        UUID tournament = UUID.fromString(id(post("/api/tournaments", Map.of("name", "Preview Cup"))));
        String base = "/api/tournaments/" + tournament;
        post(base + "/teams", Map.of("name", "Alpha"));
        post(base + "/teams", Map.of("name", "Bravo"));
        post(base + "/teams", Map.of("name", "Charlie"));
        UUID field = UUID.fromString(id(post(base + "/fields", Map.of("name", "Pitch"))));
        return new Setup(tournament, field);
    }

    private JsonNode post(String path, Object body) throws Exception {
        byte[] content = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(path)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(body)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsByteArray();
        return json.readTree(content);
    }

    private String id(JsonNode node) {
        return node.get("id").asText();
    }

    private int matchCount(UUID tournamentId) {
        return jdbc.queryForObject("select count(*) from matches where tournament_id = ?", Integer.class, tournamentId);
    }

    private ScheduleConfiguration configuration(UUID fieldId) {
        return new ScheduleConfiguration(LocalDate.parse("2026-06-01"), LocalDate.parse("2026-06-01"),
                LocalTime.parse("09:00"), LocalTime.parse("18:00"), "UTC", List.of(fieldId), 60, 30);
    }

    private record Setup(UUID tournamentId, UUID fieldId) {}
}
