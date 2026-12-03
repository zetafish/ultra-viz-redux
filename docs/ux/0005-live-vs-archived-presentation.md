# 0005. Live vs archived presentation

- Status: proposed
- Date: 2026-12-03
- Scope: interaction
- Related ADRs: 0004 (SSE), 0009 (live state contract)

## Decision

Define how live and archived races differ in presentation. Proposed:

- Live: a clear live indicator, last-updated timestamp, and cursor defaults to
  now.
- Archived: no live indicator, cursor defaults to the final state, and the page
  is fully functional without a stream.
- Transition live to finished is explicit (a terminal event), not silent.
- If the stream drops, show a reconnect banner and keep the last local state
  interactive.

## Evidence

TBD. Confirm whether archived viewers expect to land on the final results or the
start, and how a dropped stream should be surfaced.

## Alternatives considered

1. Same chrome for both: less code, less clarity about freshness.
2. Separate archive UI: clearer, but duplicates the dashboard.

## Consequences

- Easier: users always know if data is current or final.
- Harder: handling the live-to-finished transition cleanly.
- Accessibility: the live indicator must not rely on motion alone.

## References

- Related to 0002 (time cursor), 0003 (race states).
