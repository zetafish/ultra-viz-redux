CREATE TABLE races (
  id UUID PRIMARY KEY,
  name TEXT NOT NULL,
  started_at TIMESTAMPTZ,
  finished_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE events (
  id UUID PRIMARY KEY,
  race_id UUID NOT NULL REFERENCES races(id) ON DELETE CASCADE,
  sequence BIGINT NOT NULL,
  type TEXT NOT NULL,
  occurred_at TIMESTAMPTZ NOT NULL,
  payload JSONB NOT NULL,
  correction_of UUID REFERENCES events(id),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  UNIQUE (race_id, sequence)
);

CREATE INDEX events_race_sequence_idx ON events (race_id, sequence);

CREATE TABLE snapshots (
  race_id UUID NOT NULL REFERENCES races(id) ON DELETE CASCADE,
  sequence BIGINT NOT NULL,
  state JSONB NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  PRIMARY KEY (race_id, sequence)
);
