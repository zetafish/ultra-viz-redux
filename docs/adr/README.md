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

## Index

| ADR  | Title                                             | Scope         | Status   |
|------|---------------------------------------------------|---------------|----------|
| 0001 | Wire format: Transit vs plain JSON                | cross-cutting | accepted |
| 0002 | Schema library: Malli                             | cross-cutting | accepted |
| 0003 | Shared `.cljc` code between frontend and backend  | cross-cutting | accepted |
| 0004 | Real-time transport: SSE vs WebSocket (Sente)     | cross-cutting | accepted |
| 0005 | Frontend React layer: Reagent + re-frame vs UIx   | frontend      | accepted |
| 0006 | Frontend routing: reitit                          | frontend      | accepted |
| 0007 | UI components and data grid                       | frontend      | accepted |
| 0008 | Charting library                                  | frontend      | accepted |
| 0009 | Live state contract: event-log snapshot + resume  | cross-cutting | accepted |
| 0010 | Backend HTTP stack                                | backend       | accepted |
| 0011 | System composition and lifecycle                  | backend       | accepted |
| 0012 | Persistence and migrations                        | backend       | accepted |
| 0013 | Configuration                                     | backend       | accepted |
| 0014 | Build and runtime tooling                         | both          | accepted |
| 0015 | Task runner: babashka tasks                       | both          | accepted |
| 0016 | Frontend unit structure: component/model/view      | frontend      | accepted |
| 0017 | Snapshot storage and fetch engine                  | backend       | accepted |
| 0018 | Race epoch and reset semantics                     | cross-cutting | accepted |
| 0019 | Race identity: synthetic id and mnemonic slug      | cross-cutting | accepted |
| 0020 | Source identity includes list and contest          | backend       | accepted |
| 0021 | Theming and design tokens                         | frontend      | accepted |
| 0022 | Server-side race prefill                          | cross-cutting | accepted |
| 0023 | Format-specific views, buttons, and ranking       | cross-cutting | accepted |
| 0024 | Client time travel folds lap arrays              | cross-cutting | accepted |
| 0025 | Prefill allowlist for corredors.cat              | cross-cutting | accepted |
| 0026 | Incremental sync progress and snapshots          | cross-cutting | proposed |

## Template

Copy `template.md` to `NNNN-short-title.md` to start a new record.
