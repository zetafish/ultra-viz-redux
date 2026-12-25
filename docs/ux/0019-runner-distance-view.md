# 0019. Runner distance view

- Status: accepted
- Date: 2026-12-22
- Scope: visual
- Related ADRs: 0008 charting library
- Related UX: 0011 (runner pace chart), 0014 (runner projection view)

## Decision

The runner chart switch adds a third view; it now offers
`[Splits] [Pace] [Projection] [Distance] [Gap]` (see 0020 for `Gap` and 0027
for `Splits`).
`Distance` plots the runner's cumulative distance over elapsed race time, with
one point per completed lap. The x-axis is the same elapsed-time axis as the
other views. The y-axis starts at zero and uses round kilometre bounds, shared
by the primary runner and every compared runner so their progress is directly
comparable. Each compared runner draws the same cumulative-distance line in its
legend color.

Laps slower than three times the median pace split the line into a dotted run,
and every pause keeps its gray band. The hover shows one row per runner in the
compact `Lap 15 · Name · 48.4 km` form. The chart uses recorded lap elapsed
times and cumulative lap distances when the standings payload carries them;
older rows without those arrays fall back to accumulated lap times and
lap-pace distances.

The mode persists under `uv2.runner.chart-mode` as `distance`. A stored
`cum-pace` value still opens `Projection`.

## Evidence

Distance answers the progress question that Pace and Projection do not: where
the runner actually was at each moment, without extrapolating to the finish.
Start/finish gaps and fade become visible as the slope of the cumulative line,
and comparing runners shows whether a lead came from a faster early pace or a
stronger late segment. A zero-based shared kilometre axis keeps the comparison
honest instead of rescaling each line to its own maximum.

## Alternatives considered

1. A step line that jumps at each lap end: exact lap distance, but hides the
   elapsed time spent covering each lap and makes pauses look like flat steps.
2. A per-row normalized axis: shows shape but destroys cross-runner distance
   comparison.
3. Omitting pauses and slow markers: simpler, but a stop would look like a
   normal slower segment instead of stopped time.

## Consequences

- Easier: see earned distance over time and compare progress across runners.
- Harder: the chart now carries both recorded and fallback lap-distance paths,
  and the ECharts option has three view branches that must share pause and
  tooltip behavior.
- Accessibility: the chart's aria label names cumulative distance over elapsed
  time; the stats and Ranking view remain textual alternatives.

## References

- UX 0011 (the shared runner chart shell).
- UX 0014 (projection and slow-lap styling).
