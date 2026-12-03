# AGENTS.md

Guidance for AI coding agents working in this repository.

## Project

A live dashboard for tracking ultra races: leaderboards, splits, and charts.
Clients mirror race state locally, then time travel, filter, sort, and inspect
charts without further round-trips.

Stack: Clojure backend, ClojureScript SPA, shared `.cljc`. The repository
currently contains only documentation (`docs/adr`, `docs/ux`); code is not yet
scaffolded.

## Read first

1. `docs/adr/README.md` and every accepted ADR in `docs/adr/`.
2. `docs/ux/README.md` and the UX entries in `docs/ux/`.

These are the source of truth for architecture. Do not contradict an accepted
ADR without superseding it.

## Decided stack

Backend:
- Clojure backend. Ring + Reitit intended; the backend HTTP stack ADR is
  pending.
- Malli for all boundary validation and coercion (ADR 0002).
- Transit for internal FE/BE traffic; plain JSON at public edges (ADR 0001).
- Server-Sent Events for the live feed (ADR 0004).
- Append-only event log with sequence numbers and idempotent corrections
  (ADR 0009).

Frontend:
- ClojureScript with shadow-cljs. Build tooling ADR is pending.
- Reagent + re-frame for the app shell and state (ADR 0005).
- reitit for client-side routing (ADR 0006).
- MUI + MUI X Data Grid as a renderer (ADR 0007).
- ECharts as the charting engine, linked via an ECharts group (ADR 0008).

Shared:
- Monorepo with `.cljc` namespaces for schemas, route data, and pure domain
  constants only (ADR 0003).

## Intended layout

```
deps.edn
shadow-cljs.edn
src/clj/      backend (Clojure, I/O allowed)
src/cljs/     frontend (ClojureScript)
src/cljc/     shared, pure only (no I/O)
docs/adr/     architecture decisions
docs/ux/      UX rationale log
```

## Commands

Not yet available; the build is not scaffolded. When it is, record the real
commands here. Expected tooling: `deps.edn` for backend and tests, `shadow-cljs`
for frontend build, test, and release. Do not run commands that do not exist in
the repo.

## Conventions

Data flow:
- The server is the source of truth. The client holds a full mirror per race.
- `app-db` owns the time cursor, filters, sort, and selection. Grid and charts
  are renderers, not owners of business state.
- Derived views are pure functions of the event log plus view state.

Wire and state:
- Send snapshots on connect, then deltas. Deltas carry increasing `sequence`.
- Event ids and occurred-at timestamps are required. Corrections are new events
  that reference the original id and apply idempotently.
- Finished races may be served as one static blob with `live: false`.
- Use Transit-JSON over SSE, not MessagePack.

Frontend:
- Keep JS interop at the leaf. Define grid column definitions once and pass
  `getRowId`. Batch incoming deltas; never re-render per event.
- Manage chart instances imperatively (create once, `setOption`, dispose on
  unmount). Never send tick updates through React.
- Share the cursor across charts through a single ECharts `group` and `connect`.
- Keep subscriptions granular; do not subscribe a component to the whole
  `app-db`.
- Do not duplicate route state in both the router and `app-db`.

Accessibility:
- Pair every color cue with text or an icon.
- Provide an aria summary or a data-table fallback for canvas charts.

## Making decisions

- Architecture or stack decision: add a new ADR in `docs/adr/` from
  `template.md` with the next number and status `proposed`.
- Visual, interaction, or content decision: add an entry in `docs/ux/` from its
  `template.md`.
- Never edit the substance of an `accepted` ADR. Supersede it with a new ADR and
  update the index table in `docs/adr/README.md`.
- Update the relevant README index whenever you add an ADR or UX entry.

## Avoid

- Letting the data grid or charts own filters, sort, or the time cursor.
- Re-creating grid or chart instances on every render.
- Putting I/O or environment-specific code in `.cljc`.
- Sending full payloads for live updates instead of deltas.
- Using WebSocket/Sente unless the SSE revisit trigger in ADR 0004 is met.
