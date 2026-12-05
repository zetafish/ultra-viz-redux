# 0013. Configuration

- Status: accepted
- Date: 2026-12-03
- Deciders: <names>
- Scope: backend

## Context and Problem Statement

The backend needs environment-specific configuration (database URL, ports, SSE
tuning, secrets) without hardcoding values or committing secrets.

## Decision Drivers

- EDN-first, familiar to Clojure developers
- Environment variable interpolation
- Works cleanly with donut.system (ADR 0011)
- Per-environment overrides

## Considered Options

1. Aero
2. environ
3. Plain EDN plus manual env reads

## Decision

Use Aero. EDN config with environment interpolation, profiles, and plain maps
consumed by donut.system. Secrets come from environment variables, never the
repo.

## Consequences

### Positive

- Declarative config with clear per-environment overrides.
- Secrets stay in environment variables, not the repo.

### Negative

- One more library and tag syntax to learn.

### Neutral

- Config is loaded before donut.system construction and passed into `ds/start`.

## Links

- Related ADRs: 0011 (system composition), 0012 (persistence)
- References: https://github.com/juxt/aero
