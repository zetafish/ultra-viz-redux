# 0027. Wire format: JSON for internal traffic

- Status: accepted
- Date: 2026-12-30
- Deciders: <names>
- Scope: cross-cutting

## Context and Problem Statement

ADR 0001 chose Transit for traffic between the backend and the SPA. The client
was built on JSON instead: every request sends and accepts JSON, and views
already handle ISO date strings and string enum values. We need one decision that
matches the code before live polling (R7) adds more traffic.

## Decision Drivers

- One format that is easy to inspect in browser devtools
- Payload size for the largest races
- Cost of changing every client request for little gain

## Considered Options

1. Keep JSON
2. Move the client to Transit, as ADR 0001 decided

## Decision

Chosen option: "Keep JSON", because Transit saves almost nothing on our payloads
and JSON already works everywhere. Measured uncompressed standings on 2026-12-30:

| Race                  | JSON    | Transit |
|-----------------------|---------|---------|
| EMU 6-Day 2026        | 1.50 MB | 1.48 MB |
| 24hrs Sittard 2025    | 138 kB  | 122 kB  |

- Use JSON for all HTTP traffic, and for the live feed when it is built.
- Send dates as ISO-8601 strings in UTC, and keywords as strings without the
  leading colon. Keep namespaced keys, such as `race/slug`.
- Convert values to richer types in the shared `.cljc` model code that needs them.

## Consequences

### Positive

- No new client dependency and no code change.
- Payloads are readable in devtools and with `curl`.

### Negative

- Dates and keywords do not survive the wire. Each consumer converts them, and a
  missed conversion shows up as a string where a keyword was expected.

### Neutral

- Muuntaja still answers in Transit when a client asks for it. Nothing relies on
  that.
- Compress responses before reconsidering the format if payload size becomes a
  problem.

## Links

- Supersedes: 0001 (wire format)
- Related ADRs: 0002 (Malli), 0004 (real-time transport), 0009 (live state
  contract)
