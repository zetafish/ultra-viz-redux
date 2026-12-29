# UX Rationale Log

Records why the dashboard looks and behaves the way it does. This is the
companion to `docs/adr/`, split by audience:

- `docs/adr/` covers architecture and stack decisions that are expensive to
  reverse.
- `docs/ux/` covers visual, interaction, and content decisions that are
  empirical and cheap to reverse.

## What belongs here

- Layout and density choices (how a leaderboard compresses on small screens).
- Interaction patterns (hover, click, keyboard, the shared time cursor).
- State presentation (pre-race, live, finished, DNF, empty, loading, error).
- Data encoding (status colors, pace and delta display, units).
- Content and labeling.

## What does not belong here

Foundational decisions that are expensive to reverse go in ADRs: design tokens,
component library, accessibility baseline, interaction model, i18n.

## Naming and status

- Files are numbered: `NNNN-short-title.md`.
- Status: `proposed`, `accepted`, `superseded by NNNN`, `deprecated`.
- Apps change fast. Revise or supersede freely; this log is not immutable like
  accepted ADRs.

## Index

| ID   | Title                                   | Scope       | Status   |
|------|-----------------------------------------|-------------|----------|
| 0001 | Leaderboard density and responsive mode | visual      | accepted |
| 0002 | Shared time cursor interaction          | interaction | accepted |
| 0003 | Race states: pre, live, finished, DNF   | content     | accepted |
| 0004 | Status color and data encoding          | visual      | accepted |
| 0005 | Live vs archived presentation           | interaction | accepted |
| 0006 | Admin race onboarding and activation    | interaction | accepted |
| 0007 | Pace view with lap-duration strip       | visual      | accepted |
| 0008 | Theme switcher on the top right         | interaction | accepted |
| 0009 | Rectangular flag icons                  | visual      | accepted |
| 0010 | Delete race requires typing the slug     | interaction | accepted |
| 0011 | Runner pace chart                       | visual      | accepted |
| 0012 | Runner switcher in the runner header    | interaction | accepted |
| 0013 | Compare runners with others             | interaction | accepted |
| 0014 | Runner projection view                  | visual      | accepted |
| 0015 | Backyard ultra pace view and ranking    | visual      | accepted |
| 0016 | Race timeline slider                    | interaction | proposed |
| 0017 | Home race filters                       | interaction | proposed |
| 0018 | Activation switch in admin race list    | interaction | proposed |
| 0019 | Runner distance view                    | visual      | accepted |
| 0020 | Runner gap view                         | visual      | accepted |
| 0021 | Group laps into blocks in race pace strip | visual    | accepted |
| 0022 | Rolling window for the runner pace chart | interaction | accepted |
| 0023 | Trailing-lap average for the runner projection | interaction | accepted |
| 0024 | Absolute lap-pace colors in the race strip    | visual      | accepted |
| 0025 | Race overview details                         | content     | accepted |
| 0026 | Race syncing indicator                        | interaction | proposed |
| 0027 | Runner splits view                            | visual      | proposed |
| 0028 | No rolling window on the runner Pace and Time views for backyard ultras | interaction | accepted |
| 0029 | Backyard ultra runner Pace and Time views | visual | accepted |
| 0030 | Runner laps view | visual | accepted |

## Template

Copy `template.md` to `NNNN-short-title.md` to start a new entry.
