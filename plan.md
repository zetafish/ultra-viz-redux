# Plan: time travel on the race page

Scrub the race page back to any moment and see the standings and Laps view as
they were then. Implements UX 0002 for the race page only.

## Progress

- [x] 1. ADR 0024 (proposed): client time travel folds lap arrays
- [x] 2. UX 0016: race timeline slider
- [x] 3. REQS.md: R10 "Race page time travel"
- [x] 4. Share the ranking in a pure `.cljc` namespace
- [x] 5. Backend payload: add `lap-elapsed-s` and `lap-km`
- [x] 6. Fold: add `standings-at` and its tests
- [x] 7. Route: optional `?t` query on `::race`, clamped
- [x] 8. Race model: `table-rows` from folded rows; add `race-max`
- [x] 9. Slider unit: pure view + component wiring
- [x] 10. Laps view: fixed axis, truncation as of T
- [x] 11. e2e: `?t=` load, drag updates URL, End returns live

All steps implemented. The e2e scenario is added but needs the dev stack
(`bb dev`) running to execute.

Follow-up fix: BYU rows share positions, so keying table rows by `position`
collided and React only updated one row per group while scrubbing. Rows are now
keyed by runner id (`shared-position-row-keys-test`).

## Decisions (agreed)

| Topic | Decision |
|---|---|
| Scope | Race page only: Ranking table and Laps (Yards) view. Runner page stays at "now". |
| Fold source | Client folds the per-runner lap arrays already in the standings payload. No new endpoint, no passings on the wire. |
| Control | Timeline slider bar under the race header, plus a `Live` button. |
| URL | Pinned cursor lives in the query string: `/race/:event-id?t=<elapsed-s>`. No `t` means Live. |
| Laps view in the past | Laps after T are hidden, same rule as the table. |

### Why lap arrays, not passings

Measured on Sittard 2026 (116 runners, 9,910 laps):

- The standings payload is 116 KB (40 KB gzipped) and already has every lap.
  Shipping passings would add about 2.3 MB raw (220 KB gzipped). In the
  ADR 0017 worst case (6 days, 200 runners) that grows to 33–80 MB, against
  2–4 MB for the lap arrays.
- Per-scrub cost is the same for both: binary search per runner, then re-rank
  116–200 rows, well under 5 ms.

### Gap found and fixed in this plan

Summing `standing/lap-seconds` doesn't give elapsed time. For 115 of 116
Sittard runners it's about 80 s short of `standing/time-seconds` (lap 1 is
timed from the mat, elapsed from the gun). Lap distance isn't sent either.
Fix: the backend adds two cumulative arrays per runner, taken straight from
the passings:

- `:standing/lap-elapsed-s`: `passing/elapsed-s` at the end of each lap.
- `:standing/lap-km`: `passing/km` at the end of each lap.

That's an estimated +150 KB raw for Sittard 2026 (not measured), and it makes
the fold exact.

## Fold at T (pure, `.cljc`)

For each runner, `n` is the number of laps with `lap-elapsed-s <= T`, found by
binary search.

- `n = 0`: the runner isn't listed yet.
- laps `n`, km `lap-km[n-1]`, time `lap-elapsed-s[n-1]`, last lap
  `lap-seconds[n-1]`, avg pace `time / km`.
- `lap-seconds` and `lap-paces` are truncated to `n` (this drives the Laps view).
- `rest-m` and the official `total-km` apply only at the end of the race.
  Before that, show `—` for rest and use `lap-km`.
- Re-rank with the same sort and shared-position rule as the backend.

Live (no `t`) skips the fold and renders the server rows unchanged, so the
official totals stay exact.

## Steps

1. **ADR 0024 (proposed): client time travel folds lap arrays.** It refines
   ADR 0009 for the race page: the client folds per-runner lap arrays from the
   standings payload instead of a passing log. ADR 0009's passing-log contract
   stays the target for R7 live deltas. Update the index in
   `docs/adr/README.md`.
2. **UX 0016: race timeline slider.** Placement, labels, keyboard steps, Live
   button, and fixed Laps axis (see below). Update `docs/ux/README.md`.
3. **REQS.md: add R10, "Race page time travel" (⬜ TODO)**, then 🚧 WIP and
   ✅ DONE as it lands.
4. **Share the ranking.** Move the sort plus `rank-rows` out of
   `src/clj/uv2/app/standings.clj` into a pure `.cljc` namespace, for example
   `src/cljc/uv2/model/standings.cljc`. Backend `derive-standings` calls it, so
   there's one ranking rule (ADR 0023).
5. **Backend payload.** In `uv2.app.standings/lap-stats-by-runner`, also emit
   `lap-elapsed-s` and `lap-km`. Extend `test/uv2/app/standings_test.clj`.
6. **Fold.** Add `standings-at` (rows, T, format) to the shared namespace from
   step 4, using the rules above. Test it in `.cljc` with: T before any lap; T
   mid-race, including a lead change and shared BYU positions; T at the end
   (matches the server rows); a runner with no laps.
7. **Route.** Add an optional `:query [:map [:t {:optional true} nat-int?]]` to
   `::race` in `src/cljc/uv2/routes.cljc`. Add a sub that reads `t` from the
   route match already in `app-db` and clamps it to `[0, race-max]`. The
   cursor isn't stored anywhere else.
8. **Race model.** `uv2.units.race.model/table-rows` takes the folded rows.
   Add `race-max`: timed races use `duration-h * 3600`, otherwise the largest
   `lap-elapsed-s`.
9. **Slider unit.** In `uv2.units.race`, add a pure view of the slider, the
   elapsed readout (`hms`), and the Live button. The component wires a native
   range input:
   - drag: `replace-state` with `?t=`, throttled to one per animation frame;
   - arrow keys ±1 min, Shift+arrow ±1 h (one yard for BYU), Home = 0,
     End = Live (drops `t`);
   - `Live` drops `t`. The pinned state shows as text ("Pinned at 14:32:05"),
     not by color alone.
10. **Laps view.** Keep the time axis fixed to `race-max` so it doesn't
    rescale while scrubbing. Medians, margins, and slowing marks are computed
    on the truncated laps, so they read "as of T".
11. **e2e.** Open the race with `?t=`, check the leader and lap counts. Drag
    the slider and check that the URL updates. Press End and check that `t` is
    gone and the rows match live.

## Out of scope

- Runner page time travel, and chart-driven cursor (click a chart to pin).
- Hover-preview scrubbing from UX 0002. The slider drag is the scrub.
- Live deltas and R7 polling. Live mode keeps today's fetch.
- Passing-level (sub-lap) time resolution. The cursor moves between lap ends.

## Open items to confirm during UX 0016

- Keyboard step sizes (1 min / 1 h are a starting point).
- Whether runners with no laps yet at T are hidden or listed at the bottom
  with `—`. The plan hides them.
