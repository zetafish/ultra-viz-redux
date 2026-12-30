# 0017. Snapshot storage and fetch engine

- Status: superseded by 0029
- Date: 2026-12-06
- Deciders: <names>
- Scope: backend

## Context and Problem Statement

The server mirrors each race from an external source. A snapshot is the full
race state as the source knows it at fetch time: a `uv2.schema/Snapshot` of
runners and passings (ADR 0009). Snapshots must be served whole or as
projections, refreshed while a race is live, and frozen once it finishes.
ADR 0009 defines the wire contract (snapshot plus sequenced deltas, client owns
history) but not where the server keeps its current fold, how it refreshes it,
or what it stores. The raw raceresult payload is large (about 1–2 MB per race
in `resources/fixtures/`), and a naive refresh refetches every participant's
details on every tick.

## Decision Drivers

- One authoritative current fold per race; clients time travel locally
  (ADR 0005, ADR 0009), so the server needs the fold, not repeated snapshot
  versions.
- Refresh cost: poll the list cheaply and fetch details only for changed
  participants.
- Atomic publish: readers see a complete snapshot or the previous one, never a
  half-written merge.
- Deterministic tests without the live source.
- Small team operation on an existing PostgreSQL deployment (ADR 0012).

## Considered Options

1. Store the current fold as normalized PostgreSQL rows (runners and passings),
   with an optional derived JSONB snapshot and the raw fetch retained
   alongside, and a poller behind `Source` and `SnapshotStore` protocols.
2. Keep every snapshot version (history) in PostgreSQL.
3. Store snapshot JSON files in object storage as the primary store, with a
   database index.

## Decision

Chosen option: "Option 1". It implements ADR 0009's server side without
changing the wire contract.

**Storage model.** Store the current fold as its parts, not as repeated whole
copies:

- passings as rows in the append-only events table from ADR 0012, keyed by a
  stable `:passing/id` with a per-race sequence, validated with Malli
  (ADR 0002) before write; corrections are new rows that reference the
  original, per ADR 0009;
- runner metadata as small rows keyed by `(race-id, runner-id)`, upserted only
  when the source changes them;
- race state (`:not-started`, `:active`, `:finished`), `fetched-at`, and source
  watermarks (list `mid`, per-runner detail `checksum`/`mid`) on a race row, so
  a restart can resume incrementally;
- optionally the last raw fetch payload, for re-parsing after adapter changes.

The current `Snapshot` is derived by folding the passing rows (latest version
per id) with runners. A JSONB copy of that snapshot may be materialized as a
cache for finished races or repeated cold reads, but it is not the write path.

Raw payloads stay in PostgreSQL initially (JSONB, TOAST handles a few MB). Move
them to object storage and keep a pointer only if retention or size demands it.

PostgreSQL caps a JSONB value at about 255 MB. This bounds only the materialized
snapshot cache, built from the rows. Current fixtures are 1–2 MB (roughly 230
bytes per passing; the 2026 fixture has 116 runners and 9,910 passings). A
worst-case 6-day, 200-runner race at 12 passings per hour is about 80 MB, still
under the cap but large enough that the cache should be optional. If a race
approaches the cap, leave it unmaterialized and assemble from rows, or shard the
cache per runner. Raw payloads above a configured threshold move to object
storage with a pointer.

**Latest-only, stored as parts.** The server keeps the current fold, and each
passing is stored once; there are no repeated whole-snapshot versions. Clients
keep the event history they received. On connect or after a gap, send the
folded snapshot with its version; to resume, replay events above the client's
sequence from the events table, or send a fresh snapshot when the gap is too
large (ADR 0009). Corrections are new passing rows referencing the original;
delete only what the source reports as gone, never because a row briefly
disappeared.

**Write path and MVCC.** A 6-day race with 200 runners on a 1 km loop sees
roughly 5–12 passings per runner per hour: about 144,000 passings (roughly
33 MB) to 346,000 passings (roughly 80 MB). Rewriting that as one JSONB row
every 10 s is about 52,000 updates, so 1.7–4.1 TB of heap and WAL churn over
the race, plus a full TOAST rewrite and a detoast on every read. Writing rows
instead costs one small insert per new passing, under 100 MB in total, and an
occasional runner upsert. The poller keeps the fold in memory, diffs the merged
source into new and corrected events, and writes those in one transaction per
tick. Poll cadence does not imply write cadence: a tick with no change writes
nothing, and at peak a tick is only a handful of rows.

**Stable identity.** Add `:passing/id` to `uv2.schema/Passing` so writes and
corrections are idempotent keyed events. The source triple (runner-id,
point-id, n) is not enough if a source renumbers or corrects a lap.

**Fetch engine.** A donut.system component (ADR 0011) polls races, guarded by a
PostgreSQL advisory lock so only one instance fetches. Transitions:

- *not started*: poll configuration slowly; no detail fetches; empty passings.
- *active*: poll the list with `mid`; for rows whose participant changed, fetch
  that participant's view with `checksum`/`mid` and merge. Retain per-runner
  detail watermarks on the race row.
- *finished*: one final full detail pass, mark `:finished`, stop polling, serve
  a materialized snapshot as a static blob with `live:false`.

Pipeline: fetch, validate, diff into new and corrected events, write only those
rows in one transaction with the version bump, then publish deltas. Single
writer per race avoids compare-and-swap races.

**Failure handling (seam now, policy later).** On fetch, parse, or validation
failure, keep the last good snapshot, record the failure, back off, and mark the
race degraded. Never publish a partial snapshot.

**Why not object storage as the primary store.** A single-key PUT is atomic
and strongly consistent, but a publish is not one key: a snapshot plus a
version or pointer, and shards if the snapshot is split. Object storage has no
multi-object transaction, no lock, and no join with the delta publish. Two
pollers, or a slow writer that retries after its PUT already succeeded, can
leave the pointer on an older version while a newer body sits in the bucket. A
reader can fetch a new manifest and then old or expired shards, producing a
fold that never existed at any instant. Lifecycle expiry can delete a version
between resolving the pointer and reading it. A crash between the object write
and the SSE/delta publish either hides a version or announces one that was
never stored. Each needs a conditional pointer write, immutable versioned keys,
reader retries, an external lock, an outbox, and GC coordination: a database
with extra steps. In PostgreSQL the row writes and the version bump share one
transaction and one advisory lock, and a crash before broadcast is repaired by
replay from the events table.

**Retrieval.** The full snapshot is the primary read; assemble it from rows and
cache it per serving instance, or serve the materialized copy for finished
races. Projections are pure functions over the snapshot and are not stored; the
SPA already mirrors the whole race, so server projections exist only for public
JSON edges.

**Testing.** Define `SnapshotSource` (fetch returns state, snapshot, watermarks,
raw) and `SnapshotStore` (load fold, append events, race metadata, publish). A
scripted fixture source
replaying the existing raw/parsed fixtures lap by lap covers incremental
refresh, state transitions, versions, deltas, and resync deterministically. A
fake raceresult HTTP server is deferred until concurrent races or network
failure behavior needs it.

## Consequences

### Positive

- Writes are proportional to new passings, not to race size: no multi-megabyte
  row rewrites and little heap, WAL, or TOAST churn.
- Each passing is stored once; there are no snapshot versions to retain, prune,
  or back up.
- Deltas and gap replay come from the events table, so a crash after commit
  repairs on reconnect.
- Incremental refresh avoids refetching every participant each tick.
- The source protocol gives deterministic tests and a dev fixture path.

### Negative

- Cold snapshot reads assemble from rows; large folds need a per-instance cache
  or a materialized copy.
- Latest-only means the server cannot answer "state at past T"; that capability
  remains client-side by design.
- Corrections add rows; the fold must pick the latest version per passing id.
- Raw retention in PostgreSQL adds row size; it may need to move to a bucket.

### Neutral

- Multi-instance fan-out is a follow-up: non-polling instances load rows and
  cache the fold, and deltas can move over PostgreSQL `LISTEN`/`NOTIFY` or a
  message bus (ADR 0004).
- Materializing the snapshot for cold reads is optional and versioned; never
  serve a cache older than a client's sequence.
- A high-end full snapshot is about 80 MB before compression; Transit with
  compression (ADR 0001, ADR 0009) and per-instance caching matter for cold
  reads, initial loads, and reconnects.
- Normalized passings drop the list row's official total, which includes a
  partial final lap. A separate finish/result record is a follow-up if finished
  results need that distance.
- `:passing/id` and the `Source` schema key fixes are prerequisites.

## Links

- Related ADRs: 0002 (Malli), 0003 (shared `.cljc`), 0004 (SSE), 0005 (Reagent
  and re-frame), 0009 (live state contract), 0011 (system composition), 0012
  (persistence and migrations)
- References: `docs/sources/raceresult.md` (list `mid`, view `checksum`),
  `resources/fixtures/`, `bb test`
