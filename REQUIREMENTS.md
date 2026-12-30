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
the race name, date, flag + city, country, and the source results link, followed
by race details (R12). It is followed by the standings table (R3). The stub
catalog fixtures remain reachable by direct URL.

## R3. Race standings table (✅ DONE)

The race page shows the standings at the current moment in a table with these
columns: position, name, laps, km, time, avg pace, last lap. For onboarded races
the rows are derived from the race's stored snapshot; the catalog fixtures
remain for the direct-URL fixture pages.

## R4. Runner detail page (✅ DONE)

Clicking a runner in the standings table navigates to a runner detail page.
The header shows the event context and a runner picker that switches to another
runner in the same race, filterable by name or bib, without leaving the page.
Below it is a chart whose views are defined in R4.1, R4.3, R4.4, and R4.5,
plus the Splits view in R4.6 and the Laps view in R4.7, followed by
current stats: position, laps, distance, time, avg pace, and last lap. For
onboarded races the stats come from the stored snapshot; the catalog fixtures
remain for fixture pages.

## R4.1. Runner pace view (✅ DONE)

The chart's `Pace` view plots pace over elapsed time with a configurable
trailing rolling window of laps (default 1 lap, duration-weighted average over
the available laps, persisted in `uv2.runner.pace-window`). Backyard ultra
races do not offer this option; their `Pace` view always plots raw per-lap
pace, and their `Time` view plots each lap's duration clamped to 20-60 minutes
with missing lap values omitted. The fastest point is marked, and stop laps are pinned to the top edge as
labelled triangles and shaded as gray pause columns so they do not flatten the
axis.

## R4.2. Runner comparison (✅ DONE)

Next to the runner picker is a multi-select `Compare with` picker, empty by
default, listing the other runners in the race and capped at five. It can be
cleared with `Clear all`. Selecting runners draws their series in every chart
view, in distinct colors with a legend naming every runner, on axes that cover
them. The hover shows one row per runner with the lap number, name, and the
active view's measures. The selection is remembered per race across reloads.

## R4.3. Runner projection view (✅ DONE)

The chart's `Projection` view keeps the distance already covered at each point
and adds the distance projected for the remaining race time if the pace holds:
by default the cumulative pace since the start, or, with the `Average pace over
last [ ] laps` control, the duration-weighted average pace over the trailing
`N` laps ending at that lap (blank means all laps, persisted in
`uv2.runner.projection-window`). With all laps the chart keeps its dual axes:
the left axis shows cumulative pace and the right axis the projected distance.
With a trailing window the left pace axis is replaced by a single projected-km
axis, since one projected height no longer maps to one pace. Slow-lap segments
are dotted, and every lap has a visible point. The primary runner and every compared runner draw on
shared axes, and the hover shows the lap number, name, pace, and projected
distance, noting `(last N laps)` when a window is active. Pauses remain shaded
gray. This view replaces the former `Cum Pace` view.

## R4.4. Runner distance view (✅ DONE)

The chart's `Distance` view plots the runner's cumulative distance over
elapsed time, using recorded lap elapsed times and cumulative lap distances
when present. Compared runners share zero-based kilometre axes. Slow-lap
segments are dotted, pauses remain shaded gray, and the hover shows the lap
number, name, and cumulative distance in kilometres.

## R4.5. Runner gap view (✅ DONE)

The chart's `Gap` view plots the signed distance difference between the primary
runner and each runner selected in `Compare with` over elapsed time, sampled at
the merged lap timestamps of both runners so each runner's own lap cadence and
stops shape the line. Positive means the primary runner is ahead. Gap
lines use the compared runners' colors; the primary runner is also drawn at
zero in its own color. Point markers appear at each runner's own lap
completions rather than at the merged timestamps. Axes are signed kilometre
axes including zero, and the hover shows the lap number, runner, and signed
gap. With no runner selected, the view explains how to populate it.

## R4.6. Runner splits view (✅ DONE)

The runner page's view switch starts with a `Splits` button. Timed races show a
timed splits table followed by a distance splits table. The timed table has
columns `Time`, `Distance (km)`, `Position`, `Behind leader (km)`,
`Section (km)`, and `Pace`. Rows list `6h`, `12h`, `18h`, `24h`, then daily splits
(`2d`, `3d`, and so on) within the race duration, including splits after a
runner stopped earlier (holding their final distance). `Section` is the distance
since the previous timed split, `Pace` is the pace on that section, `Position`
is the rank by distance covered at that split across the standings, and
`Behind leader` is the leader's distance minus the runner's distance.

The distance splits table has columns `Distance`, `Time`, `Position`,
`Behind leader`, `Section time`, and `Pace`, and also appears alone for
distance-format races. Rows list `Marathon`, `50km`, `50mi`, `100km`, `100mi`,
`200km`, `250km`, `300km`, then every 100 km after that, up to the runner's
covered distance. `Position` ranks runners reaching the distance by split time;
`Behind leader` is time behind the fastest runner at that distance;
`Section time` and `Pace` cover the segment since the previous distance split.
Between laps, timed split distances and distance split times are interpolated.
The backyard ultra runner page offers `Pace` and `Time` views.

## R4.7. Runner laps view (✅ DONE)

Timed races add a `Laps` button between `Splits` and `Pace` on the runner page;
distance and backyard ultra races do not offer it. It shows a laps table with
columns `Lap`, `Distance`, `Lap time`, `Total Time`, `Pace (min/km)`,
`Speed (km/u)`, `Cum Pace`, and `Cum Speed`. `Distance` is the cumulative
distance at the end of each lap. Lap pace and speed use that lap's distance
(the increase in cumulative distance) and time; cumulative pace and speed use
the total time and cumulative distance. Distances show three decimals,
durations and paces render as `m:ss` under an hour and `h:mm:ss` above, and
speeds show one decimal. A runner with no laps sees `No laps.`.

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

Activation is idempotent. The page lists each race with its race status, an
`Active` switch, and its internal state:

- Race status: `not started`, `started`, or `finished`, derived from the race's
  start and finish times against the current time.
- Active switch: on for `fetching`, `polling`, and `archived`; off otherwise.
  Activating or stopping flips it immediately while the action is in flight and
  reverts to the stored state if the action fails. It is disabled while the
  action is loading or the state is `fetching` or `archived`.
- State: the internal `:race/activation-state` value (`onboarded`, `fetching`,
  `polling`, `paused`, `archived`, or `error`). Per-action outcome text reports
  paused and error separately.

While a full fetch is in flight, intermediate snapshots are stored as runners
are fetched, and the race page shows a syncing indicator with runner progress
when the source reports it. A partial snapshot from a failed fetch is not
treated as complete; retrying fetches again. When standings are present but the
first sync did not finish, the race page shows an incomplete notice.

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

## R10. Time travel on the race page (🚧 WIP)

A viewer can move a time control on the race page to see the race as it stood at
any earlier moment. As the control moves, the leaderboard and the Laps view
update immediately to that moment, without reloading the page or losing the
current mode. The pinned moment is shown as text.

While the viewer is looking at an earlier moment, incoming live data does not
change what is shown. Leaving time travel returns to the live race, showing
everything that happened in the meantime. A finished race can be reviewed the
same way.

## R11. Race Laps view lap grouping and pace formatting (✅ DONE)

The race page's Laps view offers a `Laps per block` option with choices 1, 2, 3,
4, 5, 10, 20, and 50 laps, defaulting to 1 lap. Consecutive laps are collapsed
into blocks whose width is the sum of their durations; block color and tooltips
use the block's average lap pace. The selected block size persists across
reloads and navigation. The gap rule applies to blocks so grouping exposes gaps
on high-lap races, and tooltip durations and paces render rounded to whole
seconds as `h:mm:ss` or `m:ss`.

On timed races the pace strip also offers an `Absolute` lap color mode beside
`Own median` and `Field median`. It colors each block by its own pace using
eight geometric bands
spanning the 5th to 95th percentile of the displayed blocks across all runners,
with the computed pace ranges named in the legend. The bands follow the
selected block size and time cursor and are independent of the runner.

## R12. Race overview details (✅ DONE)

The race header shows race details below the date, location, and results link:
the format and duration (for example `Timed · 24 hours` or `Backyard ultra`),
the lap distance derived from the standings' cumulative lap distances when
available (for example `0.4 km`), the runner count, and the race timezone.
Details without available data are omitted.
