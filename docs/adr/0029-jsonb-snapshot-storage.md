# 0029. Snapshot storage: one JSONB snapshot per race

- Status: accepted
- Date: 2026-12-30
- Deciders: <names>
- Scope: backend

## Context and Problem Statement

ADR 0017 chose to store passings as append-only event rows and derive the
snapshot from them. It rejected rewriting one JSONB value because of write churn
in the worst case. The code stores one JSONB snapshot per race and epoch instead.
We need to settle this before building live polling (R7).

We do not need a history of corrections: only the source's current state matters.

## Decision Drivers

- Smallest amount of work for R7
- Acceptable write and read cost for the races we follow
- Sources return current state, not a stream of changes
- No requirement to show what was corrected or when

## Considered Options

1. One JSONB snapshot per race and epoch, replaced on change
2. Append-only event rows, as ADR 0017 decided

## Decision

Chosen option: "One JSONB snapshot per race and epoch", because it is built, its
cost is acceptable at a one-minute write limit, and nothing needs what event rows
add.

Measured on 2026-12-30 for our largest race, EMU 6-Day 2026 (108 runners, 64,717
passings): 12 MB as text, 1.6 MB as stored by PostgreSQL after compression.
Writing it every minute for six days is about 7 GB of table writes, or roughly
twice that with WAL. ADR 0017's estimate of terabytes assumed 80 MB snapshots,
no compression, and a write every 10 seconds.

**Storage.** The `snapshot` table holds one row per `(race_id, epoch)`. A write
replaces the whole value in one statement, so readers see the old snapshot or the
new one. Corrected laps overwrite the old values.

**Polling (R7).**

- Run one poller per race. If more than one backend instance runs, guard it with
  a PostgreSQL advisory lock.
- Keep the last raw fetch in memory and pass it to `Source/fetch` as `previous`,
  so adapters can skip unchanged data. After a restart, do one full fetch.
- Write only when the source changed, and at most once a minute per race.
- When the race finishes, do one final full fetch, store it, and archive the race.

**Reads.** Cache derived standings in memory, keyed by race, epoch, and
`fetched_at`, so requests do not parse the snapshot each time.

**Failures.** If a refresh fails to fetch, parse, or validate, keep the last good
snapshot, record the error, and back off. A refresh never replaces a complete
snapshot with a partial one. ADR 0026 covers partial snapshots during a race's
first sync.

This amends three accepted ADRs. The rest of each stands:

- 0009: the server keeps no event log or correction events, so it cannot replay
  missed events. The client still derives past state with a pure fold.
- 0012: there is no `events` table.
- 0024: passing-level deltas are no longer the target for R7.

## Consequences

### Positive

- R7 needs a poller and a cache, but no new table, diffing, or migration.
- One read returns the whole race.

### Negative

- Correction history is lost and cannot be recovered later.
- Every change rewrites the whole snapshot, and the old versions need vacuuming.
- The server cannot replay deltas. A client that missed an update refetches the
  full standings, 1.5 MB for EMU 6-Day 2026.

### Neutral

- How viewers receive live updates is not decided here. ADR 0004 (SSE) stands,
  but a feed built on this storage sends a new snapshot or a change notice, and
  the sequence rules in ADRs 0009 and 0018 need revisiting then.
- Revisit event rows if we need correction history or deltas, or if snapshot
  writes become too slow. Runner id plus lap number is unique in our six largest
  races, but a correction that inserts or removes a lap shifts later numbers.

## Links

- Supersedes: 0017 (snapshot storage and fetch engine)
- Amends: 0009 (live state contract), 0012 (persistence), 0024 (client time
  travel)
- Related ADRs: 0004 (SSE), 0018 (epoch and reset), 0026 (incremental sync)
- References: `REQUIREMENTS.md` R6 and R7
