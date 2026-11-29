---
id: 855146f1
type: Architecture Review
title: TQ-001 architecture review
description: Record the verified preview, validation, lock and save boundaries.
tags: [architecture, review, scheduling]
generated: { by: process:dev-test, at: 2026-11-29T11:23:06Z }
updated: { by: process:dev-document, at: 2026-11-29T11:52:36Z }
---

# TQ-001 architecture review

The Web calls the scheduling REST adapter in the API. Preview generates and independently validates an in-memory proposal. Save reuses the validator after locking the tournament and reloading its current registrations and match state. Generated saves, manual matches, and registrations serialize on that PostgreSQL row. The three Compose services and existing Flyway schema support both flows.

```mermaid
flowchart LR
    Web["Web"] --> Adapter["API · schedule REST adapter"]
    Adapter --> Preview["Read-only preview"]
    Adapter --> Save["Atomic save"]
    Preview --> Generator["Deterministic bounded search"]
    Generator --> Validator["Independent validator"]
    Save --> Validator
    Preview --> Database[("PostgreSQL")]
    Save --> Lock["Tournament row lock"]
    Baseline["Manual matches and registrations"] --> Lock
    Lock --> Database
```

Search reports a proof only after exhausting the finite domain. The attempt budget and elapsed-time safety stop produce distinct outcomes. The lock timeout maps separately from deadlock, and a failed save rolls back its batch.
