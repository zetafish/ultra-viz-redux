# 0020. Source identity includes list and contest

- Status: accepted
- Date: 2026-12-06
- Deciders: <names>
- Scope: backend

## Context and Problem Statement

A raceresult publish URL carries a contest and a list id in its fragment, for
example `https://my.raceresult.com/336870/results#1_5E0213`. One event and page
can host several contests (24h, 12h, 6h, team), each with its own list. The race
source recorded only type, event id, and page, so two contests of the same event
looked like the same source, and the adapter's list/contest selection could not
be reproduced after a restart.

## Decision

Store `source_list` and `source_contest` alongside the existing source columns.
Both are `TEXT NOT NULL DEFAULT ''` and are part of the source uniqueness
constraint: `(source_type, source_event_id, source_page, source_list,
source_contest)`. Onboarding accepts them as optional `:source/list` and
`:source/contest` strings. When importing a publish URL, the fragment supplies
them.

Empty strings keep the constraint meaningful despite SQL's `NULL` uniqueness
semantics. The adapter continues to accept a list name or id and a contest id.
`migrations/0001-race.up.sql` is rewritten because the project is local-only and
data is disposable.

## Consequences

### Positive

- Two contests of one event can be onboarded as separate races.
- The fetch engine can select the same list after a restart.
- The source triple remains a readable prefix of the wider key.

### Negative

- The source key grows and every insert must pass list and contest (or empty).
- Importing from a URL is now the reliable way to fill them; manual entry can
  still leave them empty and fall back to the first list.

### Neutral

- Non-raceresult sources can leave both columns empty.
- Future sources with their own subdivisions may add more source key parts.

## Links

- Related ADRs: 0012 (persistence), 0017 (snapshot storage and fetch),
  0019 (race identity)
- References: `docs/sources/raceresult.md`, R5 in `REQUIREMENTS.md`
