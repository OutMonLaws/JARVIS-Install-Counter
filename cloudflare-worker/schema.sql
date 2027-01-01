CREATE TABLE IF NOT EXISTS installations (
  install_hash TEXT PRIMARY KEY NOT NULL,
  created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_installations_created_at
  ON installations(created_at);
