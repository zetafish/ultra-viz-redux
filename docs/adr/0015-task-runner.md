# 0015. Task runner: babashka tasks

- Status: accepted
- Date: 2026-12-05
- Deciders: Endymion Kasanardjo
- Scope: both

## Context and Problem Statement

Commands are split across `deps.edn` aliases, `build.clj`, `package.json`, and
`docker compose`. Contributors need one entrypoint for common workflows (dev,
test, release, local services) that works on macOS, Linux, and Windows without
duplicating build logic.

## Decision Drivers

- One command surface for backend, frontend, and local services
- Cross-platform, no reliance on `make` or POSIX shell quirks
- Clojure-native and readable to backend developers
- Keep real build logic in `tools.build`, `shadow-cljs`, and `deps.edn`
- Minimal extra installation

## Considered Options

1. Babashka tasks (`bb.edn`) as a thin orchestrator
2. `make`
3. npm scripts as the general orchestrator
4. `just` or a `Taskfile`

## Decision

Use babashka tasks in `bb.edn` as the single developer entrypoint. Tasks stay
thin and shell out to the existing tools: `clj` aliases for the backend,
`tools.build` in `build.clj` for the uberjar, `shadow-cljs` via npm scripts for
the frontend, and `docker compose` for local services. Build logic does not live
in `bb.edn`.

## Consequences

### Positive

- One cross-platform command surface (`bb dev`, `bb test`, `bb release`, `bb up`,
  `bb down`).
- Tasks are Clojure data, so ordering and small glue code are readable.
- No JVM startup cost for task dispatch.

### Negative

- Babashka must be installed locally and in CI.
- Another tool to document and keep current.

### Neutral

- `AGENTS.md` lists the `bb` commands and the underlying raw commands.
- CI installs babashka and calls the same tasks.

## Links

- Related ADRs: 0012 (persistence and migrations), 0013 (configuration), 0014
  (build and runtime tooling)
- References: https://book.babashka.org/#tasks
