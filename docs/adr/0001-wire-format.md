# 0001. Wire format: Transit vs plain JSON

- Status: superseded by 0027
- Date: 2026-12-03
- Deciders: <names>
- Scope: cross-cutting

## Context and Problem Statement

The frontend receives data from the backend as serialized payloads. Clojure
and ClojureScript can share richer data types than JSON expresses (keywords,
dates, sets, UUIDs). We need to choose a wire format for the REST responses and
the live feed.

## Decision Drivers

- Preserve types such as dates and keywords without manual conversion
- Interop with non-Clojure consumers or third-party tools
- Payload size and decode speed for frequent live updates
- Debuggability

## Considered Options

1. Transit (Clojure-native, preserves types)
2. Plain JSON
3. JSON with an explicit string/ISO-8601 convention for dates

## Decision

Use Transit for all internal traffic between the Clojure backend and the
ClojureScript frontend, including the live feed. Use plain JSON only at public
or third-party-facing edges.

Implementation notes:

- Use Transit-JSON (not MessagePack) for the live feed, since SSE carries text.
- Isolate the codec: one encode point on the backend (response middleware plus
  the SSE writer) and one decode point on the frontend (the feed handler), so
  the format stays swappable.
- For JS component libraries (data grid, charts), prefer decoding straight to JS
  objects with `transit-js` on those data paths to avoid `clj->js` on every live
  update.

## Consequences

### Positive

- Types survive end to end; no manual date, keyword, or UUID handling.
- Key and repeated-string caching shrinks large homogeneous payloads such as
  leaderboard rows and splits.
- Timestamps stay typed, which helps with multi-timezone ultra races.

### Negative

- Transit is less readable in browser devtools than JSON.
- The `clj->js` / decode boundary still exists where the UI consumes JS objects.

### Neutral

- If a public API is required later, expose JSON there and keep Transit internal.
- Revisit only if a non-Clojure client must consume the live feed directly.

## Links

- Related ADRs: 0002 (schema library), 0004 (real-time transport)
- References: https://github.com/cognitect/transit-format
