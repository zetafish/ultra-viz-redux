# 0007. UI components and data grid

- Status: superseded by 0028
- Date: 2026-12-03
- Deciders: <names>
- Scope: frontend

## Context and Problem Statement

The dashboard is dominated by tables and forms over live data. We need a
component source and a data grid that supports sorting, filtering, virtualization,
and live row updates.

## Decision Drivers

- Strong data grid with virtualization and live updates
- Accessibility
- Interop effort from ClojureScript
- Visual control and theming

## Considered Options

1. MUI + MUI X Data Grid (JS interop)
2. AG Grid (JS interop)
3. Tailwind + shadcn/ui (JS interop)
4. Reagent-native libraries (Clarity, Re-com)

## Decision

Use MUI (base components) and MUI X Data Grid (community edition) for core
tables via interop. The grid is a renderer, not the owner of business state.

- `app-db` owns the time cursor, filters, sort, and selection (ADR 0005, 0009).
- A subscription folds events at the cursor, then applies filter and sort as pure
  functions to produce display-ordered rows.
- Pass rows to the grid with `getRowId`; keep column definitions stable.
- Disable or control the grid's own sorting and filtering so there is a single
  source of truth.

Use AG Grid with `applyTransaction` if live throughput on very large fields
becomes a bottleneck. Use TanStack Table only if MUI X's model is being fought
or full rendering control is required.

## Consequences

### Positive

- Fastest path to capable, accessible, virtualized tables with live updates.
- One source of truth for cursor, filters, and sort, shared with charts.

### Negative

- JS interop wrappers required; Material look is opinionated.
- Controlling the grid's native sort/filter takes extra wiring.
- Row reordering is instant, not animated, without a FLIP animation.

### Neutral

- Keep column definitions memoized; recreating them re-initializes the grid.
- Batch incoming deltas before updating rows.

## Links

- Related ADRs: 0005 (React layer), 0008 (charts), 0009 (live state contract)
- References: https://mui.com/x/react-data-grid/, https://www.ag-grid.com/
