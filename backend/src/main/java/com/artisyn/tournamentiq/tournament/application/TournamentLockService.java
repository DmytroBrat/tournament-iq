package com.artisyn.tournamentiq.tournament.application;

import com.artisyn.tournamentiq.shared.application.ResourceNotFoundException;
import com.artisyn.tournamentiq.schedule.domain.ScheduleStateConflictException;
import com.artisyn.tournamentiq.schedule.domain.StateConflictReason;
import com.artisyn.tournamentiq.tournament.persistence.TournamentEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.sql.SQLException;
import java.util.UUID;

@Service
public class TournamentLockService {
    private final EntityManager entityManager;
    private final TournamentLockProperties properties;

    public TournamentLockService(EntityManager entityManager, TournamentLockProperties properties) {
        this.entityManager = entityManager;
        this.properties = properties;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void lock(UUID tournamentId) {
        TournamentEntity tournament;
        try {
            entityManager.createNativeQuery("select set_config('lock_timeout', :timeout, true)")
                    .setParameter("timeout", properties.waitTimeout().toMillis() + "ms")
                    .getSingleResult();
            tournament = entityManager.find(TournamentEntity.class, tournamentId, LockModeType.PESSIMISTIC_WRITE);
        } catch (RuntimeException failure) {
            throw translateContention(failure);
        }
        if (tournament == null) {
            throw new ResourceNotFoundException("Tournament " + tournamentId + " was not found.");
        }
    }

    public static RuntimeException translateContention(RuntimeException failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql) {
                if ("55P03".equals(sql.getSQLState())) {
                    return new ScheduleStateConflictException(StateConflictReason.LOCK_TIMEOUT,
                            "The tournament is busy. Reload and try again.");
                }
                if ("40P01".equals(sql.getSQLState())) {
                    return new ScheduleStateConflictException(StateConflictReason.DEADLOCK,
                            "A concurrent tournament update was interrupted. Reload and try again.");
                }
            }
        }
        return failure;
    }
}
