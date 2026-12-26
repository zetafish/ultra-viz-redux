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

- **Button label.** The `Laps` button (race page) and `Pace` button (runner
  page) share the view id `:pace`, so the renderer and stored mode are shared
  with timed races.
- **Pace view.** The axis becomes one fixed-width cell per lap; each cell is one
  hour. A backyard ultra is open ended, so the strip spans a league of laps that
  snaps up as the race runs: 24, 48, then 72 and every 24 after. Under the
  time cursor the league follows the simulated moment, so traveling back shows a
  smaller window. Cells keep a readable width early instead of stretching across
  the whole strip, and a runner crossing a league boundary is a one-time axis
  rescale. Every lap cell is
  the same width regardless of lap time, so the strip reads as an hourly
  barcode. As in the timed pace view, each row also shows the
  runner's `Laps` and `Distance (km)` totals before the strip. Color carries the
  comparison, using the existing
  own-median or field-median lap-pace buckets; a runner who stops leaves blank
  space after their last lap instead of outlined empty cells. Cells are labeled every six laps. The tooltip
  names the lap, lap time, pace per km, and the time left before the next hour
  start. A third color mode, `Margin`, tints each cell by the average time to
  spare across the last three yards: near-white at eighteen minutes or more,
  stepping in three-minute bands above ten minutes, then two-minute bands down
  to dark red under two minutes. The dark theme flips the ramp's luminance, as
  the pace ramps do (UX 0007): eighteen minutes or more sits closest to the page
  background (dark) and under two minutes is the brightest red, so the
  near-miss end stays the most prominent in both themes. In this mode only, when the last two yards
  average three minutes or more slower per lap than the six before, the bottom
  half of those lap cells is shaded darker in the light theme and lighter in the
  dark theme, so a deceleration shows inside the strip. The legend adds a `slowing lap` entry (half-shaded swatch) while Margin
  is selected. Margin answers a different question than pace: not how fast the
  lap was, but how close the runner is to missing the next hour.
- **Ranking view.** The empty `Rest (m)` column is dropped and a `To spare`
  column shows `60:00 - last lap` for the last completed lap. Runners on the
  same lap share a position (standard competition ranking, so the next distinct
  lap count skips ahead), because in a backyard ultra surviving the same number
  of hours is the same result.

The runner page shows `Pace` and `Time` for BYU; the projection is meaningless
when each lap restarts the clock, so there is no `Projection` switch. Timed
races keep the current shared-clock strip and `Rest (m)` column.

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
