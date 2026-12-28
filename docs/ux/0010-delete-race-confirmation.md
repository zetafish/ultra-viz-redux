# 0010. Delete race requires typing the slug

- Status: accepted
- Date: 2026-12-06
- Scope: interaction
- Related ADRs: 0009 event log, 0012 persistence

## Decision

Each admin race row has a `Delete` button. It opens a modal that names the race,
warns that the race, its snapshots, and standings are permanently removed, and
asks the admin to type the race's slug. The destructive submit stays disabled
until the input matches the slug exactly. `Cancel` closes the dialog without a
request.

## Evidence

Deletion cannot be undone and removes fetched history, so a single click is too
easy to trigger by accident. Typing the slug is a deliberate, race-specific
confirmation that does not rely on remembering an unrelated phrase.

## Alternatives considered

1. Browser `confirm()`: fast, but easy to click through and cannot require a
   typed value.
2. Confirmation checkbox: weaker than typing and still one click away.

## Consequences

- Deletion needs one extra deliberate step.
- The modal blocks the page while open; keyboard focus starts on the slug input.
- The dialog exposes role, title, and alert semantics for assistive technology.

## References

- REQUIREMENTS.md R9.
