# 0023. Format-specific views, buttons, and ranking

- Status: accepted
- Date: 2026-12-07
- Scope: cross-cutting

## Context and Problem Statement

The race and runner pages hardcoded their view switches (`Ranking`/`Pace`,
`Pace`/`Projection`) and the race page branched on a `byu?` flag inline. A
backyard ultra needs different labels (Pace is "Yards"), a different pace grid,
and shared positions for runners on the same lap, and distance formats are
expected to add more views and buttons. Adding each one by editing conditionals
in the view and component does not scale.

## Decision Drivers

- Add a format-specific view or button without touching unrelated rendering.
- Keep model/view pure and shared, per ADR 0016.
- Keep ranking semantics consistent between the race page, the runner page, and
  the API.

## Considered Options

1. Keep inline `format = :byu` conditionals in each unit.
2. A per-format config map in a shared `.cljc` namespace, read by both units.
3. Pass rendering functions around from the component.

## Decision

Chosen option: the shared config map.

- `uv2.model.format` (pure `.cljc`) holds one config per rules format:
  `:race/views`, `:runner/views`, `:race/ranking`, `:race/pace`, and
  `:race/shared-positions?`. Unlisted formats (`:timed`, `:distance`, nil) get
  the default config.
- View buttons are generated from the `:views` descriptors (`{:id :label}`), and
  the view id chooses the renderer. A new view is a new descriptor plus one
  render branch; a new format is one map entry.
- The runner component resolves the stored chart mode against the format's view
  ids, so switching formats cannot leave an unavailable view selected.
- Shared positions are a ranking rule, so the backend applies it where standings
  are derived (`uv2.app.standings`), using the same format config. Race and
  runner pages receive one position per runner from the API instead of each
  recomputing it.

BYU config: race views `Ranking`/`Yards`, runner views `Yards`/`Projection`,
`race/ranking :byu`, `race/pace :hourly`, shared positions on. See UX 0015.

## Consequences

### Positive

- Format differences live in one data table; views and buttons follow from it.
- Positions are consistent across pages and endpoints.

### Negative

- The backend now reads a presentation config for a ranking rule, coupling the
  two more than before.
- New view ids still need a renderer; the config only chooses and labels them.

### Neutral

- `:distance` currently uses the default config and is the next place to add
  entries.

## Links

- ADR 0016 (feature units), UX 0015 (BYU race page), `REQUIREMENTS.md` R3.
