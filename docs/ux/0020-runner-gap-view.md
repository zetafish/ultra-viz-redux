# 0020. Runner gap view

- Status: accepted
- Date: 2026-12-22
- Scope: visual
- Related ADRs: 0008 charting library
- Related UX: 0011 (runner pace chart), 0013 (runner comparison), 0019 (runner distance view)

## Decision

The runner chart switch adds a fourth view,
`[Splits] [Pace] [Projection] [Distance] [Gap]` (see 0027 for `Splits`).
`Gap` plots the signed cumulative-distance difference between the primary
runner and every runner selected in `Compare with`. Each gap line is sampled at
the merged lap timestamps of the primary runner and that compared runner, so
both runners' lap cadences and stops shape the line. The value is primary
distance minus compared distance: positive means the primary runner is ahead,
negative means behind. A horizontal zero line marks even distance.

The gap is computed by interpolating each runner's cumulative distance between
lap points (starting from zero at elapsed time zero), and holding their last
recorded distance after their final lap. Each compared runner draws one gap
line in its comparison color, and the legend lists only those compared runners.
The primary runner also draws a line at zero in its own color, sampled at the
merged lap timestamps across all plotted runners, so the reference runner is
present on the chart and in the legend. The x-axis is the shared
elapsed race time. The y-axis uses round kilometre bounds covering every gap
line and zero, with signed labels (`+2 km`, `0 km`, `-2 km`). Primary pauses
remain shaded gray.

Gap lines show point markers only at each runner's own lap completions: the
primary runner's markers sit on its zero line, and each compared runner's
markers sit on its gap line. The line itself still bends at the merged lap
timestamps of both runners, but markers do not double up at the other runner's
laps, so long races stay readable. The hover shows one row per runner: the
primary runner at zero and each compared runner's signed gap, in the compact
`Lap 15 · Bert · +1.2 km` form. When no runner is selected, the view shows
`Select at least one runner in Compare with to see the gap.` instead of an empty
axes box. The mode persists under `uv2.runner.chart-mode` as `gap`.

## Evidence

When comparing runners, the absolute distance chart shows two lines and makes
the reader subtract them by eye. A signed gap line turns the comparison into a
direct answer: it shows when a runner gained the lead, whether the advantage is
growing or shrinking, and where a stop opened a gap. Zero-based signed
kilometres keep the measure unambiguous across runners and themes.

## Alternatives considered

1. Time gap at equal distance: useful for road races, but requires inverting
   both runners' progress curves and does not fit the elapsed-time x-axis used
   by the other views.
2. Absolute gap value: hides who is ahead without reading the line color.
3. Only a single current-gap number: loses the history of when the gap opened
   and closed.

## Consequences

- Easier: see who is ahead and when the comparison changed.
- Harder: compared runners need interpolation between lap points, and a runner
  who stops holds their last distance rather than extrapolating.
- Gap needs at least one compared runner; without one the view explains how to
  populate it.
- Accessibility: the aria description names the compared runners and states
  that positive values mean the primary runner is ahead; the tooltip gives the
  signed gap in text.

## References

- UX 0013 (compare runners with others).
- UX 0019 (cumulative distance view).
