# 0012. Runner switcher in the runner header

- Status: accepted
- Date: 2026-12-06
- Scope: interaction
- Related ADRs: 0006 client-side routing

## Decision

On the runner detail page, the runner's name is a picker that switches runners
without leaving the page:

- the closed trigger shows only the selected runner's name, at a smaller size
  than the old page title;
- opening it shows a scrollable list of the race's runners, ordered by
  position, capped at roughly twelve visible rows;
- each row shows the position and name, with `bib <number>` on the right;
- a text field at the top filters the list by runner name or bib;
- choosing a row navigates to that runner's URL, so the chart and stats update
  in place.

The runner route loads the race standings so the picker is populated on a
direct link, not only when arriving from the race page.

## Evidence

Comparing runners is the common task on a runner page, and the previous flow
forced a trip back to the race table and a second click. A picker keeps the
race context and the chart mode. The bib is the identifier runners and crews
use at the venue, so it is the fastest way to find one of a hundred entrants;
the name filter covers the opposite case. Capping the list keeps the panel
small while the scrollbar still reaches every runner.

## Alternatives considered

1. A native `<select>`: cannot host a filter field, cannot limit the popup
   height, and cannot show the bib without also showing it in the closed state.
2. A separate runners page: adds navigation for a control that belongs in the
   header.
3. Showing the bib in the closed trigger too: noisier title, and the page
   context already identifies the runner.

## Consequences

- Easier: jump between runners, or find a runner by bib, without leaving the
  detail page.
- Harder: the runner route now also fetches standings, and the standings rows
  must carry `runner/bib`.
- Accessibility: the trigger is a button inside the `h1` and the list uses
  listbox/option roles; keyboard support is limited to typing and Escape, so
  arrow-key navigation is a follow-up.

## References

- `docs/ux/0011-runner-pace-chart.md`
