package com.artisyn.tournamentiq.tournament.application;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "tournament.lock")
public record TournamentLockProperties(@NotNull Duration waitTimeout) {
    public static final Duration CALIBRATED_WAIT_TIMEOUT = Duration.ofSeconds(2);

    public TournamentLockProperties {
        if (waitTimeout == null || waitTimeout.compareTo(Duration.ofMillis(1)) < 0
                || waitTimeout.compareTo(Duration.ofMillis(Integer.MAX_VALUE)) > 0
                || waitTimeout.getNano() % 1_000_000 != 0) {
            throw new IllegalArgumentException("Tournament lock wait timeout must be a positive whole number of PostgreSQL milliseconds.");
        }
    }
}
