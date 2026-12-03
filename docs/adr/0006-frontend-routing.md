# 0006. Frontend routing: reitit

- Status: accepted
- Date: 2026-12-03
- Deciders: <names>
- Scope: frontend

## Context and Problem Statement

The SPA needs client-side routing, and route definitions ideally share names and
parameters with the backend so links and endpoints stay consistent.

## Decision Drivers

- Shared route data between backend and frontend (`.cljc`)
- Data-driven route definitions
- Integration with the schema library

## Considered Options

1. reitit (frontend and backend)
2. secretary
3. bidi

## Decision

Use reitit on the frontend for client-side routing, with shared route data in
the common `.cljc` namespace so the backend uses the same definitions. Route
params are coerced with Malli schemas.

## Consequences

### Positive

- One route model; path generation and parsing stay in sync.
- Route params are validated and coerced with the shared Malli schemas.

### Negative

- Some reitit frontend setup is required for history, scroll, and link handling.

### Neutral

- Client-side route state can live in `app-db`, but avoid duplicating it as both
  route and app state.

## Links

- Related ADRs: 0002 (schema library), 0003 (shared code)
- References: https://github.com/metosin/reitit
