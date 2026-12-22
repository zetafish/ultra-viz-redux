# 0013. Compare runners with others

- Status: accepted
- Date: 2026-12-07
- Scope: interaction
- Related ADRs: 0008 charting library, 0016 feature units

## Decision

The runner header shows the runner picker followed by a `Compare with` picker.
Both lists are filterable by name or bib. The compare picker is a multi-select
that starts empty (shown as `—`) and lists every runner in the race except the
current one. Clicking an option toggles it and keeps the panel open; selected
rows show a check and `aria-selected`, and `Clear all` removes the whole
selection. Up to five runners can be compared at once; at the cap the remaining
options are dimmed and disabled.

Each selected runner draws its series on every chart view (`Pace`, `Projection`,
`Distance`, and `Gap`; see 0020 for the gap view), on a shared axis whose bounds
cover every series. The
comparisons take the `--chart-compare-1` through `--chart-compare-5` tokens,
distinct from the primary `--link` line, and a legend names every series with
its color swatch. The fastest-lap marker and pause bands stay with the primary
runner. The tooltip shows one line per runner on the axis in the active view's
measures, with the lap number bold.

## Evidence

Comparing runners on the same axes turns the chart from a single-runner profile
into a pacing duel: the eye can see where runners gain or lose time without
switching pages. A distinct color per runner plus a text legend keeps the lines
distinguishable in both themes and for color-blind readers, where line style
alone would fail. Capping the comparison at five keeps the palette distinct and
the chart readable; beyond that the lines and legend crowd each other and the
colors repeat. Keeping the fastest-lap marker and pause bands on the primary
runner avoids a stack of annotations that would compete with the lines. Showing
the lap number and name in each tooltip row makes a shared hover read correctly
even when runners are on different laps at the same elapsed time.

## Alternatives considered

1. Dashed compare lines: conflicts with the dotted slow-lap segments in `Projection`.
2. Separate axes per runner: doubles the chrome and hides the relative gap.
3. Storing the selection in the URL: useful for sharing, but the picker is a
   transient inspection tool; state stays local.
4. A native multi-select: cannot show names, bibs, and filter in the same list.

## Consequences

- Easier: compare pacing shape and relative slowdowns across several runners.
- Harder: the y and x bounds must span every series, and the tooltip must map
  each series back to its own laps.
- The selection is stored per race in `localStorage` under
  `uv2.runner.compare/<slug>` as a JSON array, so it survives a reload and
  applies to every runner page in that race. It drops a runner when the main
  runner changes to that same runner.
- Accessibility: the legend and tooltip name each series in text; the listbox
  is `aria-multiselectable` with `aria-selected` on each option; the aria
  description names every compared runner.
