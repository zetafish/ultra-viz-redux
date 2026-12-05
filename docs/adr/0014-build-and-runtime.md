# 0014. Build and runtime tooling

- Status: accepted
- Date: 2026-12-03
- Deciders: <names>
- Scope: backend, frontend

## Context and Problem Statement

We need to build and run a Clojure backend and a ClojureScript SPA, share
`.cljc` code (ADR 0003), and produce deployable artifacts. The build tool choice
affects developer workflow.

## Decision Drivers

- Support `.cljc` compilation for both sides
- Fast iteration and release builds
- Standard Clojure tooling
- Simple deployment (uberjar plus static assets)

## Considered Options

1. `deps.edn` for the backend plus shadow-cljs for the frontend, uberjar via
   tools.build
2. Leiningen plus shadow-cljs
3. `deps.edn` plus Figwheel Main

## Decision

Use `deps.edn` with tools.build for the backend uberjar, and shadow-cljs for
frontend dev, test, and release builds. Shared `.cljc` is compiled by both. The
backend serves the frontend release assets.

## Consequences

### Positive

- Standard, fast tooling with good `.cljc` support.
- One deployable artifact plus static assets.

### Negative

- Two build tools to configure and document.

### Neutral

- Record the real commands in `AGENTS.md` once scaffolding exists.

## Links

- Related ADRs: 0003 (shared code), 0010 (HTTP stack)
- References: https://clojure.org/guides/tools_build, https://shadow-cljs.github.io/docs/
