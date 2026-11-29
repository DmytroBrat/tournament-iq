package com.artisyn.tournamentiq.schedule.domain;

import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.zone.ZoneRules;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public record ScheduleConfiguration(
        LocalDate startDate,
        LocalDate endDate,
        LocalTime dailyStart,
        LocalTime dailyEnd,
        String timeZone,
        List<UUID> fieldIds,
        int matchDurationMinutes,
        int minimumRestMinutes
) {
    public ScheduleConfiguration {
        fieldIds = fieldIds == null ? null : Collections.unmodifiableList(new ArrayList<>(fieldIds));
    }

    public NormalizedScheduleConfiguration normalize(Set<UUID> tournamentFieldIds,
                                                      ScheduleExecutionPolicy policy) {
        try {
            require(policy != null, "An execution policy is required.");
            require(startDate != null && endDate != null && !endDate.isBefore(startDate),
                    "The inclusive date range is invalid.");
            long dateSpan = java.time.temporal.ChronoUnit.DAYS.between(startDate, endDate) + 1;
            require(dateSpan <= policy.maxDateSpanDays(), "The date range exceeds the configured limit.");
            require(dailyStart != null && dailyEnd != null && dailyStart.isBefore(dailyEnd),
                    "The daily playing window must move forward.");
            require(dailyStart.getSecond() == 0 && dailyStart.getNano() == 0
                            && dailyEnd.getSecond() == 0 && dailyEnd.getNano() == 0,
                    "Playing-window boundaries must use whole minutes.");
            long localWindowMinutes = Duration.between(dailyStart, dailyEnd).toMinutes();
            require(localWindowMinutes <= policy.maxDailyWindowMinutes(),
                    "The daily playing window exceeds the configured limit.");
            require(matchDurationMinutes > 0 && minimumRestMinutes >= 0,
                    "Match duration must be positive and minimum rest non-negative.");
            require(fieldIds != null && !fieldIds.isEmpty() && fieldIds.size() <= policy.maxFieldCount(),
                    "The selected field count is invalid.");
            require(fieldIds.stream().noneMatch(java.util.Objects::isNull)
                            && new HashSet<>(fieldIds).size() == fieldIds.size(),
                    "Selected fields must be distinct.");
            require(tournamentFieldIds != null && tournamentFieldIds.containsAll(fieldIds),
                    "Every selected field must belong to the tournament.");

            require(timeZone != null && !timeZone.isBlank()
                            && ZoneId.getAvailableZoneIds().contains(timeZone),
                    "A named IANA time zone is required.");
            ZoneId zone = ZoneId.of(timeZone);
            List<PlayingWindow> windows = new ArrayList<>((int) dateSpan);
            for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
                Instant startsAt = resolveBoundary(date.atTime(dailyStart), zone);
                Instant endsAt = resolveBoundary(date.atTime(dailyEnd), zone);
                require(startsAt.isBefore(endsAt), "A resolved playing window must move forward.");
                require(Duration.between(startsAt, endsAt).toMinutes() <= policy.maxDailyWindowMinutes(),
                        "A resolved playing window exceeds the configured limit.");
                windows.add(new PlayingWindow(date, startsAt, endsAt));
            }

            List<UUID> normalizedFields = fieldIds.stream().sorted(Fixture.UUID_ORDER).toList();
            return new NormalizedScheduleConfiguration(
                    startDate,
                    endDate,
                    dailyStart,
                    dailyEnd,
                    zone,
                    normalizedFields,
                    Duration.ofMinutes(matchDurationMinutes),
                    Duration.ofMinutes(minimumRestMinutes),
                    windows
            );
        } catch (ScheduleFailureException failure) {
            throw failure;
        } catch (DateTimeException | ArithmeticException failure) {
            throw ScheduleFailureException.invalidConfiguration("The scheduling time configuration is invalid.");
        }
    }

    private static Instant resolveBoundary(LocalDateTime boundary, ZoneId zone) {
        ZoneRules rules = zone.getRules();
        List<ZoneOffset> offsets = rules.getValidOffsets(boundary);
        require(offsets.size() == 1, "Playing-window boundaries cannot be ambiguous or nonexistent.");
        return ScheduleTime.toDatabasePrecision(boundary.toInstant(offsets.getFirst()));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw ScheduleFailureException.invalidConfiguration(message);
    }
}
