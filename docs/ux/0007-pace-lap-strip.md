# 0007. Pace view with lap-duration strip

- Status: accepted
- Date: 2026-12-06
- Scope: visual
- Related ADRs: 0016 feature units

## Decision

The race page has two table modes, selected by a `[Ranking] [Laps]` switch.

Ranking is the current standings table. Pace replaces each row with
`Pos | Name | Laps | Distance (km) | timeline`, where the last cell is a
horizontal strip of one bar per completed lap on a shared race clock. The strip
starts at 0 and each bar's width is proportional to that lap's duration, so
every row uses the same scale and the strip ends where the runner's race does.
The clock is the slowest recorded elapsed time rounded up to the next two-hour
mark; tick labels every two hours sit above the strips. The Laps and Distance
columns repeat the runner's current total from the standings, so the pace view
stays readable without switching modes. Column labels over Position and Name are
dropped as obvious. Those two columns use fixed narrow widths (2.5rem and
10rem), Laps and Distance use 4rem and 7rem, so the strip keeps the remaining
width; a longer name truncates with an ellipsis and keeps the full text in a
tooltip. Bars are colored by lap pace (duration divided by that lap's distance)
on an eight-step ramp: lighter is faster, darker is slower.

The ramp can be bucketed two ways, selected by an `[Own median] [Field median]`
switch shown in Pace mode:

- `Own median` (default) compares each lap against the runner's median lap pace
  across all laps so far.
- `Field median` compares each lap against the field's median pace for that same
  lap number (lap 1 against the field's lap 1, and so on).

Both use the same ratio bands, faster than the reference first:

| Lap pace vs the reference | Fill |
|---------------------------|------|
| over 20% faster | `--lap-pace-1` (`#cddcf0`) |
| 10–20% faster | `--lap-pace-2` (`#9fc0e2`) |
| 0–10% faster | `--lap-pace-3` (`#6f9fd0`) |
| 0–10% slower | `--lap-pace-4` (`#4a7fb8`) |
| +10–25% | `--lap-pace-5` (`#2a5d9c`) |
| +25–50% | `--lap-pace-6` (`#143d75`) |
| +50–75% | `--lap-pace-7` (`#0d2a55`) |
| over 1.75× | `--lap-pace-8` (`#071c3b`) |

Each bar has a tooltip with the lap number and time, so color is never the only
cue.

Bars keep a 1px gap and a 1px minimum width only when the strip's elapsed
width gives every lap at least 2px; on narrower strips those are dropped so the
proportional bars stay inside the row instead of overflowing.

Laps without a recorded distance show an em dash instead of a strip.
The selected mode is stored in
`localStorage` under `uv2.race.view-mode`, and the selected bucket under
`uv2.race.bucket-mode`, so both survive reloads and navigation and apply to
every race. A stored legacy value `absolute` is read as `field-median`.

## Evidence

A shared clock makes the strips a timeline: race position, time lost, and late
slowdowns are comparable across rows, and a short strip reads as an early finish
or dropout rather than a low lap count. Length still exposes stop-and-go
patterns. A light-to-dark pace ramp adds a second channel for near-equal laps,
where width alone is hard to compare. The dark theme flips the ramp's
luminance: fast laps sit closest to the page background and slow laps are the
brightest, so slowdowns stay the most prominent end in both themes.

## Alternatives considered

1. Fixed-width cells per lap: hides duration differences and makes long races
   unreadable.
2. Normalizing each row to the row width: shows each runner's shape but loses
   cross-runner timing and makes a dropout look like a full race.
3. Charting the strips in ECharts: heavier than needed for a table row and
   harder to keep aligned with the grid.

## Consequences

- Easier: read race progress against one clock, spot fast and slow laps, and
  compare pacing shape across runners; own-median colors show relative
  slowdowns, and field-median colors show where a runner sits against the
  field. The view and bucket choice persist across visits.
- Harder: each theme needs its own ramp, kept in the design tokens.
- Accessibility: bars carry text tooltips; the Ranking view remains the
  data-table alternative.
