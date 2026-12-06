# 0006. Admin race onboarding and activation

- Status: proposed
- Date: 2026-12-06
- Scope: interaction
- Related ADRs: 0017 (snapshot storage and fetch engine)

## Decision

Add an admin page at `/admin/races`, separate from the public dashboard.

**Race list.** A table of races with: name, date, source, activation state,
last fetched, and row actions. Activation states are `onboarded` (entry exists,
no data), `fetching` (full fetch running), `polling` (live data), `archived`
(finished, no poller), and `error` (last activation or fetch failed). Race
state (pre/live/finished) is shown separately from activation state.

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

**Guardrails.** Destructive actions (delete, deactivate) are out of scope for
this entry. Source configuration is editable only while a race is `onboarded`
or `archived`.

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
- Harder: two-step flow and an activation state machine to implement and test.
- Accessibility: actions are labeled buttons with text, not icon-only; progress
  and errors are announced and not conveyed by color alone.
- Open: admin authentication and authorization are not decided here.

## References

- Requirement R5 in `REQS.md`.
- ADR 0017 (fetch engine states, finished races).
