---
id: 4c79f968
type: Component Design
title: Generated Scheduling
description: Trace deterministic round-robin preview, independent validation and atomic save.
tags: [api, schedule, lld]
generated: { by: process:dev-document, at: 2026-11-29T11:43:31Z }
updated: { by: process:dev-document, at: 2026-11-29T11:43:31Z }
---

# Generated Scheduling

```mermaid
flowchart LR
    Web["Tournament Workspace"]:::context -->|"Preview or save"| Route["Generated schedule REST adapter"]:::required
    subgraph API["API / Generated Scheduling"]
        Route -->|"Configuration"| Preview["Preview service"]:::required
        Route -->|"Submitted proposal"| Save["Save service"]:::required
        Preview -->|"Normalize and place fixtures"| Generate["Scheduling domain"]:::required
        Preview -->|"Validate generated matches"| Validate["Independent validator"]:::required
        Save -->|"Revalidate submitted matches"| Validate
    end
    Preview -->|"Read tournament state"| Database[("PostgreSQL")]:::context
    Save -->|"Lock tournament, reload state, commit matches"| Database
    classDef context fill:#e2e8f0,stroke:#475569,color:#0f172a
    classDef required fill:#dbeafe,stroke:#1d4ed8,color:#172554
```

The component builds a single round-robin match schedule for an empty tournament. Preview reads the current state and returns a proposal. Explicit save revalidates the proposal and commits the entire match schedule in one transaction. [API overview](<00 Overview.md>) · [Web workspace](<../Web/Tournament Workspace.md>)

## REST contracts

Both routes use `/api/tournaments/{tournamentId}` as their prefix. [GeneratedScheduleController](../../../backend/src/main/java/com/artisyn/tournamentiq/schedule/api/GeneratedScheduleController.java)

| Route | Request | Success |
| --- | --- | --- |
| `POST /schedule/preview` | Inclusive `startDate` and `endDate`, daily `dailyStart` and `dailyEnd`, named IANA `zoneId`, selected `fieldIds`, positive integer `matchDurationMinutes`, and nonnegative integer `minimumRestMinutes`. | `200` with normalized `configuration`, `registeredTeamIds`, canonical `matches` without stored IDs, and a `validation` report. |
| `POST /schedule` | The preview response envelope. Each proposed match contains `homeTeamId`, `awayTeamId`, `fieldId`, `startsAt` and `endsAt`. The supplied validation report is a required payload field. | `201` with persisted matches in the same representation and order as the existing schedule GET. |

## Preview and validation

The read-only preview checks for existing matches before fitting any fixtures. It resolves daily playing windows using one named IANA time zone and rejects ambiguous or nonexistent boundary times. It enumerates each unordered team pair once using the Berger circle method, omitting the synthetic bye. Candidates advance in one-minute increments from each resolved window's start and fit a full match in that window. Team rest runs from one match's end to the next start. Each football field requires five minutes between matches. [SchedulePreviewService](../../../backend/src/main/java/com/artisyn/tournamentiq/schedule/application/SchedulePreviewService.java) · [ScheduleConfiguration](../../../backend/src/main/java/com/artisyn/tournamentiq/schedule/domain/ScheduleConfiguration.java) · [RoundRobinFixtures](../../../backend/src/main/java/com/artisyn/tournamentiq/schedule/domain/RoundRobinFixtures.java) · [ScheduleCandidates](../../../backend/src/main/java/com/artisyn/tournamentiq/schedule/domain/ScheduleCandidates.java)

The engine picks the fixture with the fewest feasible candidates and breaks ties by canonical fixture order. It tries candidates by start instant and football field UUID. Equal normalized inputs yield the same proposal on success. The [independent validator](../../../backend/src/main/java/com/artisyn/tournamentiq/schedule/domain/ScheduleValidator.java) checks fixture membership and completeness, participant ownership, time windows, duration, overlaps and separation. It sorts matches and violations canonically, so input order does not affect validation. [ConstraintScheduleGenerator](../../../backend/src/main/java/com/artisyn/tournamentiq/schedule/domain/ConstraintScheduleGenerator.java) · [Execution limits and calibration](<../../Target Architecture (HLD)/v1/System Sizing.md>)

| HTTP | Code | Meaning |
| --- | --- | --- |
| 400 | `INVALID_CONFIGURATION` | Invalid input or a bounded-domain limit was exceeded. |
| 400 | `SCHEDULE_INVALID` | Independent validation rejected the submitted match schedule. The response includes canonically ordered violations. |
| 404 | `TOURNAMENT_NOT_FOUND` | The tournament UUID does not identify an existing record. |
| 409 | `SCHEDULE_STATE_CONFLICT` | The `reason` distinguishes `MATCH_SCHEDULE_EXISTS`, `TOURNAMENT_STATE_CHANGED`, `LOCK_TIMEOUT` and `DEADLOCK`. |
| 422 | `INSUFFICIENT_THEORETICAL_CAPACITY` | The football field and window capacity bound rules out the required fixture count. |
| 422 | `PROVEN_INFEASIBLE` | Search exhausted the complete finite candidate tree. |
| 422 | `SEARCH_LIMIT_EXHAUSTED` | Search reached the deterministic attempt budget. |
| 500 | `INTERNAL_FAILURE` | The elapsed-time safety stop fired or an unexpected failure prevented completion. Problem Details returns a stable message. |

[Scheduling error mapping](../../../backend/src/main/java/com/artisyn/tournamentiq/shared/api/ApiErrors.java) · [Capacity bound](../../../backend/src/main/java/com/artisyn/tournamentiq/schedule/domain/ScheduleCapacity.java)

## Save and concurrent writers

The [save service](../../../backend/src/main/java/com/artisyn/tournamentiq/schedule/application/ScheduleSaveService.java) locks the tournament row first and reloads registered teams, football fields and match presence. It rejects existing matches, a changed team set or selected football fields that no longer belong to the tournament. It recomputes validation from current state and the submitted matches, writes normalized microsecond instants, flushes the batch and returns the stored match schedule. Failure rolls back the transaction.

Generated save, manual match creation, and team and field registration serialize on the same [tournament row lock](<../PostgreSQL/Tournament Store.md#generated-save-and-write-locking>). When a manual match or team registration commits first, the generated save detects stale state. A compatible writer can commit after a generated save. Registering an additional football field does not invalidate a proposal that uses only the original selected football fields. A second generated save sees the first saved match schedule and returns a conflict. [Concurrency integration tests](../../../backend/src/test/java/com/artisyn/tournamentiq/schedule/application/ScheduleConcurrencyIntegrationTest.java)
