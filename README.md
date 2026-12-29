# uv2

A live dashboard for ultra races: leaderboards, lap splits, and charts. Clients
mirror race state locally, then time travel, filter, sort, and inspect charts
without further round trips.

Status: early. Admins can onboard races from raceresult, korido, and
corredors.cat. Activating a race runs one full fetch and stores the snapshot in
PostgreSQL. Live polling is not built yet, so an unfinished race does not update
on its own. See `REQUIREMENTS.md` for the status of each requirement.

## Stack

- Backend: Clojure, Ring + Reitit on http-kit, donut.system, PostgreSQL via
  next.jdbc and HoneySQL with Migratus migrations, Aero, Malli.
- Frontend: ClojureScript with shadow-cljs, Reagent + re-frame, reitit,
  ECharts.
- Shared: `.cljc` namespaces for schemas, routes, and pure domain logic.

## Quick start

Prerequisites: Clojure CLI, Babashka, Node/npm, and Docker for the full stack.

Host development (backend plus shadow-cljs watch):

```
npm install
bb dev
```

- Dashboard: http://localhost:9631/index.html
- Backend: http://localhost:3999
- nREPL: `localhost:7889` (plain nREPL, no CIDER middleware)

Full Docker stack:

```
bb up
```

Migrations run in a one-shot `db-migration` service before the backend starts.
Dashboard on `9631`, backend on `3999`, PostgreSQL on `5432` (`uv2`/`uv2`), and
Adminer on `8080`. `bb down` stops services; `docker compose down -v` also wipes
the database. Port `9630` is the shadow-cljs websocket for hot reload and must
stay mapped.

Tests and release:

```
bb test
bb release
```

Database migrations:

```
bb db-migrate --migrate
bb db-migrate --rollback
```

## Layout

```
src/clj/       backend (I/O allowed)
src/cljs/      frontend (ClojureScript)
src/cljc/      shared pure code
resources/     fixtures and public assets
test/          backend and shared tests
docs/adr/      architecture decisions
docs/ux/       UX rationale log
docs/sources/  external data source notes
```

## Documentation

- Requirements: `REQUIREMENTS.md`
- Architecture decisions: `docs/adr/README.md`
- UX rationale: `docs/ux/README.md`
- Data sources: `docs/sources/`
- Agent guidance: `AGENTS.md`

## License

MIT. See `LICENSE`.
