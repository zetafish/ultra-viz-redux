# 0008. Charting library

- Status: accepted
- Date: 2026-12-03
- Deciders: <names>
- Scope: frontend

## Context and Problem Statement

The dashboard needs time-series and elevation charts for ultra races, updated
live. Some charts carry many data points. We need a charting library that stays
responsive under frequent updates and has workable ClojureScript interop.

## Decision Drivers

- Performance with dense and live-updating series
- Support for line, area (elevation profile), and multi-series charts
- Interop effort and theming
- Bundle size

## Considered Options

1. ECharts (JS interop)
2. Recharts (JS interop)
3. Oz (Vega-Lite, Clojure-native)

## Decision

Use ECharts as the single charting engine, wrapped in a thin Reagent interop
component.

- Create the instance once on mount, dispose on unmount, resize with a
  `ResizeObserver`.
- Subscribe to a derived sub and call `setOption` for updates; never recreate the
  instance or send tick updates through React.
- Put all charts in one ECharts `group` and `connect` them for the shared cursor
  and tooltip. Chart interactions dispatch events that set the time cursor in
  `app-db`.
- Tree-shake imports via `echarts/core` and register a theme built from MUI
  tokens, including dark mode.
- Enable the aria component or provide a data-table fallback.

Use uPlot as the fallback for the densest real-time GPS traces if ECharts
performance is insufficient. Recharts is acceptable only for isolated static
charts.

## Consequences

### Positive

- Handles large and frequently updated datasets well.
- Built-in linked charts and `dataZoom` give the shared cursor and brush with
  little custom code.
- Consistent theming with the rest of the UI.

### Negative

- ECharts configuration is verbose; interop needs care.
- Canvas rendering limits screen-reader access; aria or a table fallback is
  required.

### Neutral

- Downsample long races server-side to keep point counts reasonable.
- Tree-shaken imports are required to keep the bundle size acceptable.

## Links

- Related ADRs: 0005 (React layer), 0007 (components), 0009 (live state contract)
- References: https://echarts.apache.org/, https://github.com/leeoniya/uPlot
