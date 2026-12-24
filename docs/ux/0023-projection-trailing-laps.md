# 0023. Trailing-lap average for the runner projection

- Status: accepted
- Date: 2026-12-24
- Scope: interaction
- Related ADRs: 0008 charting library
- Related UX: 0014 (runner projection view), 0022 (rolling window for the runner pace chart)

## Decision

When `Projection` is the active runner chart view, a control reads
`Average pace over last [ ] laps` above the chart. It is a number input with a
minimum of one lap; leaving it blank means all laps and keeps the existing
cumulative-pace projection. A positive integer `N` projects each lap by keeping
the distance already covered at that lap and extrapolating the remaining race
time at the duration-weighted average pace over the trailing window of up to
`N` laps ending at that lap, instead of at the average pace since the start of
the race.

The setting applies to the primary runner and every compared runner, using
each runner's own laps, and persists in `localStorage` under
`uv2.runner.projection-window`. It is independent of the pace chart's
`Rolling window`; changing one does not change the other. Slow-lap detection
and pause bands still come from raw per-lap paces. Dotted slow segments and the
visible point per lap stay as in 0014.

In cumulative mode the left axis still labels pace and the right axis projected
distance. Once a trailing window is active the left pace axis is removed and a
single vertical `Projected` axis labels kilometres: the projection now mixes
the distance already covered with the remaining time at the trailing pace, so a
projected height no longer has one pace value across laps. The hover carries
the trailing pace used, adding `(last N laps)` after it, and the chart's
accessible description names the window and says that the hover shows the pace
used.

## Evidence

The cumulative projection answers what the whole race so far is worth at the
finish, but a runner who has recently sped up or faded moves it slowly because
early laps carry the same weight forever. Projecting from the trailing average
answers the different question of what the current pace is worth, and a free
`N` covers races from short track laps to 24-hour loops. Only the remaining
time is extrapolated; distance already covered is never rewritten, so the
projection starts from where the runner actually is. Leaving it blank by
default preserves the existing curve and keeps 0014's reading intact.

## Alternatives considered

1. Reusing the Pace view's rolling window: conflates smoothing the displayed
   lap paces with choosing a projection forecast, and would make a smoothing
   control change the projection too.
2. Fixed preset windows: easier to scan, but rule out useful sizes for races
   with very short or very long laps.
3. Centered window or partial trailing laps: looks ahead of the current lap or
   changes early-race behavior; a trailing window of available laps is simple
   to read.

## Consequences

- Easier: judge whether the recent pace is sustainable and how the expected
  finish moves with it.
- Harder: one more persisted view setting; a small `N` reacts noisily to a
  single fast or slow lap, including rest laps.
- Accessibility: the control has a visible label and accessible name, the
  aria description and hover state name the active window, and the trailing
  mode keeps a single labelled projected-distance axis instead of a misleading
  pace scale.
