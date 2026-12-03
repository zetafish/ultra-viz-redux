# 0002. Schema library: Malli

- Status: accepted
- Date: 2026-12-03
- Deciders: <names>
- Scope: cross-cutting

## Context and Problem Statement

We need runtime validation and coercion for API inputs, live event payloads, and
shared data shapes between frontend and backend. The schema library should work
in `.cljc` so the same definitions can be used on both sides.

## Decision Drivers

- Usable from both Clojure and ClojureScript (`.cljc`)
- Good coercion from strings and transport types
- Error messages suitable for API responses
- Ecosystem fit (reitit, data-driven apps)

## Considered Options

1. Malli
2. clojure.spec / cljs.spec
3. Schema (plumatic)

## Decision

Use Malli. It is `.cljc`, supports coercion and humanized errors, and
integrates with reitit. Schemas live in the shared `.cljc` namespace (ADR 0003)
and are reused for API validation, live event payloads, and route params.

## Consequences

### Positive

- One schema definition reused for validation, generation, and docs.

### Negative

- Team must learn Malli syntax; it is not the built-in spec.

### Neutral

- Wire format choice (ADR 0001) affects how coercion is configured.

## Links

- Related ADRs: 0001 (wire format), 0003 (shared code), 0006 (routing)
- References: https://github.com/metosin/malli
