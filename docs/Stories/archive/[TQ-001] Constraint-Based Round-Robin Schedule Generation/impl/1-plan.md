---
type: Implementation Plan
title: TQ-001 Constraint-Based Round-Robin Schedule Generation Plan
description: Implements deterministic schedule preview, independent validation, and atomic generated-schedule persistence.
tags: [implementation, scheduling, round-robin, constraints]
generated: { by: process:dev-plan, at: 2026-11-28T08:47:37Z }
updated: { by: process:dev-plan, at: 2026-11-28T08:47:37Z }
---

# TQ-001: Constraint-Based Round-Robin Schedule Generation — Plan

| Field | Value |
| --- | --- |
| Ticket | TQ-001 |
| Intent | [0-intent.md](0-intent.md) |
| Branch | `feat/tq-001-constraint-round-robin-scheduling` |
| Created | 2026-11-28 |

## Solution

Add a feature-packaged `schedule` module to the existing API for pure-Java configuration normalization, exact Berger fixtures, deterministic bounded CSP placement, and independent whole-schedule validation; expose stateless preview and tournament-locked atomic save through additive REST operations; and extend the existing React workspace and typed client with configure, preview, and explicit-save states. The implementation reuses the Web, API, PostgreSQL, match representation, Problem Details handling, JPA repositories, JUnit 5, Testcontainers, and Compose topology defined by the approved architecture, with no schema, dependency, or runtime-container change.

```mermaid
flowchart LR
    Organizer["Organizer"]:::existing --> Web["Web<br/>configure, preview, save"]:::changed
    Web -->|"REST + Problem Details"| API["API schedule feature<br/>generate + independently validate"]:::changed
    API -->|"read-only preview"| DB[("PostgreSQL 17<br/>existing schema + tournament lock")]:::existing
    API -->|"atomic generated save"| DB
    classDef changed fill:#176B54,stroke:#104D3C,color:#fff
    classDef existing fill:#2C3E50,stroke:#1A252F,color:#fff
```

Planning decisions: fix calibrated limits through a test-scope reference-search and PostgreSQL lock spike before production engine work; keep execution bounds separate from startup-validated lock configuration; use the existing tournament row as the single serialization point; keep preview stateless; preserve the manual match contract; and use the Node 22 built-in test runner for pure TypeScript Web state without adding a dependency. `RF-001` records the proposed compatibility-preserving clarification that the shared lock guarantees a serial order, not an unconditional loser when generated save acquires the lock first.

## Acceptance Criteria

- [ ] `AC-1` — Fixture unit tests prove that every team count from 2 through 12 produces exactly `N × (N − 1) / 2` unique unordered real-team pairings, including odd counts without a bye match and 66 matches for 12 teams.
- [ ] `AC-2` — Generator replay tests prove byte-equivalent canonical proposals for identical normalized inputs within the same application version.
- [ ] `AC-3` — A feasible generated proposal keeps every match inside its configured resolved daily window and has no team overlap, field overlap, field turnaround shorter than five minutes, or team rest shorter than the configured end-to-start minimum.
- [ ] `AC-4` — Tests that submit matches out of chronological order produce the same validation report and detect both predecessor and successor overlap, rest, and turnaround conflicts.
- [ ] `AC-5` — Invalid team counts, fields, dates, daily windows, durations, rest values, IANA zones, daylight-saving gaps or ambiguities, tournament ownership, and calibrated finite-domain caps return deterministic `INVALID_CONFIGURATION` details without starting search.
- [ ] `AC-6` — A configuration whose summed field-day slot bound is below the fixture count returns `INSUFFICIENT_THEORETICAL_CAPACITY`, while a passing bound makes no feasibility claim.
- [ ] `AC-7` — Tests distinguish full finite-tree exhaustion as `PROVEN_INFEASIBLE`, deterministic candidate-attempt exhaustion as `SEARCH_LIMIT_EXHAUSTED`, and a wall-clock safety stop as sanitized `INTERNAL_FAILURE`.
- [ ] `AC-8` — Independent validator mutation and permutation tests cover all 13 stable violation codes, exact fixture completeness, ownership, duration, windows, overlaps, rest, and turnaround with byte-equivalent canonical ordering.
- [ ] `AC-9` — `POST /api/tournaments/{id}/schedule/preview` returns normalized configuration, the registered-team snapshot, canonical proposed matches without IDs, and a valid report while leaving the database match count unchanged.
- [ ] `AC-10` — Preview rejects any tournament with an existing match before generation with `409 SCHEDULE_STATE_CONFLICT` and reason `MATCH_SCHEDULE_EXISTS`.
- [ ] `AC-11` — `POST /api/tournaments/{id}/schedule` saves a valid complete proposal as 1–66 existing match rows in one transaction and returns the persisted chronological schedule with IDs.
- [ ] `AC-12` — Invalid, altered, stale, conflicting, or fault-injected saves persist no partial schedule and return the approved `SCHEDULE_INVALID`, `SCHEDULE_STATE_CONFLICT`, or sanitized `INTERNAL_FAILURE` contract.
- [ ] `AC-13` — Testcontainers races prove tournament-first serialization: two generated saves yield one complete winner and one conflict; when a manual or registration writer commits first the generated save reloads and conflicts, while a compatible writer that acquires the lock after generated save evaluates and may commit against the newly persisted state (`RF-001`).
- [ ] `AC-14` — API contract tests assert the approved `400`, `409`, `422`, and `500` Problem Details codes, conflict reasons, complete ordered violations, and absence of exception, SQL, or search-state leakage.
- [ ] `AC-15` — Automated Web-state tests and the browser flow prove an organizer can configure fields, dates, daily times, IANA zone, duration, and rest; inspect the canonical preview and repeated violations; explicitly save; and see persisted matches, with duplicate actions disabled, configuration edits invalidating the preview, and `409 SCHEDULE_STATE_CONFLICT` clearing the proposal and reloading tournament state before another preview.
- [ ] `AC-16` — Existing tournament, registration, manual match, and chronological schedule tests remain green with unchanged external request, response, and manual-validation behavior.
- [ ] `AC-17` — Backend and frontend manifests, Flyway files, and `docker compose config` show no new solver, service, external integration, schema change, or runtime container.
- [ ] `AC-18` — The versioned calibration record names the benchmark corpus, concrete domain caps, deterministic attempt budget, safety deadline, lock timeout, pass threshold, and measured results; maximum-bound replay satisfies that threshold.
- [ ] `AC-19` — Java 21 Maven tests, the frontend TypeScript/Vite build, and `docker compose up --build` complete the preview-and-save flow through the unchanged three-service topology.

## Steps

### Step 1 — Tests: executable scheduling contracts

**Changes:**

- `backend/src/test/java/com/artisyn/tournamentiq/schedule/domain/` — add JUnit 5 fixture, generator, capacity, validator, deterministic replay, mutation, permutation, DST, and bounded-outcome cases for `AC-1` through `AC-8`.
- `backend/src/test/java/com/artisyn/tournamentiq/schedule/api/GeneratedScheduleApiIntegrationTest.java` — add MockMvc and PostgreSQL 17 Testcontainers contracts for preview, save, Problem Details, compatibility, and no-partial-write cases for `AC-9` through `AC-12`, `AC-14`, and `AC-16`.
- `backend/src/test/java/com/artisyn/tournamentiq/schedule/application/SchedulePreviewServiceIntegrationTest.java` — add direct application-service integration cases for read-only preview and existing-match eligibility before HTTP wiring.
- `backend/src/test/java/com/artisyn/tournamentiq/schedule/application/ScheduleConcurrencyIntegrationTest.java` — add generated/manual/registration race cases for `AC-13`.
- `backend/src/test/java/com/artisyn/tournamentiq/schedule/support/` — add deterministic tournament builders and proposal fixtures shared only by tests.
- `frontend/test/scheduleState.test.ts` and `frontend/package.json` — add Node 22 built-in tests and a dependency-free test script for configure, loading, preview, edit invalidation, save, conflict reload, and repeated-violation state transitions for `AC-15`.

The Web tests exercise a pure TypeScript state model with Node's built-in runner; browser rendering is additionally verified through the Compose acceptance flow.

**Verification:**

> Run: `cd backend && JAVA_HOME=$(/usr/libexec/java_home -v 21) ./mvnw -B -ntp -Dtest='com.artisyn.tournamentiq.schedule.**' test`
> Expected: the new test sources are discovered and fail red because the scheduling domain, application services, and endpoints do not exist yet. Then run `JAVA_HOME=$(/usr/libexec/java_home -v 21) ./mvnw -B -ntp -Dtest='MatchAssignmentTest,TournamentApiIntegrationTest' test` and confirm the baseline tests remain green. Run `cd ../frontend && npm test`; expected: the state tests are discovered and fail because `src/scheduling/state.ts` does not exist yet.

### Step 2 — Calibration: bounded policy and benchmark record

Depends on Step 1.

**Changes:**

- `backend/src/main/java/com/artisyn/tournamentiq/schedule/domain/ScheduleExecutionPolicy.java` — define only the versioned finite-domain caps, deterministic candidate-attempt budget, and wall-clock safety deadline supplied to the pure domain.
- `backend/src/main/java/com/artisyn/tournamentiq/tournament/application/TournamentLockProperties.java` and `backend/src/main/resources/application.yml` — define and startup-validate the separate checked-in tournament-lock wait value.
- `backend/src/test/java/com/artisyn/tournamentiq/schedule/calibration/` — encode representative minimum, odd-team, typical, maximum, impossible, and adversarial configurations; use a test-scope reference CSP with the approved deterministic ordering to measure attempt bounds and a direct PostgreSQL/JDBC contention probe to measure lock timeout before the production generator or lock adapter is implemented.
- `docs/Stories/[TQ-001] Constraint-Based Round-Robin Schedule Generation/impl/calibration.md` — record the complete corpus, concrete values, rationale, deterministic attempt counts, elapsed observations, lock measurements, and pass threshold. Steps 3 onward treat these values as fixed; any required change reopens Plan rather than silently recalibrating.

**Verification:**

> Run: `cd backend && JAVA_HOME=$(/usr/libexec/java_home -v 21) ./mvnw -B -ntp -Dtest=SchedulingCalibrationTest test`
> Expected: the complete reference-search and PostgreSQL lock corpus passes; every quantitative limit and measured result is fixed in `calibration.md` before Step 3; configurations above a cap are rejected deterministically; lock wait stays within the documented tolerance.

### Step 3 — API domain: normalization, fixtures, candidates, and capacity

Depends on Step 2.

**Changes:**

- `backend/src/main/java/com/artisyn/tournamentiq/schedule/domain/` — add immutable scheduling configuration, resolved playing windows, canonical UUID/fixture keys, proposed matches, exact Berger/circle enumeration, finite whole-minute candidates, PostgreSQL-microsecond normalization, and the aggregate field-capacity lower bound.
- Keep every new type free of Spring, JPA, persistence entities, and environment access; use one explicit `ZoneId` and reject ambiguous or nonexistent local boundaries.

**Verification:**

> Run: `cd backend && JAVA_HOME=$(/usr/libexec/java_home -v 21) ./mvnw -B -ntp -Dtest='RoundRobinFixturesTest,SchedulingConfigurationTest,ScheduleCapacityTest' test`
> Expected: tests for `AC-1`, `AC-5`, and `AC-6` pass, including 2–12 team counts, DST rejection, candidate ordering, caps, and both capacity-formula branches.

### Step 4 — API domain: deterministic bounded CSP placement

Depends on Step 3.

**Changes:**

- `backend/src/main/java/com/artisyn/tournamentiq/schedule/domain/ConstraintScheduleGenerator.java` and focused collaborators — implement stable MRV fixture selection, canonical candidate order, forward checking, reversible assignment, end-to-start team rest, five-minute field turnaround, deterministic work accounting, and a separate wall-clock safety signal.
- `backend/src/test/java/com/artisyn/tournamentiq/schedule/domain/SchedulingCalibrationTest.java` — replay the frozen corpus against the production engine and fail on any attempt-count or pass-threshold regression; do not alter the Step 2 policy during implementation.

**Verification:**

> Run: `cd backend && JAVA_HOME=$(/usr/libexec/java_home -v 21) ./mvnw -B -ntp -Dtest='ConstraintScheduleGeneratorTest,SchedulingCalibrationTest' test`
> Expected: `AC-2`, `AC-3`, and `AC-7` pass; repeated inputs have identical output and attempt counts, root exhaustion and attempt exhaustion remain distinct, and an injected safety stop is internal failure.

### Step 5 — API domain: independent validation and failure model

Depends on Step 3; may proceed independently of Step 4.

**Changes:**

- `backend/src/main/java/com/artisyn/tournamentiq/schedule/domain/ScheduleValidator.java` and validation value types — rebuild expected fixture multisets and separately sorted team/field timelines from each complete untrusted proposal without using generator predicates or search state.
- `backend/src/main/java/com/artisyn/tournamentiq/schedule/domain/ScheduleFailure.java` — represent approved generation, validation, state-conflict, and internal outcomes with stable codes, reasons, and canonically ordered structured violations.

**Verification:**

> Run: `cd backend && JAVA_HOME=$(/usr/libexec/java_home -v 21) ./mvnw -B -ntp -Dtest='ScheduleValidatorTest,ScheduleFailureTest' test`
> Expected: `AC-4`, `AC-7`, and `AC-8` pass; arbitrary proposal permutations are byte-equivalent and every predecessor/successor and violation-code mutation is detected.

### Step 6 — API application: side-effect-free preview

Depends on Steps 4 and 5.

**Changes:**

- `backend/src/main/java/com/artisyn/tournamentiq/schedule/application/SchedulePreviewService.java` and application models — load tournament-scoped teams, fields, and matches; reject nonempty schedules before generation; normalize, generate, independently validate, and return values without persistence.
- `backend/src/main/java/com/artisyn/tournamentiq/{team,field,match}/persistence/*Repository.java` — add only the tournament-scoped reads needed to build a complete immutable preview input.

**Verification:**

> Run: `cd backend && JAVA_HOME=$(/usr/libexec/java_home -v 21) ./mvnw -B -ntp -Dtest=SchedulePreviewServiceIntegrationTest test`
> Expected: the preview application cases for `AC-9` and `AC-10` pass, including unchanged match-row counts and existing-match rejection before the generator is invoked.

### Step 7 — API boundary: preview REST and Problem Details

Depends on Step 6.

**Changes:**

- `backend/src/main/java/com/artisyn/tournamentiq/schedule/api/GeneratedScheduleController.java` and request/response records — add `POST /schedule/preview`, preserving complete configuration, team snapshot, proposal, and ordered validation data; define the additive save request/response shapes without exposing the save route until its service exists.
- `backend/src/main/java/com/artisyn/tournamentiq/shared/api/ApiErrors.java` — map stable scheduling outcomes to the approved `400`, `409`, `422`, and sanitized `500` Problem Details while retaining existing errors.

**Verification:**

> Run: `cd backend && JAVA_HOME=$(/usr/libexec/java_home -v 21) ./mvnw -B -ntp -Dtest='GeneratedScheduleApiIntegrationTest#preview*,GeneratedScheduleApiIntegrationTest#maps*' test`
> Expected: `AC-9`, `AC-10`, and `AC-14` preview/error contracts pass, including repeated ordered violations and sanitized internal failures.

### Step 8 — API persistence: atomic save and tournament-first locking

Depends on Steps 5 and 7.

**Changes:**

- `backend/src/main/java/com/artisyn/tournamentiq/schedule/application/ScheduleSaveService.java` — in one outer transaction, acquire the tournament lock, reload teams/selected fields/matches, compare submitted state, independently validate, batch-insert existing match entities, flush, and return the persisted schedule.
- `backend/src/main/java/com/artisyn/tournamentiq/schedule/api/GeneratedScheduleController.java` — connect `POST /schedule` to the completed save service and return `201 Created` only after commit.
- `backend/src/main/java/com/artisyn/tournamentiq/tournament/{application,persistence}/` — provide the shared pessimistic tournament-row lock with the calibrated wait bound and stable timeout/deadlock translation.
- `backend/src/main/java/com/artisyn/tournamentiq/{match,team,field}/application/` — make manual match creation and relevant registrations acquire the same tournament lock before scoped reads or writes without changing their external contracts.
- `backend/src/main/java/com/artisyn/tournamentiq/match/persistence/MatchRepository.java` — add empty-schedule checks and complete batch persistence support using the existing match table.
- `backend/src/test/java/com/artisyn/tournamentiq/schedule/domain/SchedulingCalibrationTest.java` — verify the production lock adapter against the frozen Step 2 timeout and tolerance without recalibrating it.

**Verification:**

> Run: `cd backend && JAVA_HOME=$(/usr/libexec/java_home -v 21) ./mvnw -B -ntp -Dtest='GeneratedScheduleApiIntegrationTest,ScheduleConcurrencyIntegrationTest,TournamentApiIntegrationTest' test`
> Expected: `AC-11` through `AC-14`, `AC-16`, and the lock portion of `AC-18` pass; successful schedules commit completely, injected failure rolls back all rows, and every competing writer observes tournament-first serialization.

### Step 9 — Web boundary: typed preview/save client and errors

Depends on Steps 7 and 8.

**Changes:**

- `frontend/src/api.ts` — add normalized configuration, preview proposal, validation violation, outcome code/reason, preview, and generated-save types and calls; preserve repeated ordered violations instead of collapsing them into field keys.
- `frontend/src/dates.ts` — add only the local date/time defaults and explicit IANA-zone helpers needed by the configuration form while keeping persisted schedule display browser-local.
- `frontend/src/scheduling/state.ts` — implement the pure configure/preview/save/conflict state model, including proposal invalidation, repeated violations, duplicate-action guards, and the required workspace-reload state after `409`.

**Verification:**

> Run: `cd frontend && npm test && npm run build`
> Expected: Node state tests and TypeScript/Vite succeed with the additive API contract; code/reason plus repeated violations remain available and every pure state transition in `AC-15` passes.

### Step 10 — Web application: configure, preview, and explicit save

Depends on Step 9.

**Changes:**

- `frontend/src/components/ScheduleGenerator.tsx` — add the English-language configuration form, loading/invalid/exhausted/conflict states, canonical preview table, complete repeated violation list, and explicit save action.
- `frontend/src/App.tsx` and `frontend/src/components/WorkspaceViews.tsx` — integrate generation only for eligible tournament workspaces, invalidate preview when configuration changes, refresh persisted schedule after save, and on `409` clear the proposal, reload the workspace, and block another preview until reload succeeds while preserving manual match entry.
- `frontend/src/styles.css` — extend the existing responsive visual language for generation controls, preview, feedback, disabled actions, and conflict recovery.

**Verification:**

> Run: `cd frontend && npm test && npm run build`
> Expected: Node state tests plus TypeScript and Vite succeed.
>
> Open: `http://localhost:3000` after `docker compose up --build`; select an empty tournament, generate a preview, edit one input and confirm Save disables, regenerate and save, then confirm the persisted schedule appears. Also trigger a configuration error and a state conflict and confirm the actionable code-specific states preserve all repeated violations, clear the stale proposal, reload tournament state, and prevent another preview until the reload succeeds.

Run each step's verification before its dependants. The Test phase reruns the full Java 21 Maven suite, frontend build, manifest/schema/topology checks, deterministic maximum-bound replay, concurrency suite, and three-container browser acceptance flow for `AC-1` through `AC-19`.
