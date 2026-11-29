package com.artisyn.tournamentiq.schedule.domain;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;

public final class ConstraintScheduleGenerator {
    private final ScheduleExecutionPolicy policy;
    private final BooleanSupplier safetyStop;

    public ConstraintScheduleGenerator(ScheduleExecutionPolicy policy, BooleanSupplier safetyStop) {
        if (policy == null || safetyStop == null) throw new IllegalArgumentException("Generator policy is required.");
        this.policy = policy;
        this.safetyStop = safetyStop;
    }

    public GenerationResult generate(List<UUID> teamIds, NormalizedScheduleConfiguration configuration) {
        if (configuration == null) return GenerationResult.failure(ScheduleOutcome.INVALID_CONFIGURATION, 0);
        try {
            List<Fixture> fixtures = RoundRobinFixtures.generate(teamIds);
            ScheduleCapacity.requireEnough(configuration, fixtures.size());
            List<ScheduleCandidate> candidates = ScheduleCandidates.generate(configuration);
            ScheduleCandidates.requireWithinCap(fixtures.size(), candidates, policy);

            SearchState state = new SearchState(fixtures.size());
            SearchOutcome outcome = place(fixtures, candidates, configuration, state);
            return switch (outcome) {
                case SUCCESS -> new GenerationResult(
                        ScheduleOutcome.SUCCESS,
                        proposedMatches(fixtures, state.assignments),
                        state.attempts
                );
                case PROVEN_INFEASIBLE -> GenerationResult.failure(ScheduleOutcome.PROVEN_INFEASIBLE, state.attempts);
                case SEARCH_LIMIT_EXHAUSTED -> GenerationResult.failure(
                        ScheduleOutcome.SEARCH_LIMIT_EXHAUSTED, state.attempts);
                case INTERNAL_FAILURE -> GenerationResult.failure(ScheduleOutcome.INTERNAL_FAILURE, state.attempts);
            };
        } catch (ScheduleFailureException failure) {
            return GenerationResult.failure(failure.code(), 0);
        } catch (RuntimeException failure) {
            return GenerationResult.failure(ScheduleOutcome.INTERNAL_FAILURE, 0);
        }
    }

    private SearchOutcome place(List<Fixture> fixtures,
                                List<ScheduleCandidate> candidates,
                                NormalizedScheduleConfiguration configuration,
                                SearchState state) {
        if (safetyStop.getAsBoolean()) return SearchOutcome.INTERNAL_FAILURE;

        int selected = -1;
        List<ScheduleCandidate> selectedDomain = List.of();
        for (int fixtureIndex = 0; fixtureIndex < fixtures.size(); fixtureIndex++) {
            if (state.assignments[fixtureIndex] != null) continue;
            List<ScheduleCandidate> remaining = remainingDomain(
                    fixtures.get(fixtureIndex), candidates, fixtures, configuration, state);
            if (remaining == null || safetyStop.getAsBoolean()) return SearchOutcome.INTERNAL_FAILURE;
            if (remaining.isEmpty()) return SearchOutcome.PROVEN_INFEASIBLE;
            if (selected < 0 || remaining.size() < selectedDomain.size()) {
                selected = fixtureIndex;
                selectedDomain = remaining;
            }
        }
        if (selected < 0) return SearchOutcome.SUCCESS;

        for (ScheduleCandidate candidate : selectedDomain) {
            if (state.attempts >= policy.maxCandidateAttempts()) return SearchOutcome.SEARCH_LIMIT_EXHAUSTED;
            if (safetyStop.getAsBoolean()) return SearchOutcome.INTERNAL_FAILURE;
            state.attempts++;
            state.assignments[selected] = candidate;
            SearchOutcome outcome = place(fixtures, candidates, configuration, state);
            if (outcome == SearchOutcome.SUCCESS) return outcome;
            state.assignments[selected] = null;
            if (outcome == SearchOutcome.SEARCH_LIMIT_EXHAUSTED || outcome == SearchOutcome.INTERNAL_FAILURE) {
                return outcome;
            }
        }
        return safetyStop.getAsBoolean() ? SearchOutcome.INTERNAL_FAILURE : SearchOutcome.PROVEN_INFEASIBLE;
    }

    private List<ScheduleCandidate> remainingDomain(Fixture fixture,
                                                    List<ScheduleCandidate> candidates,
                                                    List<Fixture> fixtures,
                                                    NormalizedScheduleConfiguration configuration,
                                                    SearchState state) {
        List<ScheduleCandidate> remaining = new ArrayList<>();
        for (int index = 0; index < candidates.size(); index++) {
            if ((index & 255) == 0 && safetyStop.getAsBoolean()) return null;
            ScheduleCandidate candidate = candidates.get(index);
            if (allowed(fixture, candidate, fixtures, configuration, state)) remaining.add(candidate);
        }
        return remaining;
    }

    private boolean allowed(Fixture fixture,
                            ScheduleCandidate candidate,
                            List<Fixture> fixtures,
                            NormalizedScheduleConfiguration configuration,
                            SearchState state) {
        for (int index = 0; index < state.assignments.length; index++) {
            ScheduleCandidate assigned = state.assignments[index];
            if (assigned == null) continue;
            Fixture other = fixtures.get(index);
            if (sharesTeam(fixture, other)
                    && !separated(candidate, assigned, configuration.minimumRest())) {
                return false;
            }
            if (candidate.fieldId().equals(assigned.fieldId())
                    && !separated(candidate, assigned, ScheduleCapacity.FIELD_TURNAROUND)) {
                return false;
            }
        }
        return true;
    }

    private boolean sharesTeam(Fixture first, Fixture second) {
        return first.firstTeamId().equals(second.firstTeamId())
                || first.firstTeamId().equals(second.secondTeamId())
                || first.secondTeamId().equals(second.firstTeamId())
                || first.secondTeamId().equals(second.secondTeamId());
    }

    private boolean separated(ScheduleCandidate first, ScheduleCandidate second, Duration requiredGap) {
        if (first.startsAt().isBefore(second.startsAt())) {
            return !second.startsAt().isBefore(first.endsAt().plus(requiredGap));
        }
        return !first.startsAt().isBefore(second.endsAt().plus(requiredGap));
    }

    private List<ProposedMatch> proposedMatches(List<Fixture> fixtures, ScheduleCandidate[] assignments) {
        List<ProposedMatch> matches = new ArrayList<>(fixtures.size());
        for (int index = 0; index < fixtures.size(); index++) {
            Fixture fixture = fixtures.get(index);
            ScheduleCandidate candidate = assignments[index];
            matches.add(new ProposedMatch(
                    fixture.firstTeamId(),
                    fixture.secondTeamId(),
                    candidate.fieldId(),
                    candidate.startsAt(),
                    candidate.endsAt()
            ));
        }
        matches.sort(ProposedMatch.CANONICAL_ORDER);
        return matches;
    }

    private enum SearchOutcome {
        SUCCESS,
        PROVEN_INFEASIBLE,
        SEARCH_LIMIT_EXHAUSTED,
        INTERNAL_FAILURE
    }

    private static final class SearchState {
        private final ScheduleCandidate[] assignments;
        private long attempts;

        private SearchState(int fixtureCount) {
            assignments = new ScheduleCandidate[fixtureCount];
        }
    }
}
