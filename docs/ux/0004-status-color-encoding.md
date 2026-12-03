# 0004. Status color and data encoding

- Status: proposed
- Date: 2026-12-03
- Scope: visual
- Related ADRs: 0007 (MUI theming), 0008 (ECharts theme)

## Decision

Define how color communicates status and pace, with a non-color fallback.
Proposed:

- Status colors: on-course, ahead, behind, DNF, cutoff, from a small token set
  shared by table and charts.
- Pace deltas use a diverging scale (behind vs ahead) with a neutral midpoint.
- Every color cue is paired with text or an icon so meaning survives colorblind
  viewing and grayscale printing.

## Evidence

TBD. Check contrast ratios against WCAG AA on light and dark themes, and confirm
the diverging scale reads correctly for both ahead and behind.

## Alternatives considered

1. Color-only status: fastest to scan, fails accessibility.
2. Single accent color: simpler, but loses the ahead/behind signal.

## Consequences

- Easier: status is scannable and consistent across widgets.
- Harder: needs dark-mode variants and validation.
- Accessibility: mandatory text or icon pairing; contrast checked.

## References

- Design tokens live with the theme; see ADR 0007 and 0008.
