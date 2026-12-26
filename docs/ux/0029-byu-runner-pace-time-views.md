# 0029. Backyard ultra runner Pace and Time views

- Status: accepted
- Date: 2026-12-26
- Scope: visual
- Related ADRs: 0008 charting library, 0023 format-specific views
- Related UX: 0011 (runner pace chart), 0015 (backyard ultra pace view), 0028 (no rolling window for BYU)

## Decision

The runner detail page of a backyard ultra (`rules/format` is `byu`) offers
`[Pace] [Time]`, with `Pace` selected by default. `Pace` keeps the existing
raw per-lap pace chart and labels it `Pace`. `Time` plots per-lap duration over
elapsed time, clamping each lap duration to 20-60 minutes on a fixed
20:00-60:00 axis. Missing or nil lap values are omitted instead of being
coerced to a bound. Neither view offers the rolling-window control.

## Evidence

The hourly cut-off is easier to read directly as lap duration than through pace
per kilometre, while the existing pace chart remains the default for comparing
effort across yards. A 20-60 minute range keeps the meaningful hourly window
visible without letting outlier laps flatten the chart.

## Alternatives considered

1. Replace pace with time: loses the existing per-km comparison.
2. Clamp the axis instead of the values: outliers need the same 20-60 window,
   but labels and tooltips would disagree about the displayed lap time.

## Consequences

- Easier: runners close to the hourly limit are readable directly in minutes.
- Harder: missing laps leave gaps in the Time series.
- Accessibility: both views keep the chart description and text tooltip.

## References

- UX 0015 (backyard ultra pace view and ranking).
- UX 0028 (no rolling window on the runner Pace and Time views).
