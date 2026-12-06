# 0021. Theming and design tokens

- Status: accepted
- Date: 2026-12-06
- Deciders: <names>
- Scope: frontend

## Context and Problem Statement

Views paint colors inline, and several screens assume a white page. We want a
day/night theme that follows the operating system by default, can be overridden,
and does not require rewriting every view again when palettes change.

## Decision Drivers

- One source of truth for colors across plain hiccup views and MUI interop
- No flash of the wrong theme on first paint
- Respect `prefers-color-scheme`; allow an explicit override
- Keep color choices out of feature logic where possible

## Considered Options

1. MUI theme provider only
2. CSS custom properties on `:root` with a `data-theme` attribute
3. Separate light and dark stylesheets

## Decision

Chosen option: "CSS custom properties with a `data-theme` attribute", because it
works for hiccup, SVG, and MUI interop without a second styling system.

- Tokens live in `resources/public/css/app.css` under `:root` (light) and
  `:root[data-theme="dark"]` (night), including surfaces, text, borders, links,
  primary buttons, danger/success, tooltip, and the lap-pace ramp.
- Views reference `var(--token)`, not hex literals. The pace ramp returns token
  names from `lap-color`, so both themes get an appropriate ramp.
- The resolved theme is written to `documentElement.dataset.theme` as `light`
  or `dark`; `color-scheme` follows so native controls and scrollbars match.
- An inline script in `index.html` applies the stored or system theme before CSS
  paints, avoiding a flash. The SPA reapplies it and listens for system changes.
- Modes are `system`, `day`, and `night`, stored in `localStorage` under
  `uv2.theme`. `system` resolves through `prefers-color-scheme` on each change.

## Consequences

### Positive

- One palette per theme; new views pick up the theme by using tokens.
- System preference works without a reload; explicit choice persists.
- SVG icons and plain hiccup inherit the same tokens as MUI components.

### Negative

- Every new color must be added as a token, not a literal.
- MUI's own theme still needs mapping to these tokens when a component uses
  deep MUI styling.

### Neutral

- Print styles and high-contrast modes are not covered yet.
- Charts and the data grid must consume the same tokens when they land.

## Links

- Related ADRs: 0007 (UI components), 0016 (feature units)
- References: `docs/ux/0008-theme-switcher.md`, MDN `prefers-color-scheme`
