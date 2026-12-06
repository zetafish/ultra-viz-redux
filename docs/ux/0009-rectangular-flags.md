# 0009. Rectangular flag icons

- Status: accepted
- Date: 2026-12-06
- Scope: visual
- Related ADRs: 0021 (theming and design tokens)

## Decision

Country flags render as fixed 4:3 rectangular SVG icons, 20 by 15 pixels, with a
one-pixel border in the theme border color. They never use flag emoji, whose
shape depends on the platform font and may appear waving or as letter pairs.

Assets live in `resources/public/flags/` for the countries the catalog maps
(`nl.svg`, `be.svg`, and so on), vendored from `flag-icons` (MIT). Unknown
country codes render nothing rather than a broken image.

## Evidence

Flags are supporting context next to a city or place name, not data. A stable
rectangle keeps row heights and baselines predictable, looks the same on every
OS, and avoids emoji presentation differences. Empty alt text keeps them
decorative so screen readers do not repeat country names already present in the
text.

## Alternatives considered

1. Emoji flags: zero assets, but render as waving flags or letter pairs
   depending on the platform.
2. Remote flag CDN: no repository assets, but adds a network dependency and a
   privacy leak on every page view.
3. Text country codes: unambiguous but visually heavier and less scannable than
   a flag.

## Consequences

- Easier: consistent flag shape in both themes and on every platform.
- Harder: adding a country means adding its SVG to the vendored set.
- Accessibility: flags are decorative; the adjacent text carries the meaning.
