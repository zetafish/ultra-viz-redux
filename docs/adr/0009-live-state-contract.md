# 0009. Live state contract: event-log snapshot with sequence and resume

- Status: accepted
- Date: 2026-12-03
- Deciders: <names>
- Scope: cross-cutting

## Context and Problem Statement

The client mirrors race state locally and then supports time travel, filtering,
sorting, and chart interaction without server round-trips (ADR 0004). For time
travel to work, the client must be able to reconstruct state at any past instant.
A mutable "current leaderboard" payload cannot do that. We need a contract for
what the server sends and how the client applies it.

## Decision Drivers

- Support state reconstruction at an arbitrary timeline cursor
- Correct, idempotent handling of late or corrected splits
- Clean resume after disconnects on flaky race connectivity
- Same contract for live and finished races
- Fit with re-frame derived subscriptions (ADR 0005)

## Considered Options

1. Mutable state patches (latest values only)
2. Append-only event log snapshot plus deltas
3. Periodic full snapshots

## Decision

Use an append-only event log as the state contract.

- Snapshot (on connect, or for a finished race): the events needed to
  reconstruct state so far, plus a monotonically increasing `sequence` and a
  `live` boolean.
- Delta: appended event(s) with increasing `sequence`.
- Every event has a stable id and an occurred-at timestamp. State at time `T` is
  a pure `reduce` of events up to `T`.
- Corrections are new events that reference the original event id and are applied
  idempotently. Do not silently overwrite history.
- Resume: on reconnect the client sends its last `sequence` (or `Last-Event-ID`);
  the server replays from its buffer, or sends a fresh snapshot if the gap is too
  large.
- A terminal event flips `live` to false. A finished race can then be served as a
  single static blob with no stream.
- Keep high-volume GPS traces out of the time-travel fold, or downsample them
  server-side, so client memory and recompute cost stay bounded.
- For performance on long races, precompute periodic checkpoint states and fold
  only the events after the nearest checkpoint.

## Consequences

### Positive

- Time travel is a pure function of events and a cursor; easy to test.
- Corrections are auditable and idempotent.
- One contract serves live and archived races; archives work offline.
- Small deltas; the client already holds history.

### Negative

- More data on first load than a current-state payload.
- The client must implement the fold and gap detection.
- GPS and very long races need explicit downsampling and checkpointing.

### Neutral

- Snapshot size may justify compression on the initial response.
- Event schema lives in the shared `.cljc` namespace (ADR 0003) and is validated
  with Malli (ADR 0002).

## Links

- Related ADRs: 0001 (wire format), 0002 (schema library), 0003 (shared code),
  0004 (real-time transport), 0005 (React layer)
