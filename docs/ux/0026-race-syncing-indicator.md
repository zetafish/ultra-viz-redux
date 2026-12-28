# 0026. Race syncing indicator

- Status: proposed
- Date: 2026-12-25
- Scope: interaction
- Related ADRs: 0009 (live state contract), 0017 (snapshot storage and fetch
  engine), 0026 (incremental sync progress and intermediate snapshots)

## Decision

While a race's activation state is `fetching`, the race page shows a text
status directly below the race header:

- with source progress: `Syncing race data: N of M runners fetched`
- without source progress: `Syncing race data...`

The status uses `role="status"` so screen readers announce updates politely.
Standings already fetched are shown below it as usual. When there are no
standings rows yet, the table area reads `Standings will appear as runners are
synced.` instead of `No standings.` While syncing, the page refreshes races and
standings every 2 seconds and stops when the activation state leaves `fetching`.

## Evidence

Reasoned hypothesis: a long source fetch can leave the race page looking
permanently empty, which makes it hard to distinguish "not fetched yet" from
"no results". Progressive standings give viewers something useful early, and
the runner count explains remaining wait. Confirm whether viewers leave the page
during long first syncs waiting for a race; if they do, a blocker or
notification may be needed.

## Alternatives considered

1. Block the race page until fetch completes: simpler status, but hides partial
   results that are already valid.
2. Show only a spinner or color: less informative and fails the text/color
   pairing rule.
3. Put progress only in the admin page: admins can see it, but race viewers
   cannot tell why standings are incomplete.

## Consequences

- Easier: viewers see both progress and partial standings.
- Harder: the race page needs polling while an import is in flight and must stop
  it cleanly on navigation.
- Accessibility: status is conveyed in text with a polite live region; no
  motion or color-only cue.

## References

- `REQUIREMENTS.md` R6
- ADR 0026
