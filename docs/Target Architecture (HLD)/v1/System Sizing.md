---
id: 79bf09c2
type: System Sizing
title: TournamentIQ local sizing
description: Quantify the seeded workspace baseline and generated-scheduling planning bounds for the local demo.
tags: [hld, sizing, demo]
generated: { by: artisyn-harness/4.2, at: 2026-11-26T15:57:16Z }
updated: { by: process:dev-document, at: 2026-11-29T13:31:03Z }
---

# TournamentIQ local sizing

```mermaid
flowchart LR
Browser[Organizer session] --> List[1 tournament list request]
  List --> Load[3 concurrent workspace reads]
  Load --> Data[8 matches in the seeded Riverside schedule]
  class List,Load required
  class Browser,Data context
  classDef required fill:#dbeafe,stroke:#1d4ed8,color:#172554
  classDef context fill:#e2e8f0,stroke:#475569,color:#0f172a
```

The sizing scope covers one opening of the seeded Riverside Cup workspace and one generated-scheduling organizer action on the documented local Compose stack.

| Input | Quantity | Source and condition |
| --- | --- | --- |
| Demo data | 2 tournaments, 8 teams, 3 fields and 8 matches | [Flyway demo seed](<../../../backend/src/main/resources/db/demo/R__seed_demo_tournaments.sql>) with the demo profile |
| Tournament selection | 1 list request plus 3 workspace requests | [Web request code](<../../../frontend/src/api.ts>) and [selection logic](<../../../frontend/src/App.tsx>) in one initial load outside React development StrictMode |
| Subsequent tournament switch | 3 workspace GET requests | Web request code once per selected ID, without the list refetch |
| Seeded schedule response | 8 match items | Riverside Cup demo, before user-added records |
| Generated tournament size | 2–12 registered teams | [TQ-001 requirements](<../../../requirements/TQ-001.md>) |
| Generated fixture count | `N × (N − 1) / 2`, or 1–66 matches | Derived from the confirmed team bound |
| Generated request pattern | 1 read-only preview plus 0 or 1 explicit save | [Approved scheduling architecture](<../../Stories/design/approved/[TQ-001] Constraint-Based Round-Robin Schedule Generation/solution/Architecture.md>) |
| Generated persistence | Preview inserts 0 rows; save inserts 1–66 match rows in 1 transaction | Approved scheduling architecture |
| Built JS and CSS | 241,897 + 19,104 = 261,001 bytes | Local Vite build artifacts, before transfer compression and excluding fonts, the HTML and stadium image |
| Built HTML and stadium image | 553 + 50,970 bytes | Local Vite build artifacts. Together with JS and CSS, these assets total 312,524 bytes before transfer compression and excluding fonts |

Artifact sizes were measured on 2026-11-27 after `npm run build` in `frontend/`, using `wc -c frontend/dist/index.html frontend/dist/stadium.webp frontend/dist/assets/*.js frontend/dist/assets/*.css`.

The 2026-11-29 production build measured 251,600 bytes of JavaScript, 19,887 bytes of CSS, 553 bytes of HTML, and a 50,970-byte stadium image. The total is 323,010 bytes before transfer compression, excluding fonts.

Initial API demand is **1 list + 3 workspace reads = 4 GET requests per load**. A repeatable workload of N such loads produces 4 × N GET requests; switching adds 3 × S for S selections. The grouped workspace reads can overlap. This counts requests rather than estimating throughput.

## Generated-scheduling limits

Each preview runs one bounded deterministic placement search. The versioned calibration fixes the search and lock limits. [Execution policy](../../../backend/src/main/java/com/artisyn/tournamentiq/schedule/domain/ScheduleExecutionPolicy.java) · [Production benchmark](../../../backend/src/test/java/com/artisyn/tournamentiq/schedule/domain/ProductionSchedulingCalibrationTest.java)

| Limit | Configured value |
| --- | ---: |
| Inclusive date span | 14 days |
| Daily playing window | 960 minutes |
| Selected football fields | 8 |
| Aggregate candidate count | 1,000,000 |
| Deterministic candidate attempts | 2,000,000 |
| Elapsed-time safety deadline | 5 seconds |
| Tournament row lock wait | 2 seconds |

The production benchmark replays the maximum-team case inside the five-second threshold. PostgreSQL tests exercise lock timeout and deadlock recovery. These are local acceptance checks.

The list and match-schedule requests have no pagination parameters in the baseline API. Their response volume follows the number of returned records. The local baseline sets no concurrency or latency target. Validate service time and saturation under a confirmed workload before using these counts for a capacity decision.
