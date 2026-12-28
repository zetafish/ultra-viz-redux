# 0019. Race identity: synthetic id and mnemonic slug

- Status: accepted
- Date: 2026-12-06
- Deciders: <names>
- Scope: cross-cutting

## Context and Problem Statement

`race.id` is a `TEXT` primary key that holds an admin-chosen mnemonic such as
`test-2027`. A human label is doing database identity work: every join, event
log reference, and future foreign key carries it, and a typo becomes permanent
identity. We want synthetic keys for the data model and a separate, readable
handle for people and public links. The project is local-only, so the schema
can be rewritten instead of migrated in place.

## Decision Drivers

- Internal identity should be compact, generated, and free of business meaning.
- Humans and URLs still need a readable, stable name.
- The event log and reset semantics (ADR 0018) need a stable race key.
- No production data or migrations to preserve yet.

## Considered Options

1. Synthetic `BIGINT` identity primary key plus a unique mnemonic `slug`.
2. Keep the text primary key and rename it to `slug`.
3. Use a `UUID` primary key.
4. Rewrite `race.id` to a synthetic key and recreate the row when a label
   changes.

## Decision

Chosen option: "Option 1", because it separates internal identity from the
human handle with almost no cost and avoids carrying a text key through the
event log.

- `race.id` is `BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY`. It is
  server-generated, never accepted from onboarding input, and used for all
  internal references (runner rows, event rows, snapshot caches, foreign keys).
- `race.slug` is `TEXT NOT NULL UNIQUE` and holds the mnemonic. It is set at
  onboarding and is immutable once the race is live, so public links and
  stream identities stay valid. Renaming is treated as a reset, not an edit.
- Onboarding accepts `:race/slug`; responses carry both `:race/id` (number) and
  `:race/slug` (string).
- `migrations/0001-race.up.sql` is rewritten rather than adding a migration.
  Local data is disposable; drop and recreate the database to apply it.

## Consequences

### Positive

- Compact, generated internal keys; no business label leaks into joins.
- The readable mnemonic remains for admin UI and public-facing identifiers.
- The event log can use `race_id BIGINT` without string-key bloat.
- Duplicate prevention stays clear: `slug` is unique and the source triple is
  unique.

### Negative

- Every race payload now distinguishes `id` from `slug`; the wire and frontend
  must not conflate them.
- Slug immutability is a rule to enforce, not a database guarantee.
- Rewriting `0001` requires dropping local data and the migration state.

### Neutral

- If slugs must be editable later, add an explicit rename operation and keep
  old slugs as aliases; do not mutate identity.
- The public `:race/id` in ADR 0018's envelope should be read as the slug unless
  the wire is deliberately switched to numeric ids.

## Links

- Related ADRs: 0012 (persistence), 0017 (snapshot storage), 0018 (epoch and
  reset)
- References: R5 in `REQUIREMENTS.md`, `migrations/0001-race.up.sql`,
  `uv2.schema/Onboarding`
