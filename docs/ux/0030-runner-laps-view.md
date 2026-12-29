# 0030. Runner laps view

- Status: accepted
- Date: 2026-12-29
- Scope: visual
- Related ADRs: 0023 format-specific views
- Related UX: 0011 (runner pace chart), 0027 (runner splits view)

## Decision

Timed races add a `Laps` view button to the runner detail page between `Splits`
and `Pace`, so the switch reads
`[Splits] [Laps] [Pace] [Projection] [Distance] [Gap]`. Distance races keep
`[Splits] [Pace] [Projection] [Distance] [Gap]` and backyard ultra races keep
`[Pace] [Time]`, so neither offers `Laps`.

Selecting `Laps` replaces the chart with a table of the runner's laps, with
columns `Lap`, `Distance`, `Lap time`, `Total Time`, `Pace (min/km)`,
`Speed (km/u)`, `Cum Pace`, and `Cum Speed`:

- `Lap` is the 1-based lap number;
- `Distance` is the cumulative distance at the end of the lap, shown in
  kilometres with three decimals;
- `Lap time` is that lap's duration and `Total Time` is the elapsed race time
  at the end of the lap; both render as `m:ss` under an hour and `h:mm:ss`
  above;
- `Pace (min/km)` is the lap time divided by that lap's distance (the increase
  in cumulative distance), rendered as `m:ss` per kilometre;
- `Speed (km/u)` is the lap distance divided by the lap time, in km/h with one
  decimal;
- `Cum Pace` is total time divided by cumulative distance, rendered like pace;
- `Cum Speed` is cumulative distance divided by total time, in km/h with one
  decimal.

Missing values render as `—`. A runner with no laps sees `No laps.`. The
selected view persists in `localStorage` under `uv2.runner.chart-mode`, so
`Laps` survives reloads and navigation and falls back to the first available
view in races that do not offer it.

## Evidence

The race source's own lap-details table lists lap number, cumulative distance,
lap time, total time, lap pace, and lap speed. Mirroring those columns lets
viewers reconcile the dashboard with the official results, while adding
cumulative pace and cumulative speed answers how the runner's overall effort
evolved without losing the per-lap view.

## Alternatives considered

1. Put the lap list on the race page: the race page already compares the field;
   a single runner's lap detail belongs on the runner page.
2. Show laps as another chart: a chart cannot read exact times, distances, and
   speeds from each lap.
3. Add the view to every format: the source lap-detail table and the
   cumulative-distance semantics fit timed loop races; distance and backyard
   ultra pages already have their own format-specific views.

## Consequences

- Easier: check official-style lap splits and cumulative pace or speed in one
  place.
- Harder: another view id and render branch to maintain alongside the chart
  views.
- Accessibility: the laps render as a semantic table with text headers and
  numeric values, and `—` marks missing data.

## References

- `REQUIREMENTS.md` R4.7
- `docs/sources/raceresult.md` (lap row columns)
