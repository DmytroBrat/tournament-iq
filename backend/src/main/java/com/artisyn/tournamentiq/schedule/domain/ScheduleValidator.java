package com.artisyn.tournamentiq.schedule.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class ScheduleValidator {
    public ValidationReport validate(NormalizedScheduleConfiguration configuration,
                                     Set<UUID> tournamentTeamIds,
                                     Set<UUID> tournamentFieldIds,
                                     List<ProposedMatch> proposal) {
        if (configuration == null || tournamentTeamIds == null || tournamentFieldIds == null) {
            throw ScheduleFailureException.invalidConfiguration("Validation context is incomplete.");
        }
        List<ProposedMatch> canonical = proposal == null
                ? List.of()
                : proposal.stream().map(this::normalizedCopy).sorted(ProposedMatch.CANONICAL_ORDER).toList();
        List<IndexedMatch> matches = new ArrayList<>(canonical.size());
        for (int index = 0; index < canonical.size(); index++) {
            ProposedMatch match = canonical.get(index);
            matches.add(new IndexedMatch("matches/" + index, match, fixtureKey(match)));
        }

        List<ValidationViolation> violations = new ArrayList<>();
        validateMatchValues(configuration, tournamentTeamIds, tournamentFieldIds, matches, violations);
        validateFixtureMultiset(tournamentTeamIds, matches, violations);
        validateTeamTimelines(configuration, tournamentTeamIds, matches, violations);
        validateFieldTimelines(tournamentFieldIds, matches, violations);
        return ValidationReport.from(violations);
    }

    private ProposedMatch normalizedCopy(ProposedMatch match) {
        if (match == null) return new ProposedMatch(null, null, null, null, null);
        return new ProposedMatch(match.firstTeamId(), match.secondTeamId(), match.fieldId(),
                match.startsAt(), match.endsAt());
    }

    private void validateMatchValues(NormalizedScheduleConfiguration configuration,
                                     Set<UUID> teams,
                                     Set<UUID> fields,
                                     List<IndexedMatch> matches,
                                     List<ValidationViolation> violations) {
        for (IndexedMatch indexed : matches) {
            ProposedMatch match = indexed.match();
            if (match.firstTeamId() == null || !teams.contains(match.firstTeamId())) {
                violations.add(violation(ViolationCode.UNKNOWN_TEAM, indexed, null,
                        match.firstTeamId(), null));
            }
            if (match.secondTeamId() == null || !teams.contains(match.secondTeamId())) {
                violations.add(violation(ViolationCode.UNKNOWN_TEAM, indexed, null,
                        match.secondTeamId(), null));
            }
            if (match.fieldId() == null || !fields.contains(match.fieldId())) {
                violations.add(violation(ViolationCode.UNKNOWN_FIELD, indexed, null,
                        null, match.fieldId()));
            }
            if (match.firstTeamId() != null && match.firstTeamId().equals(match.secondTeamId())) {
                violations.add(violation(ViolationCode.SELF_MATCH, indexed, null,
                        match.firstTeamId(), null));
            }

            boolean intervalValid = match.startsAt() != null && match.endsAt() != null
                    && match.startsAt().isBefore(match.endsAt());
            if (!intervalValid) {
                violations.add(violation(ViolationCode.INVALID_INTERVAL, indexed, null, null, null));
            }
            if (match.startsAt() != null && match.endsAt() != null
                    && !Duration.between(match.startsAt(), match.endsAt()).equals(configuration.matchDuration())) {
                violations.add(violation(ViolationCode.WRONG_DURATION, indexed, null, null, null));
            }
            if (intervalValid && configuration.windows().stream()
                    .noneMatch(window -> window.contains(match.startsAt(), match.endsAt()))) {
                violations.add(violation(ViolationCode.OUTSIDE_PLAYING_WINDOW, indexed, null, null, null));
            }
        }
    }

    private void validateFixtureMultiset(Set<UUID> teamIds,
                                         List<IndexedMatch> matches,
                                         List<ValidationViolation> violations) {
        Map<Fixture, Integer> expected = new LinkedHashMap<>();
        List<UUID> sortedTeams = teamIds.stream().sorted(Fixture.UUID_ORDER).toList();
        for (int first = 0; first < sortedTeams.size(); first++) {
            for (int second = first + 1; second < sortedTeams.size(); second++) {
                expected.put(new Fixture(sortedTeams.get(first), sortedTeams.get(second)), 1);
            }
        }
        Map<Fixture, List<IndexedMatch>> actual = new HashMap<>();
        for (IndexedMatch indexed : matches) {
            Fixture fixture = safeFixture(indexed.match());
            if (fixture != null) actual.computeIfAbsent(fixture, ignored -> new ArrayList<>()).add(indexed);
        }

        for (Map.Entry<Fixture, Integer> entry : expected.entrySet()) {
            List<IndexedMatch> occurrences = actual.getOrDefault(entry.getKey(), List.of());
            if (occurrences.isEmpty()) {
                violations.add(new ValidationViolation(
                        ViolationCode.MISSING_FIXTURE, "matches", entry.getKey().key(), null,
                        null, null, null, null, Map.of()));
            } else if (occurrences.size() > 1) {
                for (int duplicate = 1; duplicate < occurrences.size(); duplicate++) {
                    IndexedMatch indexed = occurrences.get(duplicate);
                    violations.add(violation(ViolationCode.DUPLICATE_FIXTURE, indexed,
                            occurrences.getFirst(), null, null));
                }
            }
        }
        for (Map.Entry<Fixture, List<IndexedMatch>> entry : actual.entrySet()) {
            if (!expected.containsKey(entry.getKey())) {
                for (IndexedMatch indexed : entry.getValue()) {
                    violations.add(violation(ViolationCode.UNEXPECTED_FIXTURE, indexed, null, null, null));
                }
            }
        }
    }

    private void validateTeamTimelines(NormalizedScheduleConfiguration configuration,
                                       Set<UUID> teamIds,
                                       List<IndexedMatch> matches,
                                       List<ValidationViolation> violations) {
        for (UUID teamId : teamIds.stream().sorted(Fixture.UUID_ORDER).toList()) {
            List<IndexedMatch> timeline = matches.stream()
                    .filter(match -> validInterval(match.match()) && participates(match.match(), teamId))
                    .toList();
            for (int previousIndex = 0; previousIndex < timeline.size(); previousIndex++) {
                for (int nextIndex = previousIndex + 1; nextIndex < timeline.size(); nextIndex++) {
                    IndexedMatch previous = timeline.get(previousIndex);
                    IndexedMatch next = timeline.get(nextIndex);
                    if (next.match().startsAt().isBefore(previous.match().endsAt())) {
                        violations.add(violation(ViolationCode.TEAM_OVERLAP, next, previous, teamId, null));
                    }
                }
            }
            for (int index = 1; index < timeline.size(); index++) {
                IndexedMatch previous = timeline.get(index - 1);
                IndexedMatch next = timeline.get(index);
                if (next.match().startsAt().isBefore(
                        previous.match().endsAt().plus(configuration.minimumRest()))) {
                    violations.add(violation(ViolationCode.TEAM_REST_VIOLATION, next, previous, teamId, null));
                }
            }
        }
    }

    private void validateFieldTimelines(Set<UUID> fieldIds,
                                        List<IndexedMatch> matches,
                                        List<ValidationViolation> violations) {
        for (UUID fieldId : fieldIds.stream().sorted(Fixture.UUID_ORDER).toList()) {
            List<IndexedMatch> timeline = matches.stream()
                    .filter(match -> validInterval(match.match()) && fieldId.equals(match.match().fieldId()))
                    .toList();
            for (int previousIndex = 0; previousIndex < timeline.size(); previousIndex++) {
                for (int nextIndex = previousIndex + 1; nextIndex < timeline.size(); nextIndex++) {
                    IndexedMatch previous = timeline.get(previousIndex);
                    IndexedMatch next = timeline.get(nextIndex);
                    if (next.match().startsAt().isBefore(previous.match().endsAt())) {
                        violations.add(violation(ViolationCode.FIELD_OVERLAP, next, previous, null, fieldId));
                    }
                }
            }
            for (int index = 1; index < timeline.size(); index++) {
                IndexedMatch previous = timeline.get(index - 1);
                IndexedMatch next = timeline.get(index);
                if (next.match().startsAt().isBefore(
                        previous.match().endsAt().plus(ScheduleCapacity.FIELD_TURNAROUND))) {
                    violations.add(violation(
                            ViolationCode.FIELD_TURNAROUND_VIOLATION, next, previous, null, fieldId));
                }
            }
        }
    }

    private ValidationViolation violation(ViolationCode code,
                                          IndexedMatch current,
                                          IndexedMatch related,
                                          UUID teamId,
                                          UUID fieldId) {
        ProposedMatch match = current.match();
        return new ValidationViolation(
                code,
                current.path(),
                current.fixtureKey(),
                related == null ? null : related.fixtureKey(),
                teamId,
                fieldId,
                match.startsAt(),
                match.endsAt(),
                Map.of()
        );
    }

    private boolean validInterval(ProposedMatch match) {
        return match.startsAt() != null && match.endsAt() != null && match.startsAt().isBefore(match.endsAt());
    }

    private boolean participates(ProposedMatch match, UUID teamId) {
        return teamId.equals(match.firstTeamId()) || teamId.equals(match.secondTeamId());
    }

    private Fixture safeFixture(ProposedMatch match) {
        if (match.firstTeamId() == null || match.secondTeamId() == null
                || match.firstTeamId().equals(match.secondTeamId())) return null;
        return new Fixture(match.firstTeamId(), match.secondTeamId());
    }

    private String fixtureKey(ProposedMatch match) {
        Fixture fixture = safeFixture(match);
        if (fixture != null) return fixture.key();
        return String.valueOf(match.firstTeamId()) + ":" + String.valueOf(match.secondTeamId());
    }

    private record IndexedMatch(String path, ProposedMatch match, String fixtureKey) {}
}
