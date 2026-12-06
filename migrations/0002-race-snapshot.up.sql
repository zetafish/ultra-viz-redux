CREATE TABLE race_snapshot (
  race_id BIGINT NOT NULL REFERENCES race (id) ON DELETE CASCADE,
  epoch INTEGER NOT NULL CHECK (epoch > 0),
  fetched_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  snapshot JSONB NOT NULL,
  PRIMARY KEY (race_id, epoch)
);
