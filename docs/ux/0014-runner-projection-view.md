# 0014. Runner projection view

- Status: accepted
- Date: 2026-12-07
- Scope: visual
- Related ADRs: 0008 charting library

## Decision

The runner chart switch offers `[Splits] [Pace] [Projection] [Distance] [Gap]`;
see 0027 for `Splits`, 0019 for `Distance` and 0020 for `Gap`. `Projection` replaces the former `Cum Pace` view.

`Projection` plots the distance the runner would finish with if the cumulative
pace at each lap held until the end of the race. For a 24-hour race the
projection is `86400 / cumulative pace`; the point rises when the runner's
average pace improves and falls when it slows. The x-axis is elapsed race time,
as in the `Pace` view.

The same line is read through two y-axes. The left axis labels the cumulative
pace for each height, and the right axis labels the projected distance in
kilometres. The right axis uses round kilometre bounds; the left axis labels are
the reciprocal pace at the same heights, so they are not evenly spaced. The
primary runner and every compared runner draw on the shared axes, with the usual
colors and legend.

Laps slower than three times the median pace split the line into a dotted run,
and every lap has a visible point, as the old `Cum Pace` view did. Pauses remain
shaded gray, so a stop reads as stopped time rather than as a real change in
pace. The hover shows one row per runner in the compact
`Lap 15 · Name · 4:21 /km · 331 km projected` form.

The mode uses the persisted chart-mode key. Stored `cum-pace` values open
`Projection`, so existing readers keep the same curve; `distance` now opens the
Distance view (0019).

## Evidence

`Cum Pace` already showed the running average pace, but it stopped short of the
question a timed race asks: what is this pacing worth at the finish? Projecting
the finish from the same cumulative pace answers that directly. A runner who
fades shows a projection falling away from the early line; a steady runner holds
a flat projection. Comparing runners turns the chart into projected finishing
gaps rather than current position.

The left axis carries the cumulative pace reading from `Cum Pace`, so keeping
both modes would plot the same line twice, once without the projection. One line
with two axes avoids that duplication: every height is a pace on the left and
the projected distance it implies on the right. The projection defines the
spacing, so its axis stays round and the pace labels absorb the reciprocal
spacing.

## Alternatives considered

1. Keeping `Cum Pace` beside `Projection`: the left axis already shows the same
   cumulative pace, so the two modes would duplicate one line.
2. Cumulative distance so far: reads as progress, not as a forecast, and adds
   little over the lap count.
3. Two lines, one pace and one projection: duplicates the same data and doubles
   the lines when runners are compared.
4. Pace on the primary axis with a projection label at each pace tick: keeps
   pace labels round, but makes the right axis run backwards, with larger
   projected distances lower on the chart.

## Consequences

- Easier: see whether a pace is sustainable and how the expected finish moved.
- Harder: the projection needs a race duration. Timed races use
  `rules/duration-h`; other races fall back to the longest elapsed among the
  plotted runners.
- The left pace labels are uneven because they are `duration / projected km`;
  the right axis carries the round scale.
- The y-axis bounds round outward to a nice kilometre step, so there can be a
  little headroom above and below the lines.
- Dotted slow laps reuse the slow-index computation that already drives the
  `Pace` triangles and pause bands.
- Accessibility: the aria description names the projection, the compared
  runners, both axes, and the dotted slow-lap segments; the stats remain the
  textual alternative.
