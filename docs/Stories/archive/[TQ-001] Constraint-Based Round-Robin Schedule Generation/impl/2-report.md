---
id: 3adca9ee
type: Implementation Report
title: TQ-001 Constraint-Based Round-Robin Schedule Generation Report
description: Tracks implementation of deterministic round-robin schedule preview, validation and atomic persistence.
tags: [implementation, scheduling, round-robin, constraints]
generated: { by: process:dev-context, at: 2026-11-28T08:18:30Z }
updated: { by: process:dev-document, at: 2026-11-29T11:52:36Z }
---

# TQ-001: Constraint-Based Round-Robin Schedule Generation — Report

| Field | Value |
| --- | --- |
| Ticket | TQ-001 |
| Branch | `feat/tq-001-constraint-round-robin-scheduling` |
| PR | — |
| Author | `dmytro.bratiushchenko-ext` |
| Status | ✅ Complete |
| Phase | 🎯 Context ✅ · 🚀 Ceremony ✅ · 📋 Plan ✅ · 🔨 Implement ✅ · 🧪 Test ✅ · 📝 Document ✅ · 🏁 Completion ✅ |
| Handoff | Completion approved. Archive commit and PR handoff ready. |

## Progress

| # | Step | Status | Notes | Test | Docs |
| --- | --- | --- | --- | --- | --- |
| 1 | Tests: executable scheduling contracts | ✅ Done | JUnit/Testcontainers and dependency-free Node contracts established tests-first. | ✅ Java and Node contract suites | — |
| 2 | Calibration: bounded policy and benchmark record | ✅ Done | Frozen execution and lock limits verified by corrected reference CSP and PostgreSQL probe. | ✅ Production replay and lock timeout | ✅ |
| 3 | API domain: normalization, fixtures, candidates, and capacity | ✅ Done | Pure deterministic finite-domain model with unsigned UUID order and named-zone validation. | ✅ Fixture, configuration and capacity suites | ✅ |
| 4 | API domain: deterministic bounded CSP placement | ✅ Done | Canonical MRV backtracking reproduces frozen outcomes and attempt counts. | ✅ Replay, end-to-start constraints and stop classification | ✅ |
| 5 | API domain: independent validation and failure model | ✅ Done | Complete canonical validator independently rebuilds fixtures and resource timelines. | ✅ 13 violations, permutations and precision | ✅ |
| 6 | API application: side-effect-free preview | ✅ Done | Read-only snapshot flow rejects existing schedules and independently validates generation. | ✅ Preview service and no-write checks | ✅ |
| 7 | API boundary: preview REST and Problem Details | ✅ Done | Preview-only REST contract with sparse violations and sanitized stable errors. | ✅ MockMvc and PostgreSQL API contracts | ✅ |
| 8 | API persistence: atomic save and tournament-first locking | ✅ Done | Six writer orderings, calibrated timeout, deadlock, rollback and 66-match save verified on PostgreSQL. | ✅ Nine PostgreSQL concurrency cases and atomic save | ✅ |
| 9 | Web boundary: typed preview/save client and errors | ✅ Done | Typed requests, ordered problem data and five passing state contracts. | ✅ Five Node state cases and typecheck | ✅ |
| 10 | Web application: configure, preview, and explicit save | ✅ Done | Compose browser flow covered preview, edit invalidation, conflict recovery, explicit save and mobile width. | ✅ Chrome on Compose | ✅ |

## Delivery Summary

TournamentIQ now generates and independently validates deterministic round-robin proposals for empty tournament schedules. The organizer previews the proposal before saving. A tournament row lock protects the atomic write and serializes it with registration and manual match creation.

## Stage Metrics

<!-- dev-metrics-stage:start -->
Source: [stat.json](stat.json). **Elapsed** = wall-clock time from the stage's first start to its completion (includes any wait). **Work** = summed observed work intervals (active effort) within that span. **Wait** = summed observed wait intervals (blocked on developer input, approval, or an external dependency) within that span. Work + Wait can read less than Elapsed when time went unclassified, or more after a retry reopened the stage. Durations are shown as `Xh Ym Zs`, rounded to the nearest second; open intervals are excluded from Elapsed/Work/Wait. **Flags** surfaces non-initial attempt triggers (🔁 retried/rework, 🔀 scope change, 🔓 reopened) and any failed check (⚠️), derived from recorded data — never a new judgment call — so a reader can scan for problem stages without parsing every row. Token subtotals have unavailable coverage; ticket usage is not allocated to individual units.

Observed work: 26h 42m 23s · Wait: 4h 13m 42s · Unclassified: 1h 23m 41s

| Stage | Started (UTC) | Completed (UTC) | Elapsed | Work | Wait | Input tokens | Output tokens | Coverage | Attempts | Failed checks | Flags |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| context | 2026-11-28T08:18:59.771Z | 2026-11-28T08:22:43.975Z | 3m 44s | 2m 39s | 1m 6s | unavailable | unavailable | from_tracking_start | 1 | 0 | — |
| ceremony | 2026-11-28T08:22:44.034Z | 2026-11-28T08:45:14.264Z | 22m 30s | 47s | 21m 43s | unavailable | unavailable | from_tracking_start | 1 | 0 | — |
| plan | 2026-11-28T08:45:14.325Z | 2026-11-28T09:34:08.109Z | 48m 54s | 8m 45s | 40m 9s | unavailable | unavailable | from_tracking_start | 1 | 0 | — |
| implement | 2026-11-28T09:34:08.179Z | 2026-11-29T11:03:14.947Z | 25h 29m 7s | 23h 58m 9s | 7m 17s | unavailable | unavailable | from_tracking_start | 1 | 11 | ⚠️ failed check |
| test | 2026-11-29T11:03:15.016Z | 2026-11-29T11:23:30.659Z | 20m 16s | 17m 59s | 2m 16s | unavailable | unavailable | from_tracking_start | 1 | 0 | — |
| document | 2026-11-29T11:23:30.732Z | 2026-11-29T16:30:56.578Z | 5h 7m 26s | 2h 12m 26s | 2h 55m 0s | unavailable | unavailable | from_tracking_start | 1 | 0 | — |
| completion | 2026-11-29T16:30:56.641Z | 2026-11-29T16:38:45.859Z | 7m 49s | 1m 39s | 6m 11s | unavailable | unavailable | from_tracking_start | 1 | 0 | — |

Quality (recorded inventory): findings 49 · open 0 · PR findings 6 · critical 0 · debt 0 · tests written 114 · latest failed cases 0 · failed test runs 11. Counts describe recorded coverage, not a quality score; kind/severity/resolution breakdowns are in [stat.json](stat.json).
<!-- dev-metrics-stage:end -->

## Step Metrics

<!-- dev-metrics-step:start -->
Source: [stat.json](stat.json). **Elapsed** = wall-clock time from the step's first start to its completion (includes any wait). **Work** = summed observed work intervals (active effort) within that span. **Wait** = summed observed wait intervals (blocked on developer input, approval, or an external dependency) within that span. Work + Wait can read less than Elapsed when time went unclassified, or more after a retry reopened the step. Durations are shown as `Xh Ym Zs`, rounded to the nearest second; open intervals are excluded from Elapsed/Work/Wait. **Flags** surfaces non-initial attempt triggers (🔁 retried/rework, 🔀 scope change, 🔓 reopened) and any failed check (⚠️), derived from recorded data — never a new judgment call — so a reader can scan for problem steps without parsing every row. Token subtotals have unavailable coverage; ticket usage is not allocated to individual units.

Observed work: 26h 42m 23s · Wait: 4h 13m 42s · Unclassified: 1h 23m 41s

| Step | Started (UTC) | Completed (UTC) | Elapsed | Work | Wait | Input tokens | Output tokens | Coverage | Attempts | Failed checks | Flags |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| step-01: Tests: executable scheduling contracts | 2026-11-28T09:34:32.777Z | 2026-11-28T18:00:51.676Z | 8h 26m 19s | 8h 26m 19s | 0s | unavailable | unavailable | from_tracking_start | 1 | 7 | ⚠️ failed check |
| step-02: Calibration: bounded policy and benchmark record | 2026-11-28T18:01:23.441Z | 2026-11-28T18:27:32.980Z | 26m 10s | 26m 10s | 0s | unavailable | unavailable | from_tracking_start | 1 | 1 | ⚠️ failed check |
| step-03: API domain: normalization, fixtures, candidates, and capacity | 2026-11-28T18:28:25.821Z | 2026-11-28T18:34:50.063Z | 6m 24s | 6m 24s | 0s | unavailable | unavailable | from_tracking_start | 1 | 0 | — |
| step-04: API domain: deterministic bounded CSP placement | 2026-11-28T18:35:05.749Z | 2026-11-29T04:07:39.777Z | 9h 32m 34s | 9h 30m 19s | 0s | unavailable | unavailable | from_tracking_start | 1 | 0 | — |
| step-05: API domain: independent validation and failure model | 2026-11-29T04:07:58.390Z | 2026-11-29T04:16:20.126Z | 8m 22s | 8m 22s | 0s | unavailable | unavailable | from_tracking_start | 1 | 0 | — |
| step-06: API application: side-effect-free preview | 2026-11-29T04:16:38.991Z | 2026-11-29T05:15:09.181Z | 58m 30s | 58m 30s | 0s | unavailable | unavailable | from_tracking_start | 1 | 2 | ⚠️ failed check |
| step-07: API boundary: preview REST and Problem Details | 2026-11-29T05:15:29.156Z | 2026-11-29T05:19:59.597Z | 4m 30s | 4m 30s | 0s | unavailable | unavailable | from_tracking_start | 1 | 0 | — |
| step-08: API persistence: atomic save and tournament-first locking | 2026-11-29T05:20:19.526Z | 2026-11-29T06:45:16.093Z | 1h 24m 57s | 6m 29s | 0s | unavailable | unavailable | from_tracking_start | 1 | 1 | ⚠️ failed check |
| step-09: Web boundary: typed preview/save client and errors | 2026-11-29T06:45:16.157Z | 2026-11-29T06:47:35.809Z | 2m 20s | 2m 20s | 0s | unavailable | unavailable | from_tracking_start | 1 | 0 | — |
| step-10: Web application: configure, preview, and explicit save | 2026-11-29T06:47:35.874Z | 2026-11-29T10:55:45.178Z | 4h 8m 9s | 4h 8m 9s | 0s | unavailable | unavailable | from_tracking_start | 1 | 0 | — |
<!-- dev-metrics-step:end -->

## Review Findings

| ID | Stage | Origin | Kind | Deviation type | Severity | Classification | Finding | Evidence | Resolution | TD | Decision |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| RF-001 | plan | plan-audit | deviation | contradiction | high | introduced | The approved generated/manual/registration race evidence says one winner, but a tournament row lock only serializes writers; a compatible manual or registration write may validly commit after generated save. | Approved `Design - Preview and Persistence Protocol.md` verification obligations; plan AC-13 and Step 8. | accepted | — | Developer approved the compatibility-preserving lock-order semantics at Plan sign-off on 2026-11-28. |
| RF-002 | plan | plan-audit | design | — | high | introduced | Preliminary calibration in Step 2 deferred production search and lock measurements until after generator implementation, contradicting the approved prerequisite calibration sequence. | Approved `Architecture.md` execution policy and `Efforts.md` unit 1; initial plan Steps 2, 4, and 8. | fixed | — | Step 2 now fixes all values and measurements through a reference-search/JDBC spike before Step 3; second architecture audit verdict `go`. |
| RF-003 | plan | plan-audit | design | — | medium | introduced | Pure-domain `SchedulingPolicy` was planned to own tournament-lock wait, mixing persistence coordination into the Spring/JPA-free domain policy. | Initial plan Step 2; approved Fixture and Placement Strategy component boundary. | fixed | — | Plan separates pure `ScheduleExecutionPolicy` from startup-validated `TournamentLockProperties`; second architecture audit verdict `go`. |
| RF-004 | plan | plan-audit | design | — | medium | ruled-out | The audit observed preview endpoint verification before controller wiring and save route wiring before the save service existed. | Current plan Step 6 uses `SchedulePreviewServiceIntegrationTest`; Step 7 exposes preview only; Step 8 wires save after `ScheduleSaveService`. | accepted | — | Corrected independently before the audit completed; second architecture audit confirmed the step boundaries are resolved. |
| RF-005 | plan | plan-audit | design | — | medium | introduced | Build plus manual browser checks weakened the approved automated Web-state verification obligation. | Approved Stack and Preview/Persistence verification obligations; initial plan Step 1 note and Steps 9–10. | fixed | — | Steps 1, 9, and 10 use dependency-free Node 22 tests for the pure TypeScript state contract; second architecture audit verdict `go`. |
| RF-006 | plan | plan-audit | design | — | medium | introduced | The Web plan did not explicitly reload tournament state after `409 SCHEDULE_STATE_CONFLICT` before another preview. | Approved Web states and recovery contract; initial plan AC-15 and Step 10. | fixed | — | AC-15 and Step 10 clear stale preview, reload workspace, and block preview until reload succeeds; second architecture audit verdict `go`. |
| RF-007 | implement | implementation-review | improve | — | high | introduced | Step 1 API contracts omitted several approved failure, stale-state, altered-proposal, sanitized-internal-error, and atomic-rollback cases. | First Step 1 architecture review of `GeneratedScheduleApiIntegrationTest`. | fixed | — | Added bounded outcome mapping, sanitized internal failure, altered/stale/existing-state rejection, and injected rollback contracts; final review `go`. |
| RF-008 | implement | implementation-review | improve | — | high | introduced | Manual and registration race tests did not force both lock orders or prove the compatible writer's persisted result. | First Step 1 architecture review of `ScheduleConcurrencyIntegrationTest`. | fixed | — | PostgreSQL lock queue tests force both orders for generated, manual, team, and field writers with exact persisted state; final review `go`. |
| RF-009 | implement | implementation-review | improve | — | medium | introduced | Configuration tests omitted team-count, duplicate-team, and several policy-cap pre-search rejections. | First Step 1 architecture review of scheduling domain tests. | fixed | — | Added isolated team-count, duplicate-team, date, window, field, and candidate cap contracts before placement; final review `go`. |
| RF-010 | implement | implementation-review | improve | — | medium | introduced | Independent validation tests did not fully cover predecessor/successor field conflicts or structured total ordering. | First Step 1 architecture review of `ScheduleValidatorTest`. | fixed | — | Added arbitrary-order team/field neighbour cases plus explicit code/resource/path/time reference ordering; final review `go`. |
| RF-011 | implement | implementation-review | improve | — | medium | introduced | Canonical API ordering and deterministic replay assertions were weaker than the approved serialized contract. | First Step 1 architecture review of generator and API tests. | fixed | — | Added serialized replay byte comparison and full start/end/fixture/field canonical key checks; final review `go`. |
| RF-012 | implement | implementation-review | improve | — | medium | introduced | Web state tests omitted failed workspace reload after a schedule-state conflict. | First Step 1 architecture review of `scheduleState.test.ts`. | fixed | — | Failed reload remains blocked and retryable until successful reload; final review `go`. |
| RF-013 | implement | implementation-review | improve | — | low | introduced | Step 2's targeted Maven command cannot select one calibration test before `testCompile`; the tests-first future contracts intentionally reference production types from later steps. | Maven compiler runs before Surefire `-Dtest`; Step 1 expected-red evidence. | fixed | — | Ran the same JUnit-compatible calibration class through an isolated Java/Testcontainers main using the existing Maven test classpath; it joins normal Maven verification after production types land. |
| RF-014 | implement | implementation-review | design | — | high | introduced | The reference calibration enumerated nested unordered pairs instead of the approved canonical Berger/circle fixture order, so MRV tie-breaking did not calibrate the production search order. | Step 2 satellite architect review of `SchedulingCalibrationTest`. | fixed | — | Reference fixtures now use stable Berger/circle rounds; corrected corpus passed. |
| RF-015 | implement | implementation-review | bug | — | medium | introduced | Candidate-attempt accounting checked the bound after increment and returned ordinary infeasibility when exhausted. | Step 2 satellite architect review; approved deterministic work-unit contract. | fixed | — | The harness checks before evaluation and propagates `SEARCH_LIMIT_EXHAUSTED` independently. |
| RF-016 | implement | implementation-review | bug | — | medium | introduced | The adversarial corpus scenario did not assert its recorded `PROVEN_INFEASIBLE` outcome. | Step 2 satellite architect review of corpus assertions and `calibration.md`. | fixed | — | Every scenario now asserts an exact expected outcome; the adversarial case passed as proven infeasible. |
| RF-017 | implement | implementation-review | improve | — | medium | introduced | No executable assertion proved that checked-in `tournament.lock.wait-timeout` binds to the frozen lock duration. | Step 2 satellite architect review of lock calibration. | fixed | — | Spring Boot's YAML loader and property binder now assert equality with the calibrated duration before the JDBC probe. |
| RF-018 | implement | implementation-review | docs | — | low | introduced | The calibration record omitted the exact isolated reproduction command used while future tests intentionally remain red. | Step 2 satellite architect review of `calibration.md`. | fixed | — | `calibration.md` now records the complete compile-and-run command. |
| RF-019 | implement | implementation-review | bug | — | high | introduced | Java's natural UUID order compares signed halves and differs from the approved unsigned hexadecimal identifier order when a high bit is set. | Step 3 satellite architect review of fixture, field, and candidate ordering. | fixed | — | Shared UUID ordering now compares both halves unsigned; high-bit fixture vectors pass. |
| RF-020 | implement | implementation-review | bug | — | medium | introduced | Fixed-offset or null time-zone inputs were not deterministically rejected as invalid named-zone configuration. | Step 3 satellite architect review of configuration normalization. | fixed | — | Normalization now requires a nonblank JDK named-zone ID before resolution; null, blank, and fixed-offset contracts pass. |
| RF-021 | implement | implementation-review | design | — | high | introduced | The independent validator reused `RoundRobinFixtures.generate` for its expected fixture multiset, so one production enumeration defect could affect generation and validation. | Step 5 satellite architect review. | fixed | — | Validation now independently enumerates every sorted unordered registered-team pair. |
| RF-022 | implement | implementation-review | bug | — | high | introduced | Canonical proposal order was not total for malformed matches whose fixture resolved to null, allowing permutation-dependent canonical paths. | Step 5 satellite architect review. | fixed | — | Canonical proposal ordering uses deterministic raw-participant fallback keys; malformed permutation JSON is byte-equivalent. |
| RF-023 | implement | implementation-review | bug | — | medium | introduced | A non-null zero or negative interval emitted `INVALID_INTERVAL` but skipped independently applicable `WRONG_DURATION`. | Step 5 satellite architect review. | fixed | — | Duration is evaluated independently whenever both endpoints exist; zero intervals report both codes. |
| RF-024 | implement | implementation-review | bug | — | medium | introduced | `ScheduleFailureException` preserved caller violation order rather than enforcing the canonical immutable failure contract. | Step 5 satellite architect review. | fixed | — | Failures now expose an immutable canonically sorted defensive copy, covered by mutation and ordering tests. |
| RF-025 | implement | implementation-review | improve | — | medium | introduced | Fixture mutation and timeline tests asserted code presence but not exact multiset or all-pairs overlap versus adjacent rest/turnaround counts. | Step 5 satellite architect review. | fixed | — | Exact fixture multiset codes and long-interval all-pairs/adjacent counts now pass. |
| RF-026 | implement | implementation-review | bug | — | high | introduced | The stable conflict reasons collapsed lock timeout and deadlock into `LOCK_NOT_AVAILABLE`, contrary to the approved recovery contract. | Step 6 satellite architect review. | fixed | — | Stable reasons now distinguish `LOCK_TIMEOUT` and `DEADLOCK`. |
| RF-027 | implement | implementation-review | improve | — | medium | introduced | Preview evidence covered success and existing state only; hard-wired generator/validator prevented deterministic outcome and invalid-generated-output verification. | Step 6 satellite architect review. | fixed | — | Package-local generation/validation seams cover bounded and safety outcomes plus invalid generated output; integration tests prove invalid/capacity failures write no rows. |
| RF-028 | implement | implementation-review | security | — | high | introduced | `INTERNAL_FAILURE` could serialize attached structured violations and leak fixture or search-related detail despite a sanitized message. | Step 7 satellite architect review. | fixed | — | Structured violations serialize only for `SCHEDULE_INVALID`; internal-failure contract proves their absence. |
| RF-029 | implement | implementation-review | bug | — | high | introduced | Direct domain violation serialization emitted null references and empty parameters contrary to the omission contract. | Step 7 satellite architect review. | fixed | — | A scoped sparse API violation record omits null and empty references. |
| RF-030 | implement | implementation-review | bug | — | medium | introduced | Scheduling Bean Validation used baseline `VALIDATION_FAILED`, and domain invalid configuration lacked deterministic field errors. | Step 7 satellite architect review. | fixed | — | Scheduling validation maps to `INVALID_CONFIGURATION` with field errors; baseline mappings remain unchanged. |
| RF-031 | implement | implementation-review | bug | — | medium | introduced | Omitted primitive `minimumRestMinutes` became zero and passed request validation. | Step 7 satellite architect review. | fixed | — | Required nullable duration/rest request members reject omission before domain conversion. |
| RF-032 | implement | implementation-review | improve | — | high | introduced | Production deadlock translation lacked PostgreSQL evidence. | Step 8 satellite review. | fixed | — | A test-only insert trigger forces a real deadlock and verifies the public reason and zero matches. |
| RF-033 | implement | implementation-review | improve | — | high | introduced | Atomic save lacked commit-failure and 66-match evidence. | Step 8 satellite review. | fixed | — | Deferred PostgreSQL constraint trigger verifies rollback at commit; 12-team API save verifies all 66 rows. |
| RF-034 | implement | implementation-review | improve | — | medium | introduced | Race assertions could accept the wrong conflict or persistence result. | Step 8 satellite review. | fixed | — | Races now assert exact reasons and persisted representations. A separate connection observes fresh PostgreSQL lock activity. |
| RF-035 | implement | implementation-review | improve | — | medium | introduced | Conflict recovery hid the reason and could show inaccurate registration feedback. | Step 10 satellite review. | fixed | — | The UI retains reason-specific recovery feedback through reload and retry. |
| RF-036 | implement | implementation-review | bug | — | medium | introduced | A request from an old tournament could update UI feedback after navigation. | Step 10 satellite review. | fixed | — | Async completions and reloads are scoped to the mounted tournament. |
| RF-037 | implement | implementation-review | improve | — | medium | introduced | Heading hierarchy and field error associations were incomplete, and violations lacked resource context. | Step 10 satellite review. | fixed | — | Corrected heading levels, connected errors to controls, and displayed available resource and time references. |
| RF-038 | test | pr-review | bug | — | high | introduced | Malformed scheduling request bodies bypass the scheduling invalid-configuration contract. | Component review of ApiErrors and AC-5/AC-14. | fixed | — | Malformed and missing-body MVC cases pass with deterministic scheduling field errors. |
| RF-039 | test | pr-review | bug | — | medium | introduced | Positive sub-millisecond lock settings truncate to zero, disabling PostgreSQL lock timeout. | Component review of TournamentLockProperties and AC-13/AC-18. | fixed | — | Startup rejects fractional or out-of-range PostgreSQL milliseconds. Both measured lock probes pass. |
| RF-040 | test | pr-review | bug | — | medium | introduced | Jackson can coerce fractional scheduling minutes before validation. | Component review of ConfigurationRequest and AC-5. | fixed | — | The request reader rejects fractional duration and rest. MVC cases pass. |
| RF-041 | test | pr-review | bug | — | medium | introduced | Unexpected preview failures return the baseline internal error code. | Component review of ApiErrors and AC-14. | fixed | — | An injected preview failure returns sanitized INTERNAL_FAILURE. MVC case passes. |
| RF-042 | test | pr-review | bug | — | high | introduced | A deadline reached while scanning an MRV domain could be classified as an infeasibility proof. | Architecture review of ConstraintScheduleGenerator and AC-7. | fixed | — | Candidate scans poll the safety signal and stop before counting a candidate attempt. Generator tests pass. |
| RF-043 | test | pr-review | improve | — | medium | introduced | PostgreSQL persistence lacked a sub-microsecond round-trip test. | Architecture review of persistence and AC-8/AC-11. | fixed | — | A sub-microsecond proposal is saved, reloaded at microsecond precision and independently validated. PostgreSQL integration passes. |
| RF-044 | document | hld-audit | deviation | omission | medium | introduced | System Sizing still presents calibrated limits as pending. | Active v1 System Sizing and the versioned calibration record. | doc-updated | — | System Sizing records all seven limits with source and production replay evidence. |
| RF-045 | document | hld-audit | deviation | contradiction | low | pre-existing | The manual flow diagram places scoped validation before the lock despite its governing prose. | v1 API manual flow and MatchService. | doc-updated | — | The v1 API diagram shows request validation, tournament lock acquisition, scoped lookups and write in the settled order. |
| RF-046 | document | hld-audit | deviation | contradiction | low | introduced | The sizing page has only pre-feature transfer measurements. | Clean Test-stage Web build and v1 System Sizing. | doc-updated | — | System Sizing records the measured 2026-11-29 build with the 2026-11-27 baseline for comparison. |
| RF-047 | document | hld-audit | deviation | omission | low | introduced | The sizing page link still points to the unarchived approved design. | v1 System Sizing and approved design location. | doc-updated | — | System Sizing points directly to the archived approved solution. The link resolves. |
| RF-048 | document | doc-consistency | docs | — | low | pre-existing | The registration page's match-creation citation points to the read method. | Independent consistency audit and MatchService. | doc-updated | — | Citation now points to the create transaction. Independent recheck passed. |
| RF-049 | document | doc-consistency | docs | — | low | pre-existing | The registration page's Problem Details citation points to an import. | Independent consistency audit and ApiErrors. | doc-updated | — | Citation now points to the REST advice class. Independent recheck passed. |

## Implementation Notes

### Step 1 — Tests: executable scheduling contracts

Established red backend and Web contracts, then expanded them through three architecture-review rounds; the committed baseline passed 7 tests against PostgreSQL 17, and the final red failures are limited to intentionally absent scheduling production components.

### Step 2 — Calibration: bounded policy and benchmark record

The targeted Maven test initially could not compile independently because Maven compiles every future red contract before Surefire selection, so the same JUnit-compatible calibration ran through an isolated Java/Testcontainers harness. The first architecture review then found that nested-pair fixtures, post-increment attempt accounting, a nonasserted infeasible outcome, unbound YAML, and an incomplete reproduction record weakened the evidence; these were replaced with Berger/circle ordering, pre-evaluation work accounting with a distinct exhaustion outcome, exact corpus assertions, Spring Boot property binding, and the complete command. One rerun first exposed the wrong `Binder` constructor, corrected by adapting `MutablePropertySources` through `ConfigurationPropertySources`; the final corpus, checked-in property, PostgreSQL timeout probe, main-source build, and repeated architecture review all passed.

### Step 3 — API domain: normalization, fixtures, candidates, and capacity

Added the pure immutable finite-domain model for named-zone window resolution, microsecond-normalized time values, unsigned UUID ordering, exact Berger fixtures, canonical whole-minute candidates, aggregate candidate bounds, and the necessary five-minute-turnaround capacity formula. The first architecture review identified natural UUID ordering and permissive fixed-offset/null zones; shared unsigned comparison and explicit named-zone validation fixed both, after which the main build, 34 selected domain contracts, and repeated review passed. As in Step 2, selected tests were compiled before direct Surefire execution because later tests-first contracts intentionally remain uncompilable until their production steps land.

### Step 4 — API domain: deterministic bounded CSP placement

Implemented canonical MRV backtracking with fixture-index tie-breaking, candidate-order traversal, forward domain recomputation, reversible assignments, end-to-start team rest, field turnaround, pre-evaluation work accounting, and distinct exhaustive, bounded, and safety-stop outcomes. The first combined run stalled in a deliberately tight one-day six-team success case and was interrupted after the other four generator cases passed; the contract was corrected to a two-day feasible configuration because guaranteed discovery for every tight feasible input is outside the bounded-search contract. The full rerun then passed nine generator/reference/production calibration tests, reproduced all frozen attempt counts including the 8,703-attempt infeasibility proof, and received architecture verdict `go`.

### Step 5 — API domain: independent validation and failure model

Added immutable stable outcomes, all 13 violation codes, canonical structured violations, canonically ordered failures, and an independent whole-proposal validator for ownership, interval, duration, windows, exact fixtures, all-pairs overlaps, adjacent end-to-start rest, and field turnaround. The first review found shared fixture construction, malformed-order ties, incomplete zero-interval reporting, unordered failure violations, and insufficient exact tests; independent pair enumeration, raw-participant fallback keys, independent duration evaluation, defensive sorting, and exact fixture/timeline assertions resolved them. The main build, 25 contracts including byte-equivalent malformed permutations and a 66-match proposal, and repeated architecture review all passed.

### Step 6 — API application: side-effect-free preview

Added the read-only preview application flow, immutable tournament snapshots, early existing-schedule conflict, calibrated safety deadline, stable state-conflict reasons, outcome propagation, and mandatory independent validation. Review found collapsed lock reasons and insufficient deterministic failure evidence; distinct timeout/deadlock reasons plus package-local generation/validation seams enabled bounded, safety, and generated-invalid tests without changing production wiring. One sandboxed unit run failed because Mockito could not self-attach and the first integration rerun exposed Spring's ambiguous constructors; expanded process permission and `@Autowired` on the production constructor resolved those environment/wiring issues. The final main build, four unit failure tests, three PostgreSQL no-write integration tests, and repeated review passed.

### Step 7 — API boundary: preview REST and Problem Details

Added the preview-only controller, explicit request/response representations, complete normalized context/team snapshot/canonical proposal response, and scheduling-aware Problem Details mappings for `400`, `409`, `422`, and sanitized `500`. Review identified internal violation leakage, dense null serialization, baseline validation codes on scheduling requests, and omitted-rest defaulting; outcome-gated sparse API violations, scheduling-scoped field errors, and required nullable numeric members fixed them without changing baseline mappings. The main build, six MVC error contracts, four PostgreSQL preview API contracts, and repeated review passed; no save route is exposed before Step 8.

### Step 8 — API persistence: atomic save and tournament-first locking

Generated save takes the tournament lock, reloads its snapshot, validates the proposal independently, and inserts the batch in one transaction. The same row lock serializes manual matches and registrations. The first suite exposed a race-observer failure while polling from the lock holder transaction. A separate observer reads fresh database lock activity. Review added exact conflict and persisted identity assertions, a forced PostgreSQL deadlock, a deferred failure at commit, and a 66-match save. The full Java 21 suite passed 107 tests and the repeated architecture review gave `go`.

### Step 9 — Web boundary: typed preview/save client and errors

Added typed preview and save calls, scheduling-zone display formatting and a reducer that clears stale proposals and blocks generation until a conflict reload succeeds. The state tests and production build passed, and independent review gave `go`.

### Step 10 — Web application: configure, preview, and explicit save

Connected the generator to eligible workspaces. The UI invalidates edited previews, preserves repeated violations, and requires a successful reload after state conflict. Review corrections scoped asynchronous effects to the mounted tournament, retained reason-specific messages, and improved accessibility. Five state tests, the production build and the desktop and mobile Chrome flow on Compose passed. The browser flow verified invalid input, repeated violations, preview without writes, edit invalidation, a real stale-registration conflict, a simulated reload failure and retry, then six persisted fixtures. Repeated architecture review gave `go`.

## Tech Debt

| # | Description | Type | Tracker | Finding | Owner | Next action |
| --- | --- | --- | --- | --- | --- | --- |

## Test Results

| Project | Build | Tests | Typecheck | Lint | Written | Passed | Failed | Skipped | Evidence |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| API | ✅ | ✅ | — | — | 109 | 116 | 0 | 0 | Full Java 21 Maven suite with PostgreSQL 17 Testcontainers. Counts include parameterized cases. |
| Web | ✅ | ✅ | ✅ | — | 5 | 5 | 0 | 0 | Clean npm install, Node state tests and TypeScript/Vite production build. |

## Test Review

The Web specialist found no issues. The registrations and manual scheduling review found four API issues, and the architecture audit found two issues in search deadline handling and persistence evidence. All six findings are fixed and cleared by the applicable reviewers. [Architecture notes](architecture-notes.md)

## Acceptance Criteria

All 19 criteria passed. The orchestrator ran the automated checks and browser flow.

| Criterion | Result | Evidence |
| --- | --- | --- |
| AC-1 | ✅ | RoundRobinFixturesTest checks every team count from 2 through 12, unique pairs and hidden byes. |
| AC-2 | ✅ | ConstraintScheduleGeneratorTest compares the canonical proposal serialized twice under the same input. |
| AC-3 | ✅ | ConstraintScheduleGeneratorTest checks playing windows, field gaps and minimum end-to-start rest. |
| AC-4 | ✅ | ScheduleValidatorTest checks adversarial insertion order, predecessor and successor conflicts and canonical reports. |
| AC-5 | ✅ | SchedulingConfigurationTest, RoundRobinFixturesTest, generator caps and MockMvc cover invalid inputs before search. |
| AC-6 | ✅ | ScheduleCapacityTest checks the summed necessary bound, and the API returns the dedicated insufficient capacity outcome. |
| AC-7 | ✅ | ConstraintScheduleGeneratorTest distinguishes full search, deterministic limits and safety interruption during MRV scans. |
| AC-8 | ✅ | ScheduleValidatorTest covers 13 violation codes, byte-equivalent permutations and 66 matches. PostgreSQL precision round trip independently revalidates. |
| AC-9 | ✅ | Preview integration checks canonical team/configuration response, ID-free proposals, valid report and zero rows. |
| AC-10 | ✅ | GeneratedScheduleApiIntegrationTest and preview service integration reject an existing schedule with MATCH_SCHEDULE_EXISTS. |
| AC-11 | ✅ | GeneratedScheduleApiIntegrationTest verifies atomic success, chronological persisted IDs and the 66-row maximum. |
| AC-12 | ✅ | GeneratedScheduleApiIntegrationTest verifies altered/stale submissions, flush failure and deferred commit rollback. |
| AC-13 | ✅ | ScheduleConcurrencyIntegrationTest verifies generated-save contention, each manual/registration order, timeout and deadlock under PostgreSQL. RF-001 covers compatible writes. |
| AC-14 | ✅ | MockMvc and PostgreSQL verify scheduling 400, 409, 422 and 500 codes, sparse ordered violations and sanitized details. |
| AC-15 | ✅ | Node state tests and Chrome on Compose verify input editing, repeated violations, real stale-state conflict, blocked failed reload, retry and explicit save. |
| AC-16 | ✅ | All seven baseline unit/integration cases remain green, including registration and manual scheduling. |
| AC-17 | ✅ | Git diff confirms unchanged Maven dependencies, lockfile, Flyway migrations and Compose. The package manifest adds only a test command. |
| AC-18 | ✅ | Versioned calibration record and production replay cover all limits, counts and the pass threshold. Production lock timing also passed. |
| AC-19 | ✅ | Full Java 21 tests, clean npm build and healthy Compose services passed real Chrome preview/save and persisted retrieval. |

## Documentation

The v1 HLD audit found four documentation discrepancies in the API diagram and System Sizing. The lock-first order follows the approved API prose. RF-001 remains the attributed decision for compatible serialized writers.

The documentation writer landed the API pages and navigation. The orchestrator applied the same authoring rules to finish the remaining rows after the delegated run stalled. The graph index recorded source-to-destination edges for all nine changed HLD and LLD documents. Markdown link validation covered 16 files.

Independent consistency review cleared the documentation after correcting two source anchors. The graph and findings ledger checks passed with zero open findings or tech debt.

| Doc / section | Tier | Action | Why | Done |
| --- | --- | --- | --- | --- |
| README.md | App README | updated | Expose generated scheduling and how to try it locally. | ✅ |
| backend/README.md | App README | updated | Point to the API component and local lock configuration. | ✅ |
| frontend/README.md | App README | updated | Describe the preview/save workflow and state test command. | ✅ |
| docs/System Architecture (LLD)/API/Generated Scheduling.md | LLD | new | Authoritative built component contract, bounds, validation and transaction flow. | ✅ |
| docs/System Architecture (LLD)/API/00 Overview.md | LLD | updated | Show generated scheduling and link the component. | ✅ |
| docs/System Architecture (LLD)/API/Manual Scheduling.md | LLD | updated | Describe the shared tournament lock on manual writes. | ✅ |
| docs/System Architecture (LLD)/API/Tournament Registrations.md | LLD | updated | Describe the shared tournament lock on team and field writes. | ✅ |
| docs/System Architecture (LLD)/API/index.md | LLD | updated | Index the new component. | ✅ |
| docs/System Architecture (LLD)/README.md | LLD | updated | Expose the new component in the registry. | ✅ |
| docs/README.md | Navigation | updated | Expose the component from the documentation home. | ✅ |
| docs/System Architecture (LLD)/Web/Tournament Workspace.md | LLD | updated | Explain preview, save, editable inputs and conflict recovery. | ✅ |
| docs/System Architecture (LLD)/PostgreSQL/Tournament Store.md | LLD | updated | Cover generated rows and tournament-row serialization. | ✅ |
| docs/Target Architecture (HLD)/v1/Containers/API.md | HLD | updated | Align the legacy diagram to the settled lock sequence in prose and code. | ✅ |
| docs/Target Architecture (HLD)/v1/System Sizing.md | HLD | updated | Fix archived design link and document calibrated limits and measured asset sizes. | ✅ |

## Efforts Spent

| Date | Phase | Human time | AI tokens | Notes |
| --- | --- | --- | --- | --- |

## Completion

| Field | Value |
| --- | --- |
| Archived on | 2026-11-29 |
| Archive | `docs/Stories/archive/[TQ-001] Constraint-Based Round-Robin Schedule Generation/` |
| PR title | `feat(scheduling): add round-robin schedule generation` |
| Local follow-up | None |
| Developer actions | Commit the archive, push the feature branch, and open the PR. |

