CREATE TABLE IF NOT EXISTS messages (
  id TEXT PRIMARY KEY,
  title TEXT NOT NULL,
  speaker TEXT NOT NULL DEFAULT 'Jehovah Ezer',
  date TEXT NOT NULL,
  duration TEXT NOT NULL DEFAULT 'Video',
  description TEXT NOT NULL DEFAULT '',
  kind TEXT NOT NULL DEFAULT 'Video',
  media_key TEXT NOT NULL UNIQUE,
  mime_type TEXT NOT NULL DEFAULT 'application/octet-stream',
  size_bytes INTEGER NOT NULL DEFAULT 0,
  audience TEXT NOT NULL DEFAULT 'All',
  is_series INTEGER NOT NULL DEFAULT 0,
  series_name TEXT NOT NULL DEFAULT '',
  created_at INTEGER NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_messages_created_at ON messages(created_at DESC);
