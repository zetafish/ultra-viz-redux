# 0012. Persistence and migrations

- Status: accepted
- Date: 2026-12-03
- Deciders: <names>
- Scope: backend

## Context and Problem Statement

Races are an append-only event log (ADR 0009), and the dashboard queries current
and historical state. We need a durable store, a query approach, and a migration
strategy.

## Decision Drivers

- Fits an append-only event log with corrections
- Efficient time-ordered queries for splits and leaderboards
- Simple operations for a small team
- Mature Clojure tooling

## Considered Options

1. PostgreSQL with next.jdbc and HoneySQL, migrations via Migratus
2. PostgreSQL with plain SQL and next.jdbc
3. XTDB (bitemporal, query history directly)
4. SQLite for single-node simplicity

## Decision

Use PostgreSQL with next.jdbc and HoneySQL, migrations via Migratus, connection
pooling via HikariCP.

Store events append-only in an `events` table keyed by event id with a per-race
`sequence`; unique `(race_id, sequence)` and a unique event id enforce ordering
and idempotency (ADR 0009). Derive snapshots and checkpoints from it, and
materialize a `snapshots` table if recompute cost grows.

XTDB was rejected: time travel runs on the client from the full state it already
mirrors, so the server never needs bitemporal "as of" queries. XTDB would
duplicate the event log and add substantial operational complexity.

## Consequences

### Positive

- Mature store with strong time-ordered queries and JSONB payloads.
- Unique constraints give idempotent writes for free (ADR 0009).
- next.jdbc and HoneySQL stay close to SQL; no ORM magic.

### Negative

- Deriving historical state is application logic, not free from the database.
- One more service to operate than SQLite would require.

### Neutral

- Checkpoints (ADR 0009) may be materialized into tables if recompute cost grows.
- HikariCP manages the connection pool.

## Links

- Related ADRs: 0009 (live state contract), 0011 (system composition),
  0013 (configuration)
- References: https://github.com/seancorfield/next-jdbc,
  https://github.com/seancorfield/honeysql, https://github.com/yogthos/migratus
