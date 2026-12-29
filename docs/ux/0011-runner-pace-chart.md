# 0011. Runner pace chart

- Status: accepted
- Date: 2026-12-06
- Scope: visual
- Related ADRs: 0008 charting library

## Decision

The runner detail page shows a chart under the header, above the stat tiles.
A switch selects the series or a table: timed races offer
`[Splits] [Laps] [Pace] [Projection] [Distance] [Gap]` (0027, 0030), distance
races omit `Laps`, and the selected series is plotted on the ECharts canvas:

- x-axis: elapsed race time at each completed lap, starting at 0 and ending at
  the runner's total lap time, with 12 evenly spaced labels and the origin label
  hidden (a 24-hour race shows `2h` through `24h`, two hours apart);
- y-axis: lap pace in minutes per km, bounded below by the fastest lap and above
  by the slowest lap within three times the runner's median lap pace;
- one line with a point per lap and an axis tooltip showing the lap number, its
  lap time, and its pace, in the compact `Lap 15 · 10:21 · 5:06 /km` form used
  by the standings lap bars;
- laps slower than that bound (stops at an aid station, a long rest) are drawn
  as a small triangle on the top edge, labelled with their real pace, so they
  cannot flatten the rest of the chart;
- each such lap also shades a gray, full-height column over its pause interval,
  from the previous lap's elapsed time to the slow lap's elapsed time, in both
  views;
- `Pace` plots each lap's pace; `Projection` plots the projected finish from the
  cumulative pace, with slow-lap segments dotted, as described in 0014;
  `Distance` plots cumulative distance over time, as described in 0019;
  `Gap` plots the signed distance difference against compared runners, as
  described in 0020;
- an open circle at the runner's fastest lap, filled with the page background so
  the line does not show through it;
- line and axes use the theme tokens so day and night both read correctly, and
  the chart re-applies options when the theme changes.

The chart has an accessible label summarising its contents, including the open
circle for the fastest lap and any laps above the visible range; the runner
stats remain the textual alternative.

## Evidence

A runner page is for inspecting one runner's shape over the race. Plotting pace
against time makes early and late slowdowns, recoveries, and stop-and-go
stretches visible at a glance, which the aggregate stats cannot show. The tight
y-bounds requested for the runner's own laps use the full vertical space instead
of hiding variation in a 0-to-max scale.

Bounding the axis exactly by the slowest lap breaks once a stop is recorded as a
lap: a 1:56:40 lap at Sittard pushes the axis to many times the normal pace, so
every ordinary lap collapses into a thin band at the bottom. A median-relative
cap keeps the axis on the runner's working pace, while the off-scale triangles
keep the stops discoverable instead of deleting them.

In Projection a stop bends the projection down, which can be mistaken for a real
worsening of pace. Drawing the segment through the slow lap dotted, and shading
a gray column over the same interval, makes it read as time stopped rather than
pace drifting.

## Alternatives considered

1. Lap number on the x-axis: hides when laps happened and compresses rest
   periods, so it does not show time loss.
2. Shared 0-to-slowest y-axis across runners: comparable across pages but
   flattens each runner's variation.
3. A separate chart page: adds navigation for one chart that belongs beside the
   stats.

## Consequences

- Easier: spot pacing shape and relative slowdowns without reading each lap.
- Harder: chart options must read CSS tokens at render time to follow the theme;
  canvas output needs the textual stats and aria description for accessibility.
- The median-relative cap is a heuristic: a runner whose whole race is unusually
  slow still gets a full-range axis, because the cap moves with the median.
- The gray pause column uses the `--pause-band` theme token and draws through
  the ECharts `markArea` component, which must be registered in the modular
  build.
- The mode persists in `localStorage` under `uv2.runner.chart-mode`.
- The switch now also hosts the `Projection` view; see 0014.
