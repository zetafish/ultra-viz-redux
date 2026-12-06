CREATE TABLE race (
  id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  slug TEXT NOT NULL UNIQUE,
  name TEXT NOT NULL,
  started_at TIMESTAMPTZ NOT NULL,
  finished_at TIMESTAMPTZ,
  tz TEXT NOT NULL,
  rules JSONB NOT NULL,
  country TEXT,
  city TEXT,
  source_type TEXT NOT NULL,
  source_event_id BIGINT NOT NULL,
  source_page TEXT NOT NULL,
  source_list TEXT NOT NULL DEFAULT '',
  source_contest TEXT NOT NULL DEFAULT '',
  activation_state TEXT NOT NULL DEFAULT 'onboarded'
    CHECK (activation_state IN ('onboarded', 'fetching', 'polling', 'paused', 'archived', 'error')),
  epoch INTEGER NOT NULL DEFAULT 1 CHECK (epoch > 0),
  fetched_at TIMESTAMPTZ,
  last_error TEXT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT race_source_unique
    UNIQUE (source_type, source_event_id, source_page, source_list, source_contest)
);
--;;
CREATE INDEX race_started_at_idx ON race (started_at DESC);
