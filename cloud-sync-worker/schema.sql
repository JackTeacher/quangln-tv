CREATE TABLE IF NOT EXISTS users (
  id TEXT PRIMARY KEY,
  email TEXT UNIQUE NOT NULL,
  kdf_salt TEXT NOT NULL,
  auth_salt TEXT NOT NULL,
  auth_hash TEXT NOT NULL,
  created_at_ms INTEGER NOT NULL,
  auth_provider TEXT NOT NULL DEFAULT 'password',
  google_sub TEXT,
  display_name TEXT NOT NULL DEFAULT '',
  e2ee_mode TEXT NOT NULL DEFAULT 'password',
  quick_e2ee_key TEXT NOT NULL DEFAULT ''
);
CREATE UNIQUE INDEX IF NOT EXISTS idx_users_google_sub ON users(google_sub) WHERE google_sub IS NOT NULL;

CREATE TABLE IF NOT EXISTS sessions (
  token_hash TEXT PRIMARY KEY,
  user_id TEXT NOT NULL,
  created_at_ms INTEGER NOT NULL,
  expires_at_ms INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_sessions_user ON sessions(user_id);
CREATE INDEX IF NOT EXISTS idx_sessions_exp ON sessions(expires_at_ms);

CREATE TABLE IF NOT EXISTS sync_blobs (
  user_id TEXT PRIMARY KEY,
  revision INTEGER NOT NULL DEFAULT 0,
  ciphertext TEXT NOT NULL,
  iv TEXT NOT NULL,
  updated_at_ms INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS device_codes (
  user_code TEXT PRIMARY KEY,
  poll_secret_hash TEXT NOT NULL,
  tv_public_key TEXT NOT NULL,
  status TEXT NOT NULL DEFAULT 'pending',
  user_id TEXT,
  user_email TEXT,
  issued_token TEXT,
  wrapped_key TEXT,
  ephemeral_pub TEXT,
  iv TEXT,
  expires_at_ms INTEGER NOT NULL,
  auth_provider TEXT NOT NULL DEFAULT 'password',
  display_name TEXT NOT NULL DEFAULT '',
  e2ee_mode TEXT NOT NULL DEFAULT 'password'
);
CREATE INDEX IF NOT EXISTS idx_device_codes_exp ON device_codes(expires_at_ms);

CREATE TABLE IF NOT EXISTS google_exchanges (
  exchange_code TEXT PRIMARY KEY,
  user_id TEXT NOT NULL,
  email TEXT NOT NULL,
  display_name TEXT NOT NULL DEFAULT '',
  is_new_user INTEGER NOT NULL DEFAULT 0,
  e2ee_mode TEXT NOT NULL DEFAULT '',
  kdf_salt TEXT NOT NULL DEFAULT '',
  quick_e2ee_key TEXT NOT NULL DEFAULT '',
  token TEXT NOT NULL,
  expires_at_ms INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_google_exchanges_exp ON google_exchanges(expires_at_ms);
