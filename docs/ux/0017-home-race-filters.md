# 0017. Home race filters

- Status: proposed
- Date: 2026-12-08
- Scope: interaction
- Related ADRs: 0005 (re-frame state), 0016 feature units
- Related UX: 0007 (persisted view choice)

## Decision

The home page lists races with two filters above the list.

- **Type.** Buttons for the race formats present in the list (`Timed`,
  `Backyard`, `Distance`) plus `All`. Only formats that occur in the data are
  offered.
- **Length.** When `Timed` is selected, a second group offers the distinct
  declared durations in hours (`6h`, `12h`, `24h`, …) plus `All`. The group is
  hidden for other types.
- **Persistence.** The chosen type and length are stored in `localStorage` under
  `uv2.home.filter` as `{"format": …, "length": …}` and restored on the next
  visit, the same way the race view and bucket modes persist (UX 0007).
- **Empty result.** When filters exclude every race, the list shows
  `No races match these filters.` instead of the plain empty state.

Filters are applied client-side: the page still mirrors the full race list.

## Evidence

Races accumulate over seasons and formats, so a returning visitor mostly wants
their usual slice (for example 24-hour timed races) without re-picking each
visit. Deriving the options from the loaded races avoids dead buttons. Length is
only meaningful for timed races, so showing it otherwise would be noise.

## Alternatives considered

1. Server-side filtering via query params: more round-trips and duplicates the
   filtering rules for no gain at this list size.
2. A free-text search box: heavier and less precise for a small, structured set.
3. Resetting filters on every visit: simpler, but the visitor repeats the same
   choice.

## Consequences

- Easier: return to a familiar subset of races in one click.
- Harder: a stored type or length that no longer exists shows an empty list; the
  visitor clears it with `All`.
- Accessibility: filters are buttons with `aria-pressed`; the filtered list
  remains a plain list.
