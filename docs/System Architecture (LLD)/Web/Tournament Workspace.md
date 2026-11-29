---
id: 213d6175
type: Component Design
title: Tournament Workspace
description: Loads tournaments, renders browser-local schedules, and submits registrations and manual matches to the API.
tags: [web, tournament, lld]
generated: { by: artisyn-harness/4.2, at: 2026-11-26T15:53:31Z }
updated: { by: process:dev-document, at: 2026-11-29T13:31:03Z }
---

# Tournament Workspace

```mermaid
flowchart LR
    User["Tournament organizer"]:::context
    subgraph Web["Web"]
        subgraph Workspace["Tournament Workspace in the browser"]
            App["App state and selection"]:::required
            Views["Match schedule and directories"]:::required
            Dialog["Entry dialog"]:::required
            Generator["Schedule configuration and preview"]:::required
            Client["Typed REST client"]:::required
            App -->|"Render selected workspace"| Views
            App -->|"Supply registration choices"| Dialog
            Dialog -->|"Submit validated input"| App
            App -->|"Mount for an eligible tournament"| Generator
            Generator -->|"Preview and save"| Client
            Generator -->|"Apply persisted matches or reload workspace"| App
            App -->|"Load lists and create records"| Client
            Client -->|"JSON result or API error"| App
        end
        Proxy["Nginx<br/>Vite in local development and preview"]:::context
        Client -->|"Same-origin HTTP under /api/tournaments"| Proxy
    end
    API["Spring Boot REST API"]:::context
    User -->|"Select tournament or enter data"| App
    Proxy -->|"Forward REST requests"| API
    style Web fill:#e2e8f0,stroke:#475569,color:#0f172a
    style Workspace fill:#dbeafe,stroke:#1d4ed8,color:#172554
    classDef context fill:#e2e8f0,stroke:#475569,color:#0f172a
    classDef required fill:#dbeafe,stroke:#1d4ed8,color:#172554
```

The workspace owns browser state for tournament selection, team and football field registration, manual match entry, and generated match schedule preview and save. [Web component overview](<00 Overview.md>)

## Structure

| Module | Responsibility |
| --- | --- |
| [main.tsx](../../../frontend/src/main.tsx) and [App.tsx](../../../frontend/src/App.tsx#L33) | Mount the React app and own tournament, section, result, dialog and notice state. |
| [WorkspaceViews.tsx](../../../frontend/src/components/WorkspaceViews.tsx#L66) | Render schedule and registration directories. Keep the field filter in the schedule view. |
| [EntryDialog.tsx](../../../frontend/src/components/EntryDialog.tsx#L41) | Collect names or match assignments, guard pending submissions, and show validation errors. |
| [ScheduleGenerator.tsx](../../../frontend/src/components/ScheduleGenerator.tsx) and [state.ts](../../../frontend/src/scheduling/state.ts) | Manage scheduling settings, the current proposal, explicit save, and recovery after conflicts. |
| [api.ts](../../../frontend/src/api.ts#L75) and [dates.ts](../../../frontend/src/dates.ts#L26) | Adapt JSON responses, Problem Details and browser-local date values at the application boundary. |

## Execution

1. On load, the app fetches the tournament list and selects the first returned tournament if there is no active selection. Selecting another tournament resets the section to Schedule and clears the previous workspace. The API client fetches teams, fields and schedule in parallel. The effects abort obsolete reads and ignore aborted results. [App.tsx](../../../frontend/src/App.tsx#L62) · [api.ts](../../../frontend/src/api.ts#L122)
2. The match schedule filters the loaded matches by football field ID in the browser. It groups visible matches by the browser-local date of kickoff and shows the end date when a match crosses local midnight. [Schedule](../../../frontend/src/components/WorkspaceViews.tsx#L66) · [MatchEnd](../../../frontend/src/components/WorkspaceViews.tsx#L23) · [dates.ts](../../../frontend/src/dates.ts#L26)
3. Add match is enabled when the tournament has at least two registered teams and one football field. The dialog requires two different teams and an end instant after the start. It parses each `datetime-local` value in the browser's time zone, rejects values that change when formatted back to local minutes, and sends ISO UTC timestamps. [App.tsx](../../../frontend/src/App.tsx#L236) · [EntryDialog.tsx](../../../frontend/src/components/EntryDialog.tsx#L24) · [dates.ts](../../../frontend/src/dates.ts#L34)
4. After a successful match submission, the browser inserts the returned match and sorts the list by `Date.parse(startsAt)` in milliseconds, then compares the UUID strings with `localeCompare` for ties. On load, the browser uses the API's order by stored start time at microsecond precision, then by match UUID. Distinct starts within one millisecond can therefore appear in a different order after an insertion. A failed submission keeps the dialog open and shows the error. [App.tsx](../../../frontend/src/App.tsx#L114) · [api.ts](../../../frontend/src/api.ts#L122) · [MatchRepository](../../../backend/src/main/java/com/artisyn/tournamentiq/match/persistence/MatchRepository.java#L12) · [MatchAssignment](../../../backend/src/main/java/com/artisyn/tournamentiq/match/domain/MatchAssignment.java#L19) · [EntryDialog.tsx](../../../frontend/src/components/EntryDialog.tsx#L55)

## Generated match schedule

The form appears in the Schedule section when the tournament has an empty match schedule, 2–12 registered teams, and at least one football field. Set playing dates, daily hours, a named IANA time zone, selected football fields, match duration, and minimum team rest. Preview displays proposed times in that scheduling time zone. The persisted schedule uses the browser's time zone. [ScheduleGenerator.tsx](../../../frontend/src/components/ScheduleGenerator.tsx)

An edit clears the preview and disables Save. While preview, save, or workspace reload is in progress, the form blocks duplicate submissions. Save replaces the workspace schedule with the persisted response. A conflict discards the proposal and triggers a workspace reload. If the reload fails, retry it before generating again. The UI preserves ordered and repeated violations. [state.ts](../../../frontend/src/scheduling/state.ts) · [API contract](<../API/Generated Scheduling.md>)

## Integration contract

The client sends same-origin HTTP requests under `/api/tournaments`. In Compose, Nginx forwards `/api/` to `backend:8080`. In local development and preview, Vite forwards `/api` to `localhost:8080`. [api.ts](../../../frontend/src/api.ts#L75) · [nginx.conf](../../../frontend/nginx.conf#L6) · [vite.config.ts](../../../frontend/vite.config.ts#L7)

| Operation | Suffix or payload |
| --- | --- |
| List tournaments or create a tournament | GET or POST on the base path. Creation supplies `{ name }`. |
| List or register teams and football fields | GET or POST on `/{id}/teams` or `/{id}/fields`. Registration supplies `{ name }`. |
| Load the schedule or add a match | GET on `/{id}/schedule`. POST on `/{id}/matches` supplies `homeTeamId`, `awayTeamId`, `fieldId`, `startsAt` and `endsAt`. |
| Preview or save a generated match schedule | POST on `/{id}/schedule/preview` submits settings. POST on `/{id}/schedule` resubmits the preview response. |

A non-success response becomes an `ApiError` with the server's `detail` and any field messages, or a fallback message when those are unavailable. A failed read offers retry for the affected list or workspace. The dialog associates field messages with invalid controls. [api.ts](../../../frontend/src/api.ts#L75) · [App.tsx](../../../frontend/src/App.tsx#L22) · [EntryDialog.tsx](../../../frontend/src/components/EntryDialog.tsx#L80)

## Verification

Run `npm ci`, `npm test`, and `npm run build` in `frontend/` to install locked dependencies, verify scheduling state transitions, type-check, and build. Verify manual entry, preview, and persisted display together when changing time handling or REST inputs. [package.json](../../../frontend/package.json) · [UI UX Patterns](<UI UX Patterns.md>)
