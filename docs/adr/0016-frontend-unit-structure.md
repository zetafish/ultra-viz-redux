# 0016. Frontend unit structure: component / model / view split

- Status: accepted
- Date: 2026-12-06
- Deciders: <names>
- Scope: frontend

## Context and Problem Statement

Frontend code currently mixes Reagent components, re-frame wiring, JS interop,
and business logic in single `.cljs` namespaces (for example `uv2.views` and
`uv2.core`). Logic hidden inside components is only reachable through a
browser, so it is slow and awkward to test, and interop details (MUI, Data
Grid, ECharts, `js/Intl`) leak into code that should be pure. We want a
repeatable unit layout that keeps logic and markup unit-testable on the JVM.

## Decision Drivers

- Testability: business logic and rendering should be testable without a
  browser, under `bb test`.
- Interop isolation: JS and platform calls stay at the leaf, per the existing
  frontend conventions.
- Reagent hiccup is plain data, so markup can be a pure function.
- Granular re-frame subscriptions and third-party renderers must be wired in
  one obvious place.
- Small, predictable files; a new feature has a clear home.

## Considered Options

1. One `.cljs` namespace per feature (status quo).
2. Vertical unit split: `component.cljs` + `model.cljc` + `view.cljc` per unit.
3. Layered split across the whole app (`logic/`, `ui/`) rather than per
   feature.

## Decision

Chosen option: "Option 2", because it keeps each feature's logic, markup, and
interop adjacent while making the pure parts portable and unit-testable.

Every frontend unit is a directory with three roles:

```
src/cljc/uv2/<unit>/model.cljc     pure logic
src/cljc/uv2/<unit>/view.cljc      pure hiccup
src/cljs/uv2/<unit>/component.cljs Reagent shell + JS interop + re-frame wiring
```

- `model.cljc` - the logic. Pure functions only: derivations, filtering,
  sorting, formatting through lookup tables, validation. No `js/`, no
  `re-frame`, no `reitit`, no I/O, no ambient clock; pass inputs explicitly.
- `view.cljc` - the hiccup. Pure functions `data -> hiccup` (vectors, maps,
  strings). No `js/`, no subscriptions, no dispatch, no `reitit`; pass hrefs,
  flags, formatted strings, and event handlers in as arguments. It may call
  `model.cljc`.
- `component.cljs` - JS interop and wiring only. Reagent components that
  subscribe, dispatch, build hrefs, call `js/*` and MUI/Data Grid/ECharts, and
  compose `view` functions. Keep logic out; if it grows, move it to
  `model.cljc`.

`.cljc` files must run on the JVM, so platform calls (for example `Intl` and
`js/Date`) either use reader conditionals or move to `component.cljs`; prefer a
pure lookup table when the data is static. Because `model` and `view` are pure,
their tests are portable to ClojureScript.

Every `model.cljc` and `view.cljc` has a `.cljc` test under `test/`, run by
`bb test` on the JVM; `view` tests assert the returned hiccup data.
`component.cljs` stays thin and is covered by compilation and end-to-end
checks, not unit tests.

## Consequences

### Positive

- Logic and markup are tested on the JVM with no browser or build step.
- Interop stays at the leaf; changes to MUI, Data Grid, or ECharts do not touch
  logic.
- Hiccup is plain data, so views can be compared and snapshotted cheaply.
- Feature files stay small, and new work has an obvious home.

### Negative

- More files per feature; some ceremony for small units.
- `view.cljc` cannot use `js/`, subscriptions, or `rfe/href`; those are
  threaded through from the component, which adds parameter passing.
- Platform formatting needs reader conditionals or an interop helper.

### Neutral

- Trivial presentational components may be `view.cljc` only; a unit with no
  logic or interop needs no `model.cljc` or `component.cljs`.
- Optional follow-up: a lint or test guard that fails when a frontend `.cljc`
  requires `re-frame` or `reitit.frontend`, or references `js/`.
- Existing namespaces (`uv2.views`, `uv2.core`) migrate to units incrementally.

## Links

- Related ADRs: 0003 (shared `.cljc`), 0005 (Reagent + re-frame), 0006
  (reitit), 0007 (MUI + data grid), 0008 (ECharts)
- References: `AGENTS.md` ("Keep JS interop at the leaf"), `bb test`.
