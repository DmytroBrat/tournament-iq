package com.artisyn.tournamentiq;

import com.artisyn.tournamentiq.tournament.application.TournamentLockProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(TournamentLockProperties.class)
public class TournamentIqApplication {
    public static void main(String[] args) {
        SpringApplication.run(TournamentIqApplication.class, args);
    }
}
