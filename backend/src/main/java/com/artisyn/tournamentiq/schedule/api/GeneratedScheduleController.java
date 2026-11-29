package com.artisyn.tournamentiq.schedule.api;

import com.artisyn.tournamentiq.match.application.MatchService.ScheduledMatch;
import com.artisyn.tournamentiq.schedule.application.SchedulePreview;
import com.artisyn.tournamentiq.schedule.application.SchedulePreviewService;
import com.artisyn.tournamentiq.schedule.application.ScheduleSaveService;
import com.artisyn.tournamentiq.schedule.domain.NormalizedScheduleConfiguration;
import com.artisyn.tournamentiq.schedule.domain.ProposedMatch;
import com.artisyn.tournamentiq.schedule.domain.ScheduleConfiguration;
import com.artisyn.tournamentiq.schedule.domain.ScheduleFailureException;
import com.artisyn.tournamentiq.schedule.domain.ScheduleOutcome;
import com.artisyn.tournamentiq.schedule.domain.ScheduleStateConflictException;
import com.artisyn.tournamentiq.schedule.domain.ValidationReport;
import com.artisyn.tournamentiq.shared.application.ResourceNotFoundException;
import com.artisyn.tournamentiq.tournament.application.TournamentLockService;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/tournaments/{tournamentId}/schedule")
public class GeneratedScheduleController {
    private static final Logger log = LoggerFactory.getLogger(GeneratedScheduleController.class);
    private final SchedulePreviewService previews;
    private final ScheduleSaveService saves;

    public GeneratedScheduleController(SchedulePreviewService previews, ScheduleSaveService saves) {
        this.previews = previews;
        this.saves = saves;
    }

    @PostMapping
    public ResponseEntity<List<ScheduledMatch>> save(@PathVariable UUID tournamentId,
                                                     @Valid @RequestBody SaveRequest request) {
        try {
            var saved = saves.save(tournamentId, request.configuration().toDomain(),
                    request.registeredTeamIds(), request.matches().stream().map(ProposedMatchResponse::toDomain).toList());
            return ResponseEntity.status(HttpStatus.CREATED).body(saved);
        } catch (ScheduleFailureException | ScheduleStateConflictException | ResourceNotFoundException failure) {
            throw failure;
        } catch (RuntimeException failure) {
            if (TournamentLockService.translateContention(failure) instanceof ScheduleStateConflictException conflict) {
                throw conflict;
            }
            log.error("Generated schedule persistence failed for tournament {}", tournamentId, failure);
            throw ScheduleFailureException.of(ScheduleOutcome.INTERNAL_FAILURE, "Schedule persistence failed. Try again.");
        }
    }

    public record SaveRequest(
            @NotNull @Valid ConfigurationRequest configuration,
            @NotNull @Size(min = 2, max = 12) List<@NotNull UUID> registeredTeamIds,
            @NotNull @Size(max = 66) List<@NotNull ProposedMatchResponse> matches,
            @NotNull ValidationReport validation
    ) {}

    @PostMapping("/preview")
    public ResponseEntity<PreviewResponse> preview(@PathVariable UUID tournamentId,
                                                   @Valid @RequestBody ConfigurationRequest request) {
        return ResponseEntity.ok(PreviewResponse.from(previews.preview(tournamentId, request.toDomain())));
    }

    public record ConfigurationRequest(
            @NotNull LocalDate startDate,
            @NotNull LocalDate endDate,
            @NotNull LocalTime dailyStart,
            @NotNull LocalTime dailyEnd,
            @NotBlank String zoneId,
            @NotEmpty List<@NotNull UUID> fieldIds,
            @NotNull @Positive @JsonDeserialize(using = WholeMinutes.class) Integer matchDurationMinutes,
            @NotNull @PositiveOrZero @JsonDeserialize(using = WholeMinutes.class) Integer minimumRestMinutes
    ) {
        ScheduleConfiguration toDomain() {
            return new ScheduleConfiguration(startDate, endDate, dailyStart, dailyEnd, zoneId,
                    fieldIds, matchDurationMinutes, minimumRestMinutes);
        }
    }

    static final class WholeMinutes extends JsonDeserializer<Integer> {
        @Override
        public Integer deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            if (!parser.hasToken(JsonToken.VALUE_NUMBER_INT)) {
                return context.reportInputMismatch(Integer.class, "Scheduling minutes must be an integer.");
            }
            return parser.getIntValue();
        }
    }

    public record ConfigurationResponse(
            LocalDate startDate,
            LocalDate endDate,
            LocalTime dailyStart,
            LocalTime dailyEnd,
            String zoneId,
            List<UUID> fieldIds,
            int matchDurationMinutes,
            int minimumRestMinutes
    ) {
        static ConfigurationResponse from(NormalizedScheduleConfiguration configuration) {
            return new ConfigurationResponse(
                    configuration.startDate(), configuration.endDate(),
                    configuration.dailyStart(), configuration.dailyEnd(),
                    configuration.timeZone().getId(), configuration.fieldIds(),
                    Math.toIntExact(configuration.matchDuration().toMinutes()),
                    Math.toIntExact(configuration.minimumRest().toMinutes()));
        }
    }

    public record ProposedMatchResponse(
            UUID homeTeamId,
            UUID awayTeamId,
            UUID fieldId,
            Instant startsAt,
            Instant endsAt
    ) {
        static ProposedMatchResponse from(ProposedMatch match) {
            return new ProposedMatchResponse(match.firstTeamId(), match.secondTeamId(), match.fieldId(),
                    match.startsAt(), match.endsAt());
        }

        ProposedMatch toDomain() {
            return new ProposedMatch(homeTeamId, awayTeamId, fieldId, startsAt, endsAt);
        }
    }

    public record PreviewResponse(
            ConfigurationResponse configuration,
            List<UUID> registeredTeamIds,
            List<ProposedMatchResponse> matches,
            ValidationReport validation
    ) {
        static PreviewResponse from(SchedulePreview preview) {
            return new PreviewResponse(
                    ConfigurationResponse.from(preview.configuration()),
                    preview.registeredTeamIds(),
                    preview.matches().stream().map(ProposedMatchResponse::from).toList(),
                    preview.validation());
        }
    }
}
