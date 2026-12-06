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

## R2. Race page for onboarded races (✅ DONE)

Clicking a race on the home page opens its race page by slug. The header shows
the race name, date, flag + city, country, and the raceresult results link. It
is followed by the standings table (R3). The stub catalog fixtures remain
reachable by direct URL.

## R3. Race standings table (✅ DONE)

The race page shows the standings at the current moment in a table with these
columns: position, name, laps, km, time, avg pace, last lap. For onboarded races
the rows are derived from the race's stored snapshot; the catalog fixtures
remain for the direct-URL fixture pages.

## R4. Runner detail page (✅ DONE)

Clicking a runner in the standings table navigates to a runner detail page.
The page shows the runner's name, event context, a chart switchable between lap
pace and cumulative average pace over elapsed time, and current stats: position, laps, distance, time, avg pace, and
last lap. For onboarded races the stats come from the stored snapshot; the
catalog fixtures remain for fixture pages.

## R5. Admin onboards races (✅ DONE)

An admin page lets an admin add a race to the database. Onboarding creates the
race entry only and fetches no race data. The page lists races with their
onboarding state.

## R6. Activate onboarded races (✅ DONE)

Activation is a separate action from onboarding and runs one synchronous full
fetch:

- no snapshot: run a full fetch and store the fold; archive the race if the
  source says finished or it is past its finish time, otherwise leave it
  `paused`;
- snapshot exists and the race is finished: do nothing;
- snapshot exists and the race is not finished: leave it `paused` (polling is
  R7).

Activation is idempotent. The page lists each race with two status columns:

- Race status: `not started`, `started`, or `finished`, derived from the race's
  start and finish times against the current time.
- Activation status: `deactivated` (`onboarded`, `paused`, or `error`) or
  `activated` (`fetching`, `polling`, or `archived`). The internal
  `:race/activation-state` keeps its finer values; per-action outcome text
  reports paused and error separately.

The page reports the outcome of each action. Activation can be stopped, and a
mis-activated race can be reset to `onboarded` and activated again. Starting
and stopping a live poller is R7.

## R7. Poll live races (⬜ TODO)

When activation stores data for a race that has not finished, keep its fold
current by polling the source until the race finishes, then archive it. Polling
is idempotent and keeps one poller per race. Stop pauses the poller and keeps
the data; reactivation resumes it. Reset stops the poller before bumping the
epoch and re-onboarding.

## R8. Edit a race (✅ DONE)

An admin can edit an onboarded or archived race's fields: slug, name, start,
timezone, rules, country, city, and source (type, event id, page, list,
contest), then activate it again. A race with live data must be reset first.
Editing is the repair path for a wrong race; there is no in-place edit of live
data. Editing returns the race to `onboarded` and bumps its epoch.

## R9. Delete a race (✅ DONE)

An admin can permanently delete a race from the admin page. Deletion removes
the race row and all of its stored snapshots. The button asks for confirmation
and only enables the delete action once the admin types the race's slug exactly.
