# 0015. Backyard ultra pace view and ranking

- Status: accepted
- Date: 2026-12-07
- Scope: visual
- Related ADRs: 0016 (feature units)
- Related UX: 0007 (pace view with lap-duration strip)

## Decision

A backyard ultra (`rules/format` is `byu`) gets its own race-page presentation.
Every BYU lap starts on the hour, so lap durations cluster just under 60 minutes
and the timed-race strip, which sizes bars by lap duration on a shared
multi-hour axis, makes every lap look the same width. For BYU:

- **Pace view.** The axis becomes one fixed cell per lap; each cell is one hour.
  A bar fills the cell by the lap time used, so 43:49 fills about 73% and a
  60:00 lap fills the whole cell. Slowing down shows as bars creeping toward the
  full hour, and a runner who stops leaves empty cells after their last lap.
  Cells are labeled every six laps, and colors reuse the existing own-median or
  absolute lap-pace buckets. The tooltip names the lap, lap time, pace per km,
  and the time left before the next hour start.
- **Ranking view.** The empty `Rest (m)` column is dropped and a `To spare`
  column shows `60:00 - last lap` for the last completed lap.

Timed races keep the current shared-clock strip and `Rest (m)` column.

## Evidence

Observed on Legends Backyard Ultra 2024 (event 286349): 53 winning laps whose
durations range from 43:49 to 51:03. On a 42-hour shared axis each one-hour lap
is a sliver, so differences between runners are hard to read. The hour is the
natural unit of a BYU, and the rule that matters is whether a runner finishes
inside it; showing each lap against its own 60-minute cell makes that limit
visible. The user reported that the current cells all look the same size for
this reason.

## Alternatives considered

1. Keep the shared-clock strip and add lap labels: smaller change, but lap
   lengths still look similar and the hourly cadence is not explained.
2. Fill each cell by time to spare (`60:00 - lap`): emphasizes cushion, but
   longer bars read as "more effort" when they mean less, and the fill no longer
   maps to the hour limit.
3. Add a separate BYU chart type: heavier and duplicates the race-page table.

## Consequences

- Easier: see who is slowing toward the hour cutoff and how many hours each
  runner survived.
- Harder: two pace renderers and two ranking column sets to keep in sync.
- Accessibility: bars keep text tooltips, and the Ranking view stays the
  data-table alternative.

## References

- UX 0007 (the timed race pace strip).
- `docs/sources/raceresult.md` (BYU lap rows and loop distance).
