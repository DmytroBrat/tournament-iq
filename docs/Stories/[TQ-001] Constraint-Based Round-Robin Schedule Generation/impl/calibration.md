---
type: Implementation Calibration
title: TQ-001 Scheduling Execution and Lock Calibration
description: Freezes the finite-domain, deterministic-work, safety, and lock limits used by generated scheduling.
tags: [implementation, scheduling, calibration, constraints]
generated: { by: process:dev-implement, at: 2026-11-28T18:05:00Z }
updated: { by: process:dev-implement, at: 2026-11-28T18:05:00Z }
---

# TQ-001 — Scheduling Execution and Lock Calibration

This record fixes the implementation limits before production fixture placement begins. Later implementation replays this corpus but does not silently change these values.

## Frozen policy

| Limit | Value | Reason |
| --- | ---: | --- |
| Maximum inclusive date span | 14 days | Covers a two-week local tournament while bounding the whole-minute domain. |
| Maximum daily playing window | 960 minutes | Supports a 16-hour playing day without accepting an effectively unbounded window. |
| Maximum selected fields | 8 | Exceeds the local three-field demo while keeping candidate construction bounded. |
| Maximum aggregate fixture candidates | 1,000,000 | Admits the maximum-team reference scenario with headroom and rejects combinatorial input before search. |
| Deterministic candidate-attempt budget | 2,000,000 | Far exceeds the measured adversarial reference exhaustion while remaining a finite reproducible public bound. |
| Wall-clock safety deadline | 5 seconds | Operational protection only; reaching it is `INTERNAL_FAILURE`, never search exhaustion or infeasibility. |
| Tournament lock wait | 2 seconds | Bounds organizer write contention while allowing ordinary local transactions to finish. |
| Reference-corpus pass threshold | Less than 5 seconds per scenario | Keeps every supported reference case below the operational safety deadline on the local development stack. |

The scheduling execution limits live in `ScheduleExecutionPolicy.CALIBRATED`. The independent persistence value lives in `TournamentLockProperties.CALIBRATED_WAIT_TIMEOUT` and the checked-in `tournament.lock.wait-timeout` configuration. Unsupported non-positive values fail construction or application binding.

## Corpus and results

Measured on 2026-11-28 with Java 21.0.9, PostgreSQL 17 Testcontainers, Docker Desktop 29.1.3, and the approved deterministic reference CSP ordering. Candidate cardinality is fixtures multiplied by whole-minute start/field candidates. Attempt counts exclude MRV domain scans and count only tried candidates, matching the production work-unit contract.

| Scenario | Shape | Candidates | Attempts | Result | Elapsed |
| --- | --- | ---: | ---: | --- | ---: |
| Minimum | 2 teams, 1 day, 120-minute window, 1 field, 60-minute match, 0 rest | 61 | 1 | Feasible | 9 ms |
| Odd | 5 teams, 1 day, 600-minute window, 2 fields, 60-minute match, 30-minute rest | 10,820 | 10 | Feasible | 4 ms |
| Typical | 8 teams, 2 days, 600-minute window, 3 fields, 60-minute match, 30-minute rest | 90,888 | 28 | Feasible | 27 ms |
| Maximum-team reference | 12 teams, 2 days, 960-minute window, 4 fields, 60-minute match, 30-minute rest | 475,728 | 66 | Feasible | 527 ms |
| Adversarial | 4 teams, 1 day, 390-minute window, 1 field, 60-minute match, 180-minute rest | 1,986 | 8,703 | Proven infeasible | 18 ms |

All candidate counts remain below 1,000,000, all attempts remain below 2,000,000, and every scenario completes below 5 seconds. The production engine must reproduce the deterministic result classifications and stay within these frozen bounds; differences reopen planning rather than changing the policy implicitly.

## Lock measurement

A direct JDBC probe held the tournament-equivalent row on one PostgreSQL 17 connection and attempted `SELECT ... FOR UPDATE` from another connection with `lock_timeout = '2000ms'`.

| Configured | Observed | SQL state | Tolerance | Result |
| ---: | ---: | --- | --- | --- |
| 2,000 ms | 2,009 ms | `55P03` | 1,750–3,000 ms | Pass |

The application does not retry lock timeouts inside one request. The persistence adapter maps PostgreSQL lock timeout or deadlock to `409 SCHEDULE_STATE_CONFLICT`; the Web reloads state before a new organizer action.

## Reproduction

`SchedulingCalibrationTest` is both a JUnit contract and an isolated `main` harness. During tests-first Step 1, the future contract sources intentionally do not compile until their production types exist, and Maven compiles all test sources before applying `-Dtest`. Step 2 therefore compiled and ran only the calibration class plus its two production policy records using the existing Maven test classpath. Once Steps 3–8 provide the scheduling components, the normal Maven suite runs the same calibration class without the isolation route.

From the repository root, the exact isolated reproduction command is:

```bash
JAVA_HOME="$(/usr/libexec/java_home -v 21)" backend/mvnw -q -f backend/pom.xml dependency:build-classpath -Dmdep.outputFile=/tmp/tq001-calibration-classpath.txt -DincludeScope=test
mkdir -p /tmp/tq001-calibration-classes
CALIBRATION_CP="$(tr -d '\n' </tmp/tq001-calibration-classpath.txt)"
"$(/usr/libexec/java_home -v 21)/bin/javac" --release 21 -cp "$CALIBRATION_CP" -d /tmp/tq001-calibration-classes backend/src/main/java/com/artisyn/tournamentiq/schedule/domain/ScheduleExecutionPolicy.java backend/src/main/java/com/artisyn/tournamentiq/tournament/application/TournamentLockProperties.java backend/src/test/java/com/artisyn/tournamentiq/schedule/domain/SchedulingCalibrationTest.java
"$(/usr/libexec/java_home -v 21)/bin/java" -cp "/tmp/tq001-calibration-classes:backend/src/main/resources:$CALIBRATION_CP" com.artisyn.tournamentiq.schedule.domain.SchedulingCalibrationTest
```
