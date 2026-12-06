# Requirements

## Status markers

Each requirement carries its status in the title.

| Marker             | Emoji | Meaning                                                       |
|--------------------|-------|---------------------------------------------------------------|
| `TODO`             | ⬜    | Not started.                                                  |
| `WIP`              | 🚧    | Started, not complete, or behavior not yet verified.          |
| `DONE`             | ✅    | Implemented and covered by tests.                             |
| `SUPERSEDED by Rn` | ⏭️    | Replaced by requirement Rn; kept for history, not maintained. |

Each marker pairs an emoji with its text. The text is authoritative: it stays
greppable and readable by screen readers, and the emoji never carries meaning
alone.

## R1. Home page lists onboarded races (✅ DONE)

The home page shows the races onboarded into the system, newest first.

## R2. Race page for catalog fixtures (✅ DONE)

The race page for the stub catalog fixtures is reachable by direct URL. The
header shows the event name, date, flag + city, country, and a link to the
official results. The header is followed by the standings table (R3). The home
page no longer links to it; wiring onboarded races to a detail page is out of
scope.

## R3. Race standings table (✅ DONE)

The race page shows the standings at the current moment in a table with these
columns: position, name, laps, km, time, avg pace, last lap. Data is derived
from the sittard fixtures until a live source is wired in.

## R4. Runner detail page (✅ DONE)

Clicking a runner in the standings table navigates to a runner detail page.
The page shows the runner's name, event context, and current stats: position,
laps, distance, time, avg pace, and last lap. Data is derived from the sittard
fixtures until a live source is wired in.

## R5. Admin onboards races (✅ DONE)

An admin page lets an admin add a race to the database. Onboarding creates the
race entry only and fetches no race data. The page lists races with their
onboarding state.

## R6. Activate onboarded races (🚧 WIP)

Activation is a separate action from onboarding:

- no data yet: run a full fetch and store the fold;
- data exists and the race is finished: do nothing;
- data exists and the race is not finished: start the poller.

Activation is idempotent. The page lists each race with two status columns:

- Race status: `not started`, `started`, or `finished`, derived from the race's
  start and finish times against the current time.
- Activation status: `deactivated` (`onboarded`, `paused`, or `error`) or
  `activated` (`fetching`, `polling`, or `archived`). The internal
  `:race/activation-state` keeps its finer values; per-action outcome text
  reports paused and error separately.

The page reports the outcome of each action. Activation can be stopped, and a
mis-activated race can be reset to `onboarded` before editing its source and
activating again.
