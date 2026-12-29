# 0027. Runner splits view

- Status: proposed
- Date: 2026-12-25
- Scope: visual
- Related ADRs: 0008 charting library, 0023 format-specific views
- Related UX: 0011 (runner pace chart)

## Decision

The runner page's view switch starts with `Splits`. Timed races offer
`[Splits] [Laps] [Pace] [Projection] [Distance] [Gap]` and distance races offer
`[Splits] [Pace] [Projection] [Distance] [Gap]` (see 0030 for `Laps`).
Selecting `Splits` replaces the chart with the splits tables for the runner.

Timed races show two tables. The first is the timed splits table with columns
`Time`, `Distance (km)`, `Position`, `Behind leader (km)`, `Section (km)`, and
`Pace`:

- timed races list `6h`, `12h`, `18h`, `24h`, then `2d`, `3d`, `4d`, `5d`, `6d`,
  and daily splits after that, for every split within the race duration even
  if the runner stopped earlier. Before the runner's last lap the distance is
  interpolated at the split time; after it, the runner's final distance is
  repeated;
- `Section (km)` is the distance gained since the previous timed split (from
  zero for the first split), and `Pace` is that section's time divided by its
  distance, shown as `—` when the section has no distance. All distance values
  in the splits table use three decimals so metres are visible (`4.200`);
- `Position` is the runner's place by distance covered at that split time
  across the race standings, and `Behind leader (km)` is the leader's distance
  minus the runner's distance at that split.

The second table is the distance splits table, with columns `Distance`, `Time`,
`Position`, `Behind leader`, `Section time`, and `Pace`. It also appears alone
on distance-format races:

- distance splits list `Marathon`, `50km`, `50mi`, `100km`, `100mi`, `200km`,
  `250km`, `300km`, then `400km` and every 100 km after, only while the split
  is within the runner's covered distance;
- split times are interpolated between laps at the split distance and shown as
  `hh:mm:ss`;
- `Position` ranks runners who reached that distance by split time ascending;
  `Behind leader` is the runner's split time minus the leader's split time,
  formatted as `mm:ss` under an hour and `h:mm:ss` above;
- `Section time` is the split time minus the previous distance split time (from
  zero for the first split), and `Pace` is that section's time divided by its
  distance, shown as `—` when the section has no distance.

When a runner has no applicable splits (for example, a short timed race before
`6h`, or a run shorter than a marathon), the view says `No splits.`. Backyard
ultra (`byu`) keeps its `Pace` and `Time` views.

## Evidence

Reasoned hypothesis: viewers comparing runners or reviewing a finished race ask
how far each runner reached at fixed times, or when they crossed standard
ultra distances. Those landmarks are standard across races and need not come
from extra source fields: lap elapsed time and cumulative distance already give
them. Showing both time and distance in one table keeps timed and distance
formats consistent.

## Alternatives considered

1. Put splits in the stats tiles: too many thresholds to fit and hard to scan
   as a sequence.
2. Separate page or chart: splits are a small table that belongs beside the
   other runner views.
3. Hard-code official source splits: only some sources expose them, and their
   definitions vary; lap-based interpolation works for every onboarded source.

## Consequences

- Easier: compare fixed-time or fixed-distance landmarks without leaving the
  runner page.
- Harder: split values are interpolated inside a lap, so they are estimates
  between recorded lap timestamps rather than official timing-mat readings.
- Accessibility: the splits render as a semantic table with text headers and
  numeric values.

## References

- `REQUIREMENTS.md` R4.6
- UX 0011 (shared runner view shell)
