# 0016. Race timeline slider

- Status: proposed
- Date: 2026-12-07
- Scope: interaction
- Related ADRs: 0009 (live state contract), 0024 (client folds lap arrays)
- Related UX: 0002 (shared time cursor), 0007 (lap strip), 0015 (BYU pace)

## Decision

The race page gets the first implementation of the shared time cursor (UX
0002). A timeline slider sits under the race header, above the `[Ranking]
[Laps]` switch, and drives the leaderboard and the Laps view together.

- **Range.** The slider spans `0` to the race's current maximum, where a timed
  race uses `duration-h * 3600` and every other format uses the largest lap
  elapsed time. A backyard ultra is open ended, so its maximum snaps up to an
  hour league (24, 48, then 72 and every 24) to simulate the whole window
  before any runner has covered it. For a finished race the maximum is fixed.
- **Live.** With no cursor the page shows the server's current rows. Dragging
  the slider pins the page to that moment; a `Live` button returns to now.
- **Readout.** The pinned moment is shown as text (`Pinned at 14:32:05`) beside
  the slider, in addition to the thumb position, so the state is not carried by
  color or position alone.
- **URL.** The pinned cursor lives in the query string, `?t=<elapsed-s>`. `Live`
  removes `t`. Reloading or sharing the URL reproduces the moment.
- **Keyboard.** Left/right arrows step one minute; Shift+arrow steps one hour
  (one yard for a backyard ultra); Home jumps to the start; End returns to
  `Live`.
- **Drag.** Pointer drag updates the cursor at most once per animation frame.
- **Laps view.** For timed races the time axis stays fixed to the race maximum so
  it does not rescale while scrubbing. A backyard ultra is simulated instead: the
  strip spans the hour league (24, 48, then 72 and every 24) that covers the
  cursor, so scrubbing back to hour 7 shows a twenty-four-hour window. Lap bars after
  the cursor are hidden, and medians, margins, and slowing marks are computed on
  the laps up to the cursor, so the strip reads as of that moment.
- **Runners with no lap yet.** A runner with no completed lap at the cursor is
  not listed.

The Ranking view keeps the same columns. Before the end of the race `Rest (m)`
is blank and distance comes from the last completed lap, because official totals
apply only at the finish.

## Evidence

UX 0002 establishes the shared cursor and requires keyboard control and a
visible pinned indicator; this entry fixes its first placement. Keeping the Laps
axis fixed avoids the bars changing scale under the pointer, which would make
scrubbing feel like the data moved rather than the clock. Resolving at lap ends
matches the resolution of the data and keeps the fold cheap (ADR 0024).

## Alternatives considered

1. Hover-scrub preview and click-to-pin (UX 0002): deferred; drag is the scrub.
2. Per-view cursors: breaks comparison between Ranking and Laps.
3. A separate replay mode: adds a mode switch for one interaction.
4. Server-computed rows per cursor move: more round-trips and latency.

## Consequences

- Easier: see who led and how the field looked at any lap boundary, and share a
  pinned moment by URL.
- Harder: the live feed must not disturb a pinned view; exiting resyncs to now.
- Accessibility: native range input with arrow/Home/End support and a text
  readout for the pinned moment.
