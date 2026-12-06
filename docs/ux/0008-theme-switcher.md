# 0008. Theme switcher on the top right

- Status: accepted
- Date: 2026-12-06
- Scope: interaction
- Related ADRs: 0021 (theming and design tokens)

## Decision

Every page shows a three-segment theme control at the top right, next to the
main navigation. The segments are icons only, in the order System, Day, Night:

- System: half-filled circle; follows `prefers-color-scheme`.
- Day: sun; forces the light palette.
- Night: moon; forces the dark palette.

The selected segment is inverted (dark fill with a light icon in the light
theme, light fill with a dark icon in the dark theme). Unselected segments keep
the page surface, separated by thin borders inside a pill. Each button exposes
`aria-pressed` and an `aria-label` ("System theme", "Day theme", "Night theme")
and a matching `title`. The choice is stored under `uv2.theme`; System is the
default and updates live when the OS preference changes.

## Evidence

A tri-state control makes "follow the system" visible instead of hiding it in
settings, and matches the familiar split of auto/light/dark. Monochrome icons
avoid competing with the data colors on the page. Icon-only segments stay narrow
so the control does not steal width from tables and charts; names remain
available to assistive technology and on hover.

Hypothesis: users will mostly leave System selected. A later check could compare
stored modes over time; if almost everyone overrides, the default may need to
change.

## Alternatives considered

1. Two-state light/dark toggle: simple, but silently drops the system
   preference and cannot express "follow the OS".
2. Select menu: saves space with three text labels but adds a click and hides
   the current options.
3. Text labels: clearer at a glance but wider than the icon strip and visually
   heavier in a page header.

## Consequences

- Easier: one control on every page; explicit override survives reloads; the OS
  setting keeps working when System is selected.
- Harder: the lap-pace ramp and future chart colors need a second set of tones
  tuned for dark surfaces.
- Accessibility: each segment keeps a visible focus ring and a pressed state;
  colors are never the only cue. The inline bootstrap script prevents a flash of
  the wrong theme.
