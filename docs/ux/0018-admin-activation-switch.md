# 0018. Activation switch in the admin race list

- Status: proposed
- Date: 2026-12-22
- Scope: interaction
- Related UX: 0006 (admin onboarding and activation)

## Decision

Replace the separate Activate and Stop buttons with one on/off switch per race
row in `/admin/races`, under an `Active` column.

- The switch reflects the derived activation status: `on` for `fetching`,
  `polling`, and `archived`; `off` otherwise.
- Flipping it on dispatches activate; flipping it off dispatches stop. It moves
  to the requested position immediately (optimistic) and reverts to the stored
  state if the action fails.
- While any action is loading, or the state is `fetching` or `archived`, the
  switch is disabled. The helper text explains why: "Activation in progress.",
  "Finished race is archived.", or "Working...".
- The server rejects a second activation for a race that is already activating
  and reports "Activation already in progress." instead of starting a second
  fetch or poller.

## Evidence

Two buttons for opposite states force the admin to read state and pick one.
A switch mirrors the concept of activation directly and makes the opposite
action obvious. Disabling it while work is in flight prevents accidental
double activation at the UI, while the server-side guard remains authoritative.
Taxonomy: desktop-style toggle with `role="switch"`, `aria-checked`, and an
`Activation for <race name>` label.

## Alternatives considered

1. Keep Activate/Stop buttons and only disable the active one: less clear at a
   glance which state the race is in.
2. Optimistic switch with no disabled state: feels faster but invites
   double-clicks and hides that a long fetch is running.

## Consequences

- Easier to see at a glance whether a race is active.
- Harder: an `archived` race shows the switch on but disabled, so the explanation
  text is required to avoid a broken-looking control.
- Accessibility: native checkbox semantics exposed as a switch, with visible
  On/Off text in addition to position and color.
