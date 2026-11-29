package com.artisyn.tournamentiq.schedule.application;

import com.artisyn.tournamentiq.field.persistence.FieldEntity;
import com.artisyn.tournamentiq.field.persistence.FieldRepository;
import com.artisyn.tournamentiq.match.application.MatchService.ScheduledMatch;
import com.artisyn.tournamentiq.match.persistence.MatchEntity;
import com.artisyn.tournamentiq.match.persistence.MatchRepository;
import com.artisyn.tournamentiq.schedule.domain.ProposedMatch;
import com.artisyn.tournamentiq.schedule.domain.ScheduleConfiguration;
import com.artisyn.tournamentiq.schedule.domain.ScheduleExecutionPolicy;
import com.artisyn.tournamentiq.schedule.domain.ScheduleFailureException;
import com.artisyn.tournamentiq.schedule.domain.ScheduleOutcome;
import com.artisyn.tournamentiq.schedule.domain.ScheduleStateConflictException;
import com.artisyn.tournamentiq.schedule.domain.ScheduleValidator;
import com.artisyn.tournamentiq.schedule.domain.StateConflictReason;
import com.artisyn.tournamentiq.team.persistence.TeamEntity;
import com.artisyn.tournamentiq.team.persistence.TeamRepository;
import com.artisyn.tournamentiq.tournament.application.TournamentLockService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class ScheduleSaveService {
    private final TournamentLockService locks;
    private final TeamRepository teams;
    private final FieldRepository fields;
    private final MatchRepository matches;
    private final ScheduleValidator validator = new ScheduleValidator();

    public ScheduleSaveService(TournamentLockService locks, TeamRepository teams,
                               FieldRepository fields, MatchRepository matches) {
        this.locks = locks;
        this.teams = teams;
        this.fields = fields;
        this.matches = matches;
    }

    @Transactional
    public List<ScheduledMatch> save(UUID tournamentId, ScheduleConfiguration configuration,
                                     List<UUID> registeredTeamIds, List<ProposedMatch> proposal) {
        locks.lock(tournamentId);

        Map<UUID, TeamEntity> currentTeams = new HashMap<>();
        for (TeamEntity team : teams.findByTournamentIdOrderByNameAscIdAsc(tournamentId)) {
            currentTeams.put(team.getId(), team);
        }
        Map<UUID, FieldEntity> currentFields = new HashMap<>();
        for (FieldEntity field : fields.findByTournamentIdOrderByNameAscIdAsc(tournamentId)) {
            currentFields.put(field.getId(), field);
        }
        if (matches.existsByTournamentId(tournamentId)) {
            throw new ScheduleStateConflictException(StateConflictReason.MATCH_SCHEDULE_EXISTS,
                    "A match schedule already exists for this tournament.");
        }
        if (registeredTeamIds.size() != currentTeams.size()
                || !currentTeams.keySet().equals(new HashSet<>(registeredTeamIds))
                || !currentFields.keySet().containsAll(configuration.fieldIds())) {
            throw new ScheduleStateConflictException(StateConflictReason.TOURNAMENT_STATE_CHANGED,
                    "Tournament registrations changed. Reload and generate a new preview.");
        }

        var normalized = configuration.normalize(currentFields.keySet(), ScheduleExecutionPolicy.CALIBRATED);
        var validation = validator.validate(normalized, currentTeams.keySet(),
                new HashSet<>(normalized.fieldIds()), proposal);
        if (!validation.valid()) {
            throw ScheduleFailureException.of(ScheduleOutcome.SCHEDULE_INVALID,
                    "The proposed schedule is invalid.", validation.violations());
        }

        var batch = proposal.stream().map(match -> new MatchEntity(tournamentId,
                currentTeams.get(match.firstTeamId()), currentTeams.get(match.secondTeamId()),
                currentFields.get(match.fieldId()), match.startsAt(), match.endsAt())).toList();
        matches.saveAll(batch);
        matches.flush();
        return matches.findByTournamentIdOrderByStartsAtAscIdAsc(tournamentId).stream()
                .map(ScheduledMatch::from).toList();
    }
}
