package com.artisyn.tournamentiq.match.persistence;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface MatchRepository extends JpaRepository<MatchEntity, UUID> {
    boolean existsByTournamentId(UUID tournamentId);

    @Query("""
            select case when count(m) > 0 then true else false end
            from MatchEntity m
            where m.tournamentId = :tournamentId
              and m.startsAt < :endsAt
              and m.endsAt > :startsAt
              and (m.homeTeam.id in :teamIds or m.awayTeam.id in :teamIds)
            """)
    boolean hasTeamOverlap(@Param("tournamentId") UUID tournamentId,
                           @Param("teamIds") List<UUID> teamIds,
                           @Param("startsAt") Instant startsAt,
                           @Param("endsAt") Instant endsAt);

    @EntityGraph(attributePaths = {"homeTeam", "awayTeam", "field"})
    List<MatchEntity> findByTournamentIdOrderByStartsAtAscIdAsc(UUID tournamentId);
}
