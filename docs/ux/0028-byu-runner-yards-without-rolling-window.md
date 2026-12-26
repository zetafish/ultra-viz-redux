# 0028. No rolling window on the runner Pace and Time views for backyard ultras

- Status: accepted
- Date: 2026-12-26
- Scope: interaction
- Related ADRs: 0008 charting library, 0023 format-specific views
- Related UX: 0015 (backyard ultra pace view), 0022 (rolling window for the runner pace chart)

## Decision

The runner detail page of a backyard ultra (`rules/format` is `byu`) does not
show the `Rolling window` control. Its `Pace` view (UX 0015, 0029) always plots
each lap at its own pace, and its `Time` view plots clamped lap duration. A
stored pace-window value from a timed race does not apply to BYU: the chart and
tooltip behave as if the window were 1 lap, with no rolling note.

## Evidence

A BYU is scored on whether each runner finishes their yard within the hour, so
the per-lap pace is the measure that matters. Smoothing across yards hides the
slow lap that risks elimination. Offering a rolling window on the BYU runner
views also leaves a setting whose effect is hard to predict.

## Alternatives considered

1. Keep the rolling window on the Pace view: smooths noise but hides the lap
   that matters for the hourly cutoff.
2. Hide the control but keep applying the persisted window: the chart would
   still smooth with no way for the viewer to reset it.

## Consequences

- Easier: Pace always shows raw per-lap pace for every runner, and Time shows
  clamped lap duration.
- Harder: the pace-window setting is per browser, so switching between timed
  and BYU races changes whether it has an effect.
- Accessibility: the hidden control removes a dead input from the page, and the
  chart description no longer mentions a rolling window for BYU.

## References

- UX 0011 (runner pace chart).
- UX 0015 (backyard ultra pace view and ranking).
- UX 0022 (rolling window for the runner pace chart).
