# 0028. UI components: plain hiccup tables

- Status: accepted
- Date: 2026-12-30
- Deciders: <names>
- Scope: frontend

## Context and Problem Statement

ADR 0007 chose MUI and MUI X Data Grid for core tables. Neither was ever
imported. The standings, laps, and admin tables were built as plain hiccup, styled
with the design tokens from ADR 0021 and tested on the JVM (ADR 0016). The unused
packages remain in `package.json`.

## Decision Drivers

- Views stay pure data that `bb test` can check without a browser
- Lap strips need custom rendering inside table rows
- Fewer dependencies and less interop

## Considered Options

1. Plain hiccup tables and controls
2. Adopt MUI X Data Grid, as ADR 0007 decided

## Decision

Chosen option: "Plain hiccup tables and controls", because they already cover the
current views, and Data Grid would add interop and rework the lap strips.

- Build tables and controls as hiccup in `view.cljc`, using semantic HTML.
- Style them with the CSS custom properties from ADR 0021.
- `app-db` and pure functions own the time cursor, filters, sort, and selection.
  Tables only render rows. This rule carries over from ADR 0007.
- Remove `@mui/material`, `@mui/x-data-grid`, `@emotion/react`, and
  `@emotion/styled` from `package.json`.

## Consequences

### Positive

- Table markup is unit-tested on the JVM.
- No Material theme to map to the design tokens.

### Negative

- There is no virtualization: every row is in the DOM.
- Sorting, filtering, and keyboard behavior are ours to build and keep
  accessible.

### Neutral

- Revisit if a race has enough runners that rendering or time travel becomes
  slow.

## Links

- Supersedes: 0007 (UI components and data grid)
- Related ADRs: 0005 (React layer), 0008 (charts), 0016 (unit structure), 0021
  (design tokens)
