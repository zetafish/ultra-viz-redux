# 0024. Client time travel folds lap arrays

- Status: proposed
- Date: 2026-12-07
- Scope: cross-cutting
- Related ADRs: 0009 (live state contract), 0017 (snapshot storage and fetch),
  0023 (format-specific views)
- Related UX: 0002 (shared time cursor), 0016 (race timeline slider)

## Context and Problem Statement

R10 lets a viewer scrub the race page back to any earlier moment. ADR 0009 makes
time travel a pure client-side fold over the event log, but it also allows
downsampling for performance. Shipping every passing to the client is the most
faithful fold, yet the standings payload already contains each runner's laps and
is far smaller: measured on Sittard 2026 (116 runners, 9,910 laps), standings is
116 KB (40 KB gzipped) while passings add about 2.3 MB raw (220 KB gzipped). In
the ADR 0017 worst case (6 days, 200 runners) passings reach 33–80 MB against
2–4 MB for the lap arrays.

The lap arrays as they stand are not enough to fold exactly. Summing
`standing/lap-seconds` is about 80 s short of `standing/time-seconds` for 115 of
116 Sittard runners because lap 1 is timed from the mat while elapsed runs from
the gun, and per-lap distance is not sent.

## Decision Drivers

- Exact leaderboard and Laps view at any `T`, with no new endpoint.
- Bounded payload and per-scrub cost for the worst-case race.
- One ranking rule shared by the backend and the client (ADR 0023).
- The live view must keep the server's official totals unchanged.

## Considered Options

1. Put the passing log on the wire and fold it in the client.
2. Fold the per-runner lap arrays already in the standings payload, extended
   with two cumulative arrays taken from the passings.
3. Compute standings at `T` on the server and refetch per cursor move.

## Decision

Chosen option: "Option 2". It keeps ADR 0009's fold model and its downsample
allowance while avoiding a new endpoint and the passing payload.

- The standings payload gains two per-runner cumulative arrays from the
  passings: `:standing/lap-elapsed-s` (elapsed at the end of each lap) and
  `:standing/lap-km` (distance at the end of each lap).
- The client takes `n` as the last lap whose `lap-elapsed-s` is `<= T`
  (binary search), then reports laps `n`, km `lap-km[n-1]`, time
  `lap-elapsed-s[n-1]`, last lap `lap-seconds[n-1]`, and avg pace
  `time / km`. Lap arrays are truncated to `n`, so the Laps view reads as of
  `T`.
- Runners with no lap at `T` are not listed. `rest-m` and official totals apply
  only at the end of the race; before that the row shows no rest and uses
  `lap-km`.
- Rows are re-ranked with the sort and shared-position rule moved to a shared
  `.cljc` namespace, so the backend and the client cannot diverge.
- Live mode (no cursor) skips the fold and renders the server rows unchanged.

ADR 0009's passing-log contract stays the target for R7 live deltas. This ADR
narrows only how the race page obtains the history it folds.

## Consequences

### Positive

- One-time payload stays close to today's standings, and per-scrub cost is a
  binary search per runner plus a re-rank, well under 5 ms.
- The fold is exact, including the gun-vs-mat offset and per-lap distance.
- No new endpoint and no client copy of the passing log.

### Negative

- Two more arrays per runner in the standings payload (about +150 KB raw on
  Sittard 2026, estimated).
- The cursor resolves at lap ends, not at arbitrary instants.
- The WIP live feed must keep the arrays current when deltas land.

### Neutral

- The ranking rule moves from `uv2.app.standings` to shared `.cljc`.
- Runner-page charts and click-to-pin remain future work.

## Links

- Related ADRs: 0009, 0017, 0023.
- Related UX: 0002, 0016.
- `docs/sources/raceresult.md` (lap rows and loop distance).
