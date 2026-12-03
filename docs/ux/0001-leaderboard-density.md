# 0001. Leaderboard density and responsive mode

- Status: proposed
- Date: 2026-12-03
- Scope: visual
- Related ADRs: 0007 (data grid)

## Decision

Define the leaderboard's column set and how it degrades across screen sizes.
Proposed:

- Wide: rank, runner, distance, last split, pace, projected finish, status.
- Medium: drop projected finish, then pace.
- Narrow: rank, runner, distance, status only, with details on tap.

Pin rank and runner columns; sticky header. Rows are compact by default with an
optional comfortable density toggle.

## Evidence

TBD. Check which columns viewers actually use during a live race, and whether
they scan the top of the board or search for a runner.

## Alternatives considered

1. Card list on mobile: friendlier but slower to scan a full field.
2. Horizontal scroll: preserves all columns but hides context.

## Consequences

- Easier: fast scanning of large fields on any device.
- Harder: deciding the cutoff on medium widths.
- Accessibility: ensure tap targets and a non-color status cue remain.

## References

- Related to 0004 (status color), 0003 (race states).
