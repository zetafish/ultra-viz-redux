# AGENTS.md

Guidance for AI coding agents working in this repository.

## Project

A live dashboard for tracking ultra races: leaderboards, splits, and charts.
Clients mirror race state locally, then time travel, filter, sort, and inspect
charts without further round-trips.

Stack: Clojure backend, ClojureScript SPA, shared `.cljc`. The code lives in
`src/clj` (backend), `src/cljs` (frontend), and `src/cljc` (shared pure code);
tests are under `test/` and end-to-end tests under `e2e/`. Architecture and UX
decisions are recorded in `docs/`.

## Read first

1. `REQUIREMENTS.md` for the current requirements and their status markers.
2. `docs/adr/README.md` and every accepted ADR in `docs/adr/`.
3. `docs/ux/README.md` and the UX entries in `docs/ux/`.
4. The relevant file in `docs/sources/` before integrating an external data
   source.

`accepted` does not mean built. Check the `Built` column and the gaps in
`docs/adr/README.md` before you rely on something an ADR or the stack list below
describes.

These are the source of truth for architecture. Do not contradict an accepted
ADR without superseding it. Keep `REQUIREMENTS.md` status markers current when you
implement or change a requirement.

## Decided stack

Backend:
- Clojure backend with Ring + Reitit on http-kit (ADR 0010).
- donut.system for system lifecycle (ADR 0011).
- PostgreSQL via next.jdbc + HoneySQL, Migratus migrations (ADR 0012).
- Aero for configuration, loaded before donut.system (ADR 0013).
- Malli for all boundary validation and coercion (ADR 0002).
- Transit for internal FE/BE traffic; plain JSON at public edges (ADR 0001).
- Server-Sent Events for the live feed (ADR 0004).
- Append-only event log with sequence numbers and idempotent corrections
  (ADR 0009).

Frontend:
- ClojureScript with shadow-cljs (ADR 0014).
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
src/clj/      backend (Clojure)
  app/          domain and use cases; no I/O
  ports/        boundaries the app depends on (protocols)
  adapters/     implementations of ports (DB, HTTP sources, fixtures)
src/cljs/     frontend (ClojureScript)
src/cljc/     shared, pure only (no I/O)
docs/adr/     architecture decisions
docs/ux/      UX rationale log
docs/sources/ external data source notes, one file per source
```

## Commands

- `bb dev` — start the backend and the shadow-cljs watch on the host.
- `bb test` — run backend tests.
- `bb e2e` — run the end-to-end smoke test in a headless browser. It needs a
  running stack with the 24hrs Sittard 2025 race onboarded and activated (slug
  `24hrs-sittard-2025-timed-24`). Set `BASE_URL` to test another address.
- `bb db-migrate --migrate` — apply all migrations (default).
- `bb db-migrate --rollback` — roll back the last migration.
- `bb release` — build the uberjar and the frontend release.
- `bb up` / `bb down` — start/stop the Docker stack (migrations, backend,
  frontend, PostgreSQL, Adminer).

Underlying commands:

- `npm install` — install frontend dependencies (needed for `bb dev` and
  `bb release`).
- `clj -P` — resolve/download dependencies.
- `clj -M:test` — run backend tests.
- `clj-skill repair <files>` — repair unbalanced delimiters; never hand-fix
  them. It formats the files with cljfmt when a `.cljfmt.edn` config applies.
  The rest of `clj-skill` (outline, find, replace, repl eval) is documented in
  the `clojure-skills` skill.
- `clj -M:run` — start the backend on `PORT` (default 3999).
- `clj -T:build uber` — build the backend uberjar.
- `clj -M:migrate [--migrate | --rollback]` — apply migrations or roll back one,
  using the `DATABASE_*` env vars.
- `docker compose up -d` — start the full stack: backend (host port `APP_PORT`,
  default 3999), frontend (host port `FRONTEND_PORT`, default 9631),
  PostgreSQL (db `uv2`, user `uv2`, password `uv2`, port 5432), and Adminer
  (port 8080).
- `docker compose build app` — rebuild the backend image.
- `docker compose build db-migration` — rebuild the migration image.
- `docker compose run --rm db-migration` — run migrations against the dev
  database.
- `docker compose build frontend` — rebuild the frontend dev image.
- `docker compose down` — stop local services; add `-v` to wipe the database.

The backend exposes an nREPL server for live editing: port `NREPL_PORT`
(default `7889`), published to host loopback only. Connect your editor to
`localhost:7889`; it is plain nREPL (no CIDER middleware). `clj-skill repl
eval` and `brepl` are both clients for it; `brepl` auto-detects the port from
`.nrepl-port`, `BREPL_PORT`, or a process scan, or take it with `-p 7889`.

Frontend hot reload runs in Docker. Open http://localhost:9631/index.html.
Port 9630 is the shadow-cljs websocket that drives hot reload and must stay
mapped to 9630; the compiled client bakes that port in.

## Editing Clojure files

- Use the editor's edit tool for targeted changes, not Python, Perl, or `sed`
  scripts. Scripted regex edits break indentation, formatting, and strings.
- To replace a whole top-level form, first run `clj-skill outline` or
  `clj-skill find` to confirm the exact target, then pipe the new form into
  `clj-skill replace FILE PATTERN`.
- If a file has unbalanced delimiters after an edit, run `clj-skill repair`
  rather than editing parentheses by hand. `brepl balance <file>` also fixes
  unbalanced brackets.
- Evaluate Clojure code with `brepl` using the heredoc pattern to avoid shell
  quoting issues:

  ```bash
  brepl "$(cat <<'EOF'
  (require '[my.ns] :reload)
  (my.ns/some-fn "arg")
  EOF
  )"
  ```

  Use `brepl -f <file>` to load a whole file. Load and follow the `brepl` skill
  before using it.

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
- Organize features as units: `model.cljc` (pure logic), `view.cljc` (pure
  hiccup), `component.cljs` (Reagent + JS interop + re-frame wiring). ADR 0016.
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
- Update `Built` in `docs/adr/README.md` when you implement or change an ADR.
- External data source: record what you find (endpoints, payload shapes, quirks,
  normalization notes) in `docs/sources/`, one file per source named after it
  (for example `docs/sources/raceresult.md`). These are references, not
  decisions; keep architecture choices in an ADR.

## Avoid

- Letting the data grid or charts own filters, sort, or the time cursor.
- Re-creating grid or chart instances on every render.
- Putting I/O or environment-specific code in `.cljc`.
- Putting database, HTTP, file, or other I/O in `src/clj/uv2/app`; keep `app`
  behind ports and implement the effects in `adapters`.
- Sending full payloads for live updates instead of deltas.
- Using WebSocket/Sente unless the SSE revisit trigger in ADR 0004 is met.
- Defining the same namespace in more than one of `src/clj`, `src/cljs`,
  `src/cljc` (enforced by `test/uv2/source_roots_test.clj`).

## Forbidden

- Do not look for other implementations outside the project folder
