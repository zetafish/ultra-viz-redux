# 0024. Absolute lap-pace colors in the race strip

- Status: accepted
- Date: 2026-12-24
- Scope: visual
- Related ADRs: 0021 (theming and design tokens)
- Related UX: 0007 (pace view with lap-duration strip), 0021 (group laps into blocks)

## Decision

In Pace mode (`Laps` on timed races) the `Lap color by` switch adds an
`Absolute` option next to `Own median` and `Field median`. Relative modes keep
their ratio bands and also use the same eight-step ramp. `Absolute` colors each
block by its own pace in minutes per kilometre, independent of the runner and
of the lap number. Backyard ultras do not get `Absolute`: their `Yards` view
keeps `Own median`, `Field median`, and `Margin`, because every yard starts on
the hour and faster running only buys rest, which `Margin` already encodes.

The eight absolute bands adapt to the race currently displayed:

- Collect the non-zero pace of every displayed block across all runners. With
  `Laps per block` above one, these are the duration-weighted block paces; with
  one lap they are lap paces. For a backyard ultra they are lap paces.
- Take the 5th and 95th percentiles as the fast and slow usable bounds. This
  drops the long slow tail (rests, stops, and power-nap laps) without being
  thrown off by single extreme values.
- Place seven geometric thresholds from the 5th to the 95th percentile, so the
  eight bands match the `--lap-pace-1` to `--lap-pace-8` ramp colors. Faster
  bands are narrower in absolute seconds than slower bands: a 20-second
  difference near four minutes per kilometre matters more than near twelve.
- The legend shows the computed ranges, such as `< 5:06 /km`,
  `5:06–6:10 /km`, through `≥ 15:59 /km`, so the meaning of a color is visible.

Fold the standings to the time cursor before computing the bands, as the relative
modes do: a pinned moment uses only the blocks visible then. Changing the block
size recomputes the bands at that block granularity. The choice persists in
`localStorage` under `uv2.race.bucket-mode`.

## Evidence

In `Own median` mode each runner is scaled to their own race, so a runner who
faded late looks light early even when another runner was faster lap for lap.
`Field median` shares a reference per lap number, but its ratios still depend
on who is in the field. The user asked for a coloring that answers how fast a
lap is in absolute pace, and was unsure between fixed tables per race duration
and an adaptive per-race scale.

Adaptive percentiles need no maintained table for 6-hour, 24-hour, or six-day
races and immediately produce plausible ranges on the available 24-hour races:
`5:06–15:59 /km` on 24hrs Sittard 2026 and `4:50–14:13 /km` on Barcelona 2026.
A fixed table can still replace the adaptive bounds later once its anchors are
agreed; the banding code only needs those thresholds.

## Alternatives considered

1. Fixed absolute bands per race duration: gives every race of a duration the
   same meaning, but needs calibrated numbers for each duration and format and
   is wrong when a field is unusually fast or slow. Left as a follow-up once
   the adaptive view has been tried.
2. Equal-width bands between the bounds: simple to label, but wastes resolution
   on the slow tail and bunches elite and fast-recreational laps together.
3. Trimming slow outliers by mean plus three standard deviations: pace
   distributions are strongly right-skewed, so stops inflate the mean and
   spread enough to keep pause laps in range. Percentiles are stable with one
   extreme value and still cut the long tail.
4. More than eight bands: needs additional ramp tokens and more legend space;
   eight adds resolution at the fast end where pace changes matter while the
   legend still fits on a line.

## Consequences

- Easier: see at a glance that a block was fast, moderate, or a walk/rest in
  real pace terms, and compare pace across runners without mentally adjusting
  for each runner's median.
- Harder: the band limits move with the field and the selected block size; the
  legend is required reading, not a fixed key. A table keyed by duration would
  make bands comparable across races.
- Accessibility: each block keeps its text tooltip and the legend labels the
  numeric pace ranges; the absolute legend uses swatches matching its bands.
