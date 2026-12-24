# 0021. Group laps into blocks in the race pace strip

- Status: accepted
- Date: 2026-12-24
- Scope: visual
- Related ADRs: 0016 feature units
- Related entries: 0007 pace view with lap-duration strip

## Decision

The race Laps view includes a `Laps per block` select for non-backyard races.
It defaults to `1 lap` and offers `2`, `3`, `4`, `5`, `10`, `20`, and `50`.

Consecutive laps in each row are collapsed into blocks of the selected size;
the final block holds the remaining laps when the count does not divide evenly.
A block's width is the sum of its laps' durations. Its color comes from the
duration-weighted average pace of its laps, bucketed against the runner's median
block pace (`Own median`) or the field's median block pace for that block index
(`Field median`). A single-lap block keeps the existing lap tooltip; a
multi-lap block shows its lap range, total duration, and average pace.

The 1px gap rule applies to blocks instead of individual laps, so grouping
reduces the number of bars enough for gaps to appear on tracks with hundreds of
laps. The choice persists in `localStorage` under
`uv2.race.laps-per-block` and applies across race pages. Backyard-ultra rows
keep their hourly yard strip without this control.

## Evidence

A 400m track produces roughly 600 laps in a 24-hour race, which leaves less
than 2px per lap on a typical table width and forces dense bars with no gaps.
Collapsing laps restores the visible gaps between blocks while keeping the
shared race clock and proportional durations. One lap remains the default so
existing rows are unchanged until the viewer opts into grouping.

## Alternatives considered

1. Make the gap threshold independent of lap count: would either overflow the
   row with minimum-width bars or hide gaps at small scale.
2. Automatically pick a block size from available width: hides the grouping
   from the viewer and changes row granularity when the window resizes.
3. Only apply grouping to non-400m races: track length is not known to the
   view, and viewers may want to group laps in any race.

## Consequences

- Easier: view gaps and compare block-level pacing on high-lap races while
  preserving one-lap detail by default.
- Harder: block colors and medians are computed at block granularity, so
  switching block size can shift a bar's color bucket.
- Accessibility: the control is a labelled select; each block keeps a text
  tooltip naming its lap range.
