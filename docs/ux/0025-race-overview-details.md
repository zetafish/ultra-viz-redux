# 0025. Race overview details

- Status: accepted
- Date: 2026-12-24
- Scope: content
- Related UX: 0007 (pace view with lap-duration strip), 0021 (group laps into blocks)

## Decision

The race header gains a compact details line below the date, location, and
official results link, using a definition list with labels and values:

- `Format`: `Timed · 24 hours` for timed races with a duration, `Backyard ultra`
  for backyard ultras, or `Distance`.
- `Lap distance`: the loop length in kilometres, shown when the standings
  carry cumulative lap distances. It is the median positive increment between
  consecutive cumulative lap distances across all runners, rounded to three
  decimals and with trailing zeros trimmed (`0.4 km`, `1.479 km`).
- `Runners`: the number of runners in the race standings, shown when
  non-zero.
- `Timezone`: the race timezone, shown when configured.

Facts without data are omitted rather than showing placeholders. The lap
distance and runner count use the full standings dataset, not the time-travel
fold, so they describe the whole race while the viewer scrubs.

## Evidence

The league name often carries the duration, but the page had no laps-length
cue. On 24 Hores de Barcelona 2026 the board shows distances in kilometres and
a 635-lap winner, which is hard to read without knowing the loop is 400 m.
Deriving lap length from the standings avoids a schema and migration change
and works for already archived races; the median is robust to rounded
cumulative values and a few partial-lap records.

## Alternatives considered

1. Store a configured lap distance on the race record: explicit and available
   before data exists, but needs a migration, admin form field, and backfill for
   existing races, and the source metadata does not always state it.
2. Show only the lap distance: less work, but format and runner count are
   already at hand and complete the overview.
3. Add a dense stats card grid: too heavy for a header that already carries
   date, location, and the results link.

## Consequences

- Easier: understand the scale of a race at a glance, especially high-lap
  timed races on short loops.
- Harder: lap distance derives from recorded lap data, so it stays absent for
  races with no fetched standings.
- Accessibility: details are a `<dl>` with visible text labels, not an icon or
  color cue.
