# 0026. Incremental sync progress and intermediate snapshots

- Status: accepted
- Date: 2026-12-25
- Deciders: <names>
- Scope: cross-cutting

## Context and Problem Statement

Activation runs a full source fetch before storing any data. For a race with many
runners and many laps, such as a 6-day event, that fetch can take a long time,
so the race page shows nothing while it runs and viewers cannot tell whether
the race is empty or still syncing. ADR 0017 keeps one current fold per race and
warns against storing repeated whole snapshots.

## Decision Drivers

- Show usable standings as soon as the first runner is fetched.
- Tell viewers that a fetch is still in progress, with progress counts when the
  source can provide them.
- Keep the existing `Source` protocol usable by sources that cannot report
  progress.
- Keep a partial failure recoverable: a partial snapshot must not look like a
  completed fetch.

## Considered Options

1. Optional `ProgressSource` protocol with intermediate snapshot overwrites and
   progress stored on the race row.
2. Block the race page behind a loading state until the fetch finishes.
3. Store every intermediate snapshot as a separate version.
4. Stream raw progress only over SSE without persisting intermediate data.

## Decision

Chosen option: "Option 1". Intermediate snapshots are written to the existing
per-race current snapshot slot, and progress is exposed on the race row.

- Add an optional `ProgressSource` protocol alongside `Source`. Its
  `fetch-with-progress` calls `on-progress` with `[raw progress]` as each unit
  of work completes, where `raw` is accepted by `parse` and `progress` is
  `{:completed n :total m}`. `source/fetch-reporting` falls back to `fetch` for
  sources that do not implement it.
- The Köridő adapter emits progress after the result table is read and after
  each runner's laps are fetched. The intermediate raw payload keeps the result
  rows and only the laps fetched so far.
- Activation parses each progress payload, overwrites the race epoch's current
  snapshot, and records progress on the race row (`sync_completed`,
  `sync_total`). The final fetch overwrites the snapshot again and clears the
  progress fields.
- A snapshot counts as complete only when the race also has `fetched-at` set.
  An error after an intermediate snapshot leaves the partial data visible for
  inspection, but a retry fetches again instead of treating it as already
  fetched.
- The public races payload includes `:race/sync` while progress is known. The
  race page shows a syncing status while activation-state is `fetching`, polls
  the races list and standings every 2 seconds, and stops polling when the
  fetch finishes. Sources without progress still show the generic syncing text.

## Consequences

### Positive

- Standings grow as runners are fetched and viewers see that sync is active.
- Sources without progress work unchanged.
- Partial failures are retryable without a reset.
- Progress survives page reloads and backend restarts because it lives on the
  race row.

### Negative

- Rewriting the current snapshot after each runner is O(n²) serialization and
  JSONB write churn for large races. If this becomes costly, batch progress
  writes by runner count or elapsed time.
- Activation itself is still a synchronous HTTP request; progress is readable
  by other requests, but the admin action stays open until the fetch ends.
- A viewer already on the race page sees `fetching` only after the next races
  refresh or navigation; there is no push channel for sync state yet.

### Neutral

- Moving activation to a background job and streaming sync status over SSE can
  reuse the same progress fields and snapshots.
- Intermediate snapshots contain runners without passings yet; standings derive
  rows only from runners that have at least one passing.

## Links

- Related ADRs: 0009 (live state contract), 0017 (snapshot storage and fetch
  engine), 0018 (race epoch and reset)
- References: `docs/sources/korido.md`, `REQUIREMENTS.md` R6
