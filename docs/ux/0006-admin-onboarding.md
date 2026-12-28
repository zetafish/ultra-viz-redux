# 0006. Admin race onboarding and activation

- Status: accepted
- Date: 2026-12-06
- Scope: interaction
- Related ADRs: 0009 (live state contract), 0017 (snapshot storage and fetch
  engine), 0018 (race epoch and reset)

## Decision

Add an admin page at `/admin/races`, separate from the public dashboard.

**Race list.** A table of races with: name, date, source, race status,
activation status, last fetched, and row actions. Race status is `not started`,
`started`, or `finished`, derived from the start and finish times. Activation
status is `deactivated` (`onboarded`, `paused`, or `error`) or `activated`
(`fetching`, `polling`, or `archived`); it is shown separately from race status.
Internally these map to the finer activation states `onboarded`, `fetching`,
`polling`, `paused`, `archived`, and `error`, and the per-action outcome text
reports paused and error separately.

**Onboarding.** A form collects the source type (`raceresult`), source event id,
page, and display metadata (name, date, timezone, rules). Submitting creates the
race entry in `onboarded` state. It performs no fetch, so a race can be staged
before its data is needed.

**Activation.** A row action with these outcomes:

- no data: full fetch, then archive if the source says finished, otherwise
  start the poller;
- data exists and finished: nothing to do, and the action is disabled with an
  "Already finished" explanation;
- data exists and not finished: start the poller.

Activation is idempotent; activating an already active race does not start a
second poller. Each action reports progress and outcome inline: fetching,
started polling, archived, already finished, or failed with a reason and a
retry action. A failure leaves the race entry in place.

**Repairing a mis-activation.** Activation is reversible; otherwise a typo in
the source is unrecoverable.

- *Stop.* Stops the poller, waits for an in-flight fetch, and keeps the data in
  `paused`. Use it when the configuration is right but activation was early.
  Reactivating resumes.
- *Reset.* Stops the poller, voids the race's runners, events, and watermarks,
  bumps the race epoch, and returns it to `onboarded`. Use it when the source
  event id or page was wrong, or the fold must be refetched. Reset requires
  typing the race name and a reason. Voided rows are kept for audit and
  debugging but are never served.
- *Edit race.* Allowed in `onboarded` and `archived`. The form edits every
  field: slug, name, start, timezone, rules, country, city, and source. To
  change it while `fetching`, `polling`, `paused`, or `error`, reset first.
  This is the repair path for a wrong race; there is no in-place edit of live
  data.
- *Clients.* The snapshot carries the epoch. On an epoch change a client drops
  its local history for that race and takes the new snapshot; deltas tagged
  with an older epoch are ignored. Defined in ADR 0018.
- *Duplicates.* A duplicate with no data is voided or deleted before
  activation. Once activated, reset it first. Full delete stays out of v1.

**Guardrails.** These protect the fold, the poller, and public links.

- *No delete, but stop and reset exist.* Deleting a race would drop its runners
  and events, stop its poller, and break public links; it stays out of v1.
  Stop is safe and keeps data. Reset is the audited repair path and exists
  precisely so a mis-activation is not a one-way door; without it the only
  recovery is manual database surgery.
- *Race configuration is locked while data is live.* Every field, source and
  display metadata alike, is editable only when the race is `onboarded` (no
  data) or `archived` (finished, no poller). Changing the source while
  `fetching`, `polling`, or `paused` would fold passings from two different
  events under one race id, invalidate the list `mid` and per-runner checksums,
  and break passing ids and delta replay. Use reset first. A change on an
  archived race is an explicit re-onboard into an empty fold, not a silent
  in-place edit.
- *Only one poller per race.* Activation takes the race's advisory lock. If
  another activation holds it, the action reports "already active" instead of
  starting a second poller.
- *Activation is safe to retry.* It is idempotent, and a failure leaves the
  race entry and the last good data untouched.
- *Explain disabled controls.* When an action is unavailable, show why in text
  (helper text or tooltip), not just a greyed button, an icon, or a color.

## Evidence

TBD. The split between onboarding and activation is a reasoned hypothesis:
admins stage races ahead of time, and a fetch should not run until someone asks
for it. Confirm whether admins actually stage races in advance, or always
onboard and activate in one step. If the latter, collapse the flow into a
single action with the same underlying semantics.

## Alternatives considered

1. One "Add race" action that fetches immediately: fewer steps, but couples
   entry with load, starts a poller before the admin is ready, and makes staging
   impossible.
2. Auto-activate on onboard when the race is live: convenient, but hides when
   data is fetched and from where; rejected for an admin surface.
3. Bulk import: useful for archives, deferred until there is more than a
   handful of races.

## Consequences

- Easier: stage races, retry failures, and see activation state in one place.
- Harder: two-step flow, a stop/reset/epoch state machine, and client epoch
  handling to implement and test.
- Accessibility: actions are labeled buttons with text, not icon-only; progress
  and errors are announced and not conveyed by color alone.
- Open: reset/epoch wire semantics (ADR 0009 extension) and admin
  authentication and authorization are not decided here.

## References

- Requirements R5, R6, R7, and R8 in `REQUIREMENTS.md`.
- ADR 0009 (sequence and resume), ADR 0017 (fetch engine states, finished
  races), ADR 0018 (epoch and reset).
