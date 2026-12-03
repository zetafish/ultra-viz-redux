# 0003. Race states: pre, live, finished, DNF

- Status: proposed
- Date: 2026-12-03
- Scope: content
- Related ADRs: 0009 (live state contract)

## Decision

Define how each race state is presented. Proposed:

- Pre-race: start list, no leaderboard; countdown to the gun.
- Live: leaderboard and charts update; "live" indicator and last-updated time.
- Finished: same view with `live: false`, no pulsing indicator, static badge.
- DNF: row stays visible with a muted style and a clear DNF tag, not removed.
- Cutoff missed: distinct from DNF and labeled explicitly.
- Loading, empty (no splits yet), and error (stream lost) each get a dedicated
  state, never a blank panel.

## Evidence

TBD. Confirm how viewers expect DNF and cutoff runners to appear in rankings,
and whether DNF rows stay in place or move to a separate section.

## Alternatives considered

1. Hide DNF runners: cleaner board, but loses the story of the race.
2. Merge DNF and cutoff: less UI, but misrepresents what happened.

## Consequences

- Easier: users always know the race status and data freshness.
- Harder: more states to design and test.
- Accessibility: status conveyed by text, not color alone.

## References

- Related to 0004 (status color).
