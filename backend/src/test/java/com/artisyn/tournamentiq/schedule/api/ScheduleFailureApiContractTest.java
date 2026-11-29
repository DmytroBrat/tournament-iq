package com.artisyn.tournamentiq.schedule.api;

import com.artisyn.tournamentiq.schedule.application.SchedulePreviewService;
import com.artisyn.tournamentiq.schedule.application.ScheduleSaveService;
import com.artisyn.tournamentiq.schedule.domain.ScheduleFailureException;
import com.artisyn.tournamentiq.schedule.domain.ScheduleOutcome;
import com.artisyn.tournamentiq.schedule.domain.ValidationViolation;
import com.artisyn.tournamentiq.schedule.domain.ViolationCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(GeneratedScheduleController.class)
class ScheduleFailureApiContractTest {
    private static final UUID TOURNAMENT = UUID.fromString("10000000-0000-4000-8000-000000000099");

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @MockitoBean SchedulePreviewService previews;
    @MockitoBean ScheduleSaveService saves;

    @ParameterizedTest
    @EnumSource(value = ScheduleOutcome.class, names = {
            "INSUFFICIENT_THEORETICAL_CAPACITY", "PROVEN_INFEASIBLE", "SEARCH_LIMIT_EXHAUSTED"
    })
    void mapsBoundedGenerationOutcomesToUnprocessableProblemDetails(ScheduleOutcome outcome) throws Exception {
        when(previews.preview(any(), any())).thenThrow(ScheduleFailureException.of(outcome, "Generation stopped."));

        mvc.perform(post("/api/tournaments/{id}/schedule/preview", TOURNAMENT)
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(configuration())))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value(outcome.name()))
                .andExpect(jsonPath("$.exception").doesNotExist())
                .andExpect(jsonPath("$.searchState").doesNotExist());
    }

    @ParameterizedTest
    @EnumSource(value = ScheduleOutcome.class, names = {"INTERNAL_FAILURE"})
    void sanitizesSchedulingInternalFailure(ScheduleOutcome outcome) throws Exception {
        when(previews.preview(any(), any())).thenThrow(
                ScheduleFailureException.of(outcome, "secret SQL and mutable search stack", List.of(
                        new ValidationViolation(ViolationCode.TEAM_OVERLAP, "matches/0", "secret-fixture",
                                null, null, null, Instant.EPOCH, Instant.EPOCH.plusSeconds(1), Map.of()))));

        mvc.perform(post("/api/tournaments/{id}/schedule/preview", TOURNAMENT)
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(configuration())))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_FAILURE"))
                .andExpect(jsonPath("$.detail").value("Schedule generation failed. Try again."))
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("SQL"))))
                .andExpect(jsonPath("$.exception").doesNotExist())
                .andExpect(jsonPath("$.violations").doesNotExist())
                .andExpect(jsonPath("$.searchState").doesNotExist());
    }

    @org.junit.jupiter.api.Test
    void scheduleInvalidUsesSparseStructuredViolationRepresentation() throws Exception {
        ValidationViolation violation = new ValidationViolation(
                ViolationCode.MISSING_FIXTURE, "matches", "fixture-a", null,
                null, null, null, null, Map.of());
        when(previews.preview(any(), any())).thenThrow(ScheduleFailureException.of(
                ScheduleOutcome.SCHEDULE_INVALID, "Invalid proposal.", List.of(violation)));

        mvc.perform(post("/api/tournaments/{id}/schedule/preview", TOURNAMENT)
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(configuration())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SCHEDULE_INVALID"))
                .andExpect(jsonPath("$.violations[0].code").value("MISSING_FIXTURE"))
                .andExpect(jsonPath("$.violations[0].fixtureKey").value("fixture-a"))
                .andExpect(jsonPath("$.violations[0].relatedFixtureKey").doesNotExist())
                .andExpect(jsonPath("$.violations[0].teamId").doesNotExist())
                .andExpect(jsonPath("$.violations[0].parameters").doesNotExist());
    }

    @org.junit.jupiter.api.Test
    void omittedMinimumRestIsInvalidConfiguration() throws Exception {
        Map<String, Object> request = new java.util.LinkedHashMap<>(configuration());
        request.remove("minimumRestMinutes");

        mvc.perform(post("/api/tournaments/{id}/schedule/preview", TOURNAMENT)
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_CONFIGURATION"))
                .andExpect(jsonPath("$.errors[0].field").value("minimumRestMinutes"));
    }

    private Map<String, Object> configuration() {
        return Map.of(
                "startDate", "2026-06-01", "endDate", "2026-06-01",
                "dailyStart", "09:00", "dailyEnd", "18:00", "zoneId", "UTC",
                "fieldIds", List.of("30000000-0000-4000-8000-000000000001"),
                "matchDurationMinutes", 60, "minimumRestMinutes", 30);
    }

    @ParameterizedTest
    @CsvSource({"startDate,invalid-date", "fieldIds,invalid-uuid", "minimumRestMinutes,1.5", "matchDurationMinutes,60.5"})
    void rejectsMalformedConfigurationWithItsField(String field, String rawValue) throws Exception {
        Map<String, Object> request = new java.util.LinkedHashMap<>(configuration());
        request.put(field, field.equals("fieldIds") ? List.of(rawValue)
                : field.endsWith("Minutes") ? Double.valueOf(rawValue) : rawValue);

        mvc.perform(post("/api/tournaments/{id}/schedule/preview", TOURNAMENT)
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_CONFIGURATION"))
                .andExpect(jsonPath("$.errors[0].field").value(field));
    }

    @org.junit.jupiter.api.Test
    void missingBodyUsesSchedulingProblemDetails() throws Exception {
        mvc.perform(post("/api/tournaments/{id}/schedule/preview", TOURNAMENT)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_CONFIGURATION"))
                .andExpect(jsonPath("$.errors[0].field").value("configuration"));
    }

    @org.junit.jupiter.api.Test
    void unexpectedPreviewExceptionUsesSanitizedSchedulingProblemDetails() throws Exception {
        when(previews.preview(any(), any())).thenThrow(new IllegalStateException("private failure detail"));
        mvc.perform(post("/api/tournaments/{id}/schedule/preview", TOURNAMENT)
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(configuration())))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_FAILURE"))
                .andExpect(jsonPath("$.detail").value("Schedule generation failed. Try again."));
    }
}
