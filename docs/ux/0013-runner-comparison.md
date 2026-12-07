# 0013. Compare a runner with another

- Status: accepted
- Date: 2026-12-07
- Scope: interaction
- Related ADRs: 0008 charting library, 0016 feature units

## Decision

The runner header shows the runner picker followed by a `Compare with` picker.
Both lists are filterable by name or bib. The compare picker starts empty (shown
as `—`), lists every runner in the race except the current one, and offers
`No comparison` to clear the choice.

Selecting a runner draws that runner's series on the pace chart in both `Pace`
and `Cum Pace` views, on a shared axis whose bounds cover both runners. The
other runner uses the `--chart-compare` token, distinct from the primary
`--link` line, and a legend names both series with their color swatches. The
fastest-lap marker and pause bands stay with the primary runner. The tooltip
shows one line per runner in `Lap N · Name · lap time · pace/km` form, with the
lap number bold.

## Evidence

Comparing two runners on the same axes turns the chart from a single-runner
profile into a pacing duel: the eye can see where one runner gains or loses
time without switching pages. A second color plus a text legend keeps the lines
distinguishable in both themes and for color-blind readers, where line style
alone would fail. Keeping the fastest-lap marker and pause bands on the primary
runner avoids a second set of annotations that would compete with the lines.
Showing the lap number and name in each tooltip row makes a shared hover read
correctly even when the two runners are on different laps at the same elapsed
time.

## Alternatives considered

1. Dashed compare line: conflicts with the dotted slow-lap segments in `Cum Pace`.
2. Separate axes per runner: doubles the chrome and hides the relative gap.
3. Storing the compare choice in the URL: useful for sharing, but the picker is
   a transient inspection tool; state stays local to the page.

## Consequences

- Easier: compare pacing shape and relative slowdowns side by side.
- Harder: the y and x bounds must be computed across both runners, and the
  tooltip must map each series back to its own laps.
- The compare choice is stored per race in `localStorage` under
  `uv2.runner.compare/<slug>`, so it survives a reload and applies to every
  runner page in that race. It clears when the main runner changes to the same
  runner.
- Accessibility: the legend and tooltip name each series in text; the aria
  description names both runners.
