# 0011. System composition and lifecycle

- Status: accepted
- Date: 2026-12-03
- Deciders: <names>
- Scope: backend

## Context and Problem Statement

The backend has stateful components (HTTP server, database pool, SSE hub,
background tasks). We need a way to start, stop, and reload them coherently, and
to work with them in the REPL.

## Decision Drivers

- REPL-friendly start/stop and reload
- Explicit dependency order between components
- Works with EDN config (ADR 0013)
- Multiple system instances for isolated tests
- Minimal ceremony

## Considered Options

1. None: wire components by hand in `-main` and a `user/start`
2. mount
3. Integrant
4. Clip
5. donut.system
6. systemic
7. Component (rejected: record-heavy and Java-like lifecycle protocol)

## Decision

Use donut.system. Define the system as data under `::ds/defs`: component groups
map to component definitions with signal handlers (`::ds/start`, `::ds/stop`,
plus `pre-`/`post-` handlers). Dependencies are declared with `ds/ref` and
`ds/local-ref` and resolved by topological sort. Named systems
(`ds/named-system`) cover dev, test, and prod, with per-component overrides for
mocks.

Rejected: Integrant (defmethod ceremony), Clip (alpha and stale since 2023,
code-as-data backticks), Component (record-heavy, Java-like), mount (global
per-namespace state), systemic (`defsys` reads like mount), and hand-wiring
(manual dependency order and teardown as the system grows).

## Consequences

### Positive

- No defmethods or records; components are plain maps with functions.
- Explicit refs and topological start/stop ordering.
- Named systems and overrides make dev/test/prod and mocking straightforward.
- Integrates with tools.namespace for a reloaded REPL (`donut.system.repl`).

### Negative

- Namespaced-keyword nesting (`::ds/defs`, `#::ds{...}`) is verbose and takes
  getting used to.
- Smaller community than Integrant, so fewer third-party examples.

### Neutral

- Pairs with Aero config (ADR 0013); config values live in an `:env` group and
  are referenced by components.

## Links

- Related ADRs: 0010 (HTTP stack), 0013 (configuration)
- References: https://github.com/donut-party/system, https://donut.party/docs/system/
