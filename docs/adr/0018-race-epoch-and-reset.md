# 0018. Race epoch and reset semantics

- Status: accepted
- Date: 2026-12-06
- Deciders: <names>
- Scope: cross-cutting

## Context and Problem Statement

ADR 0009 models a race as an append-only event stream with a monotonic
`sequence`. ADR 0017 and UX 0006 let an admin reset a mis-activated race: stop
the poller, void its data, correct the source, and fetch again. A reset breaks
the stream's central assumption. Without a generation marker the client cannot
tell a deliberate invalidation from a gap, a server restart, or a rewind.
Restarting `sequence` at zero lets stale deltas apply; reusing passing ids lets
old rows mix into the new fold; a fetch still in flight can write pre-reset data
after the reset commits.

## Decision Drivers

- Unambiguous invalidation: clients must know to discard history, not merge.
- Safe resume after a reset, disconnect, or server restart.
- Keep ADR 0009's fold and correction semantics unchanged.
- Retain voided rows for audit without ever serving them.
- One cheap check on every frame.

## Considered Options

1. A per-race epoch in every snapshot and delta; reset bumps the epoch and
   restarts the sequence within the new epoch.
2. Reset the sequence to zero and rely on a lower number to signal a reset.
3. A global server generation that invalidates every race at once.
4. Delete the race row and create a new race id.

## Decision

Chosen option: "Option 1". It adds a generation boundary around the ADR 0009
stream without changing event schemas or the fold.

**Envelope.** Every snapshot and delta carries:

```
{:race/id        "..."
 :stream/epoch   3
 :stream/sequence 128
 :stream/live    true
 :events         [...]}
```

- `:stream/epoch` is a per-race integer, starting at 1. A reset increments it by
  one. It is monotonic and never reused.
- `:stream/sequence` starts at 1 in each epoch and increments per appended
  event. Event identity is `(race-id, epoch, sequence)`; a passing id is only
  unique within an epoch.
- The SSE `id:` field is `"<epoch>:<sequence>"`, which is also the value of
  `Last-Event-ID` on reconnect.

**Resume and delivery.** The server always sends a snapshot before any delta of
a new epoch.

- Same epoch, contiguous or replayable sequence: send the delta.
- Same epoch, gap too large: send a snapshot.
- Different epoch (client behind or ahead): send a snapshot for the current
  epoch. Never replay across epochs.

**Client rule.** Keep `(epoch, sequence)` per race.

- Lower epoch than local: ignore the frame.
- Higher epoch than local: discard the race's fold and event history, adopt the
  snapshot, then continue.
- Same epoch: ignore `sequence` at or below the local value; apply the next one;
  on a gap, request a snapshot.

Everything else about the fold, corrections, and time travel is unchanged
(ADR 0009). Only the generation check is new.

**Reset operation (server).** Resetting is admin-only and audited (UX 0006).

1. Acquire the race's advisory lock.
2. Stop the poller and drain or abort the in-flight fetch. Writes are fenced by
   the epoch captured when the fetch started: a result tagged with an older
   epoch is discarded, never merged.
3. In one transaction, bump `epoch`, reset `sequence`, and mark the prior
   epoch's rows voided.
4. Broadcast a snapshot for the new epoch to connected clients. The new epoch in
   the snapshot is the reset signal; no separate control frame is needed.

**Storage.** Rows from ADR 0012 and ADR 0017 carry the epoch. Unique keys
include it: `(race-id, epoch, sequence)` and `(race-id, epoch, event-id)`.
Current reads filter on the race's current epoch. Old epochs remain for audit
and debugging, are never served, and can be purged later. Snapshot caches and
materializations are keyed by `(race-id, epoch)`. HTTP payloads that carry
snapshot-like data include the epoch.

Re-onboarding an archived race with a corrected source is a reset, not an
in-place edit.

## Consequences

### Positive

- Reset is unambiguous; stale deltas cannot apply after an epoch change.
- Resume is safe across resets, disconnects, and server restarts.
- Voided data stays available for audit without leaking into the current fold.
- Gap handling simplifies: an epoch mismatch always means "send a snapshot".
- ADR 0009's event schemas and corrections stay intact.

### Negative

- Every frame, cache key, and event index grows by one field.
- The SSE event id format and `Last-Event-ID` parsing change.
- Clients must implement the epoch check and discard local history on change.
- Reset must fence in-flight writers or the new epoch can be contaminated.

### Neutral

- Sequence numbers are now epoch-local; always qualify them with the epoch.
- ADR 0009's resume rule becomes: epoch change or sequence gap sends a snapshot.
- Resets could be recorded in an admin audit table, not in the event stream.
- Purging voided epochs is a later operational choice.

## Links

- Related ADRs: 0004 (SSE and `Last-Event-ID`), 0009 (live state contract),
  0012 (persistence), 0017 (snapshot storage and fetch engine)
- References: UX 0006 (admin onboarding and activation), R6 in `REQUIREMENTS.md`
