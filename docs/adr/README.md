# Architecture Decision Records

This directory records significant architectural decisions for the project.

## What belongs here

Record decisions that are expensive to reverse or that affect more than one
part of the system. Skip choices that are cheap to change.

Frontend visual and interaction choices belong in a separate UX rationale log,
not here, unless they are foundational (design tokens, accessibility baseline,
interaction model, i18n).

## Naming and status

- Files are numbered sequentially: `NNNN-short-title.md`.
- Status is one of: `proposed`, `accepted`, `rejected`, `superseded by NNNN`, `deprecated`.
- Never edit an accepted decision's substance. Supersede it with a new ADR.
- `Built` says whether the code does what the ADR decides: `yes`, `partly`, or
  `no`. It is separate from status: an accepted ADR may not be built. Update it,
  and the gaps below, when you implement or change one.

## Index

| ADR  | Title                                            | Scope         | Status             | Built  |
|------|--------------------------------------------------|---------------|--------------------|--------|
| 0001 | Wire format: Transit vs plain JSON               | cross-cutting | superseded by 0027 | no     |
| 0002 | Schema library: Malli                            | cross-cutting | accepted           | partly |
| 0003 | Shared `.cljc` code between frontend and backend | cross-cutting | accepted           | yes    |
| 0004 | Real-time transport: SSE vs WebSocket (Sente)    | cross-cutting | accepted           | no     |
| 0005 | Frontend React layer: Reagent + re-frame vs UIx  | frontend      | accepted           | yes    |
| 0006 | Frontend routing: reitit                         | frontend      | accepted           | partly |
| 0007 | UI components and data grid                      | frontend      | superseded by 0028 | no     |
| 0008 | Charting library                                 | frontend      | accepted           | partly |
| 0009 | Live state contract: event-log snapshot + resume | cross-cutting | accepted           | no     |
| 0010 | Backend HTTP stack                               | backend       | accepted           | partly |
| 0011 | System composition and lifecycle                 | backend       | accepted           | yes    |
| 0012 | Persistence and migrations                       | backend       | accepted           | partly |
| 0013 | Configuration                                    | backend       | accepted           | yes    |
| 0014 | Build and runtime tooling                        | both          | accepted           | partly |
| 0015 | Task runner: babashka tasks                      | both          | accepted           | yes    |
| 0016 | Frontend unit structure: component/model/view    | frontend      | accepted           | yes    |
| 0017 | Snapshot storage and fetch engine                | backend       | superseded by 0029 | partly |
| 0018 | Race epoch and reset semantics                   | cross-cutting | accepted           | partly |
| 0019 | Race identity: synthetic id and mnemonic slug    | cross-cutting | accepted           | yes    |
| 0020 | Source identity includes list and contest        | backend       | accepted           | yes    |
| 0021 | Theming and design tokens                        | frontend      | accepted           | yes    |
| 0022 | Server-side race prefill                         | cross-cutting | accepted           | yes    |
| 0023 | Format-specific views, buttons, and ranking      | cross-cutting | accepted           | yes    |
| 0024 | Client time travel folds lap arrays              | cross-cutting | accepted           | yes    |
| 0025 | Prefill allowlist for corredors.cat              | cross-cutting | accepted           | yes    |
| 0026 | Incremental sync progress and snapshots          | cross-cutting | accepted           | yes    |
| 0027 | Wire format: JSON for internal traffic           | cross-cutting | accepted           | yes    |
| 0028 | UI components: plain hiccup tables               | frontend      | accepted           | yes    |
| 0029 | Snapshot storage: one JSONB snapshot per race    | backend       | accepted           | partly |

## Gaps

What is missing where `Built` is not `yes`, except for superseded ADRs. Last
checked 2026-12-30.

- 0002: Malli validates onboarding, edits, and prefill requests. There is no
  Malli coercion, and route params are not validated.
- 0004: there is no SSE feed. The race page polls every 2 seconds during a sync.
- 0006: the frontend routes with reitit, but params are not coerced and the
  backend does not use the shared route data.
- 0008: the runner chart uses ECharts. There is no chart group, shared cursor, or
  registered theme.
- 0009: there is no sequence, delta, or resume. Time travel folds lap arrays
  instead (0024). The event log is no longer planned (0029).
- 0010: Ring, Reitit, and http-kit are in use. SSE, shared routes, and Malli
  coercion are not.
- 0012: PostgreSQL, next.jdbc, Migratus, and HikariCP are in use. HoneySQL is
  not. The `events` table is no longer planned (0029).
- 0014: both builds work separately, but `bb release` builds the uberjar before
  the frontend, and the Docker image leaves the frontend out.
- 0018: reset bumps the epoch and snapshots are stored per epoch. There is no
  stream envelope or client epoch rule.
- 0029: activation runs one full fetch and stores the snapshot. The poller and the
  standings cache are not built (R7).

## Template

Copy `template.md` to `NNNN-short-title.md` to start a new record.
