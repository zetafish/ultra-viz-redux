# 0022. Rolling window for the runner pace chart

- Status: accepted
- Date: 2026-12-24
- Scope: interaction
- Related ADRs: 0008 charting library
- Related entries: 0011 runner pace chart

## Decision

The runner pace view shows a `Rolling window` number input labelled in laps
when Pace is the active chart. It defaults to `1 lap` and accepts any positive
integer. The selected window persists in `localStorage` under
`uv2.runner.pace-window` and applies to the primary runner and every compared
runner in the Pace view.

Each plotted point at lap `i` is the duration-weighted average pace over the
trailing window of up to the selected number of laps ending at lap `i`; early
laps use the available laps from the start of the race. A window of 1 lap
leaves the existing per-lap plot unchanged. Projection, Distance, and Gap keep
using their existing cumulative and per-lap data.

Pause shading and slow-lap detection still come from the raw per-lap paces.
The fastest marker follows the plotted rolling points, and the tooltip adds
`(N-lap rolling)` when the window is larger than 1.

## Evidence

Track races with hundreds of short laps produce noisy lap-to-lap pace swings on
the Pace chart. A trailing rolling average smooths the curve without changing
the underlying race data or the other chart views. Making the window a free
number input lets a viewer choose the smoothing they want instead of forcing a
fixed preset.

## Alternatives considered

1. Fixed preset window sizes: simpler to scan, but rule out useful sizes for
   long races with short laps.
2. Centered window: looks ahead of the current lap and hides recent changes at
   the right edge.
3. Applying the window to every chart view: Projection, Distance, and Gap are
   defined from cumulative distance and should not change with pace smoothing.

## Consequences

- Easier: read pacing trends on high-lap races and compare smoothed curves
  against other runners.
- Harder: the plotted pace and tooltip depend on a view setting; rolling values
  including rest laps can soften a single slow lap when the window is large.
- Accessibility: the control has a visible label and the chart description
  names the active rolling window.
