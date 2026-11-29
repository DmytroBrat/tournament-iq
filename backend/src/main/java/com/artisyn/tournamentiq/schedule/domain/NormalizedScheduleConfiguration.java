package com.artisyn.tournamentiq.schedule.domain;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

public record NormalizedScheduleConfiguration(
        LocalDate startDate,
        LocalDate endDate,
        LocalTime dailyStart,
        LocalTime dailyEnd,
        ZoneId timeZone,
        List<UUID> fieldIds,
        Duration matchDuration,
        Duration minimumRest,
        List<PlayingWindow> windows
) {
    public NormalizedScheduleConfiguration {
        fieldIds = List.copyOf(fieldIds);
        windows = List.copyOf(windows);
    }
}
