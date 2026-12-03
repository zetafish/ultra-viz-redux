# 0005. Frontend React layer: Reagent + re-frame vs UIx

- Status: accepted
- Date: 2026-12-03
- Deciders: <names>
- Scope: frontend

## Context and Problem Statement

ClojureScript renders through React. We need to choose the idiomatic layer on
top: a Clojure-first state and rendering model, or a thinner modern React
interop with hooks. This affects how live server updates flow into the UI.

## Decision Drivers

- Fit for a live, event-driven dashboard
- Maturity and documentation
- Interop with JS component libraries (data grid, charts)
- Team familiarity (backend developers)

## Considered Options

1. Reagent + re-frame
2. UIx (hooks, modern React interop)
3. Plain React interop

## Decision

Use Reagent + re-frame for the app shell and state, with thin leaf interop
wrappers for JS component libraries (MUI X Data Grid, ECharts). The shared,
cached derived-state graph over one event-log store fits a dashboard where many
widgets derive from the same data and time cursor.

Conditions:

- Keep subscriptions granular; never subscribe a component to the whole `app-db`.
- Normalize the event log and index by runner id; fold from the nearest
  checkpoint (ADR 0009) rather than re-folding full history on every cursor tick.
- Leaf JS interop only; keep Reagent components above the interop boundary.

Revisit this decision if the UI becomes a thin shell over JS libraries with
little shared derived state, if the team standardizes on React, or if deep React
18 concurrency and Suspense-driven data become requirements. UIx is the
alternative in those cases.

## Consequences

### Positive

- Central, predictable state; events are explicit and testable.
- Shared subscription graph computes the cursor fold once for all widgets.
- SSE deltas map to events, and event handlers are pure functions.
- re-frame devtools gives app-state undo/redo while building.

### Negative

- re-frame has a learning curve and more ceremony than hooks.
- Leaf interop with JS libraries needs `adapt-react-class` and ref handling.
- Coarse subscriptions cause over-rendering; discipline is required.
- Not concurrent-first; React 18 features are limited.

### Neutral

- JS component libraries still need interop wrappers either way.

## Links

- Related ADRs: 0006 (routing), 0007 (components), 0008 (charts),
  0009 (live state contract)
- References: https://reagent-project.github.io, https://day8.github.io/re-frame/
