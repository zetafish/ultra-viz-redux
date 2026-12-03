# 0003. Shared `.cljc` code between frontend and backend

- Status: accepted
- Date: 2026-12-03
- Deciders: <names>
- Scope: cross-cutting

## Context and Problem Statement

Routes, schemas, enums, and constants are used by both the Clojure backend and
the ClojureScript frontend. We can share them through `.cljc` source or duplicate
them per side. We need to decide the code layout and what is allowed to be
shared.

## Decision Drivers

- Single source of truth for routes, schemas, and domain constants
- Avoid leaking server-only code into the browser bundle
- Build simplicity

## Considered Options

1. Monorepo with a shared `.cljc` namespace compiled by both sides
2. Separate repos with duplicated definitions
3. Published shared library

## Decision

Use a monorepo with a shared `.cljc` namespace for schemas, route data, and pure
domain constants only. No I/O or environment-specific code in shared
namespaces.

## Consequences

### Positive

- Route names and schemas cannot drift between FE and BE.
- Shared code is pure and portable by construction, which keeps it testable and
  side-effect free.

### Negative

- Shared namespaces cannot host I/O or environment-specific code; such code
  lives in side-specific namespaces.

### Neutral

- Requires a clear directory convention and build wiring for shadow-cljs.

## Links

- Related ADRs: 0002 (schema library), 0006 (routing)
