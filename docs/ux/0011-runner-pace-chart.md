# 0011. Runner pace chart

- Status: accepted
- Date: 2026-12-06
- Scope: visual
- Related ADRs: 0008 charting library

## Decision

The runner detail page shows a chart under the header, above the stat tiles.
The first chart is `Pace`, plotted on the ECharts canvas:

- x-axis: elapsed race time at each completed lap, starting at 0 and ending at
  the runner's total lap time, with 12 evenly spaced labels and the origin label
  hidden (a 24-hour race shows `2h` through `24h`, two hours apart);
- y-axis: lap pace in minutes per km, bounded exactly by the slowest and fastest
  lap pace in the runner's laps;
- one line with a point per lap and an axis tooltip showing elapsed time and
  pace;
- an open circle at the runner's fastest lap, filled with the page background so
  the line does not show through it;
- line and axes use the theme tokens so day and night both read correctly, and
  the chart re-applies options when the theme changes.

The chart has an accessible label summarising its contents, including the open
circle for the fastest lap; the runner stats remain the textual alternative.

## Evidence

A runner page is for inspecting one runner's shape over the race. Plotting pace
against time makes early and late slowdowns, recoveries, and stop-and-go
stretches visible at a glance, which the aggregate stats cannot show. The tight
y-bounds requested for the runner's own laps use the full vertical space instead
of hiding variation in a 0-to-max scale.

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
- Follow-up: the area can host more chart types (for example elevation) behind
  a `[Pace]` selector.
