# 0010. Backend HTTP stack

- Status: accepted
- Date: 2026-12-03
- Deciders: <names>
- Scope: backend

## Context and Problem Statement

The backend serves the SPA, a JSON/Transit API, and the SSE live feed. We need
an HTTP stack that supports routing shared with the frontend, schema coercion,
and long-lived streaming responses.

## Decision Drivers

- Mature, well-documented Clojure HTTP stack
- Async streaming for SSE (ADR 0004)
- Route data shared with the frontend `.cljc` (ADR 0003, 0006)
- Malli integration for coercion (ADR 0002)

## Considered Options

1. Ring + Reitit on Jetty
2. Ring + Reitit on http-kit
3. Ring + Reitit on Aleph (Netty)
4. Helidon
5. Pedestal
6. Compojure + Ring

## Decision

Use Ring + Reitit. Reitit handles routing and shares route data with the
frontend. SSE is implemented as an async streaming response.

Server adapter: http-kit. Its streaming API gives the simplest SSE writer, and
its event-loop model handles hundreds of concurrent long-lived connections
without thread-per-connection cost, which covers a live event. Aleph (Netty via
Manifold) remains the escape hatch if concurrency grows far beyond hundreds or
latency budgets tighten; the adapter choice is localized and reversible.

Helidon was considered and rejected: it is a Java framework with no maintained
Ring adapter, so running Ring on it means owning a custom adapter and SSE bridge
for no clear benefit over Jetty, http-kit, or Aleph.

Revisit this decision if the event succeeds and concurrent SSE followers reach
the thousands. At that scale, migrate the server to Aleph (Netty via Manifold)
for non-blocking I/O under many long-lived connections. Keep the SSE writer
behind a small adapter namespace (for example `publish!` and `close!`) so the
migration changes the adapter and streaming writer, not the routes, coercion, or
application logic.

## Consequences

### Positive

- Reitit shares route definitions with the SPA and integrates Malli coercion.
- Ring middleware ecosystem is broad.

### Negative

- SSE requires explicit async handling and heartbeat management.

### Neutral

- The adapter choice is reversible and localized when SSE sits behind a small
  adapter namespace.
- Aleph remains the documented escape hatch for much higher concurrency.
- Helidon would require an unmaintained custom adapter; avoided.

## Links

- Related ADRs: 0002 (Malli), 0003 (shared code), 0004 (SSE), 0006 (routing)
- References: https://github.com/metosin/reitit, https://github.com/http-kit/http-kit
