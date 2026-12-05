# 0002. Shared time cursor interaction

- Status: accepted
- Date: 2026-12-03
- Scope: interaction
- Related ADRs: 0005 (re-frame), 0008 (charts), 0009 (live state contract)

## Decision

Define how users move through race time. Proposed:

- A single time cursor lives in `app-db` and drives the table, charts, and stats.
- Hover scrubs a preview; click or drag pins the cursor. A "live" button snaps
  back to now.
- Charts are linked: hovering any chart moves the cursor on all charts and the
  leaderboard.
- Keyboard: left and right arrows step the cursor; Shift steps by split; Home
  jumps to start; End jumps to live.

## Evidence

TBD. Time travel is the core interaction; test whether hover-scrub or
click-to-pin matches how viewers actually follow a race.

## Alternatives considered

1. Per-chart independent cursors: more flexible, but breaks cross-widget
   comparison.
2. Separate "replay" mode: isolates scrubbing, but adds a mode switch.

## Consequences

- Easier: consistent comparison across widgets at one instant.
- Harder: recompute cost per cursor move; needs checkpoints (ADR 0009).
- Accessibility: keyboard control and a visible pinned-cursor indicator.

## References

- Related to 0008 (linked charts), 0003 (live vs finished).
