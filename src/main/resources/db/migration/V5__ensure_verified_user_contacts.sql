-- Repair migration for databases created before V3 was applied.
-- PostgreSQL makes this safe for both fresh and already-migrated databases.
ALTER TABLE users ADD COLUMN IF NOT EXISTS verified_at TIMESTAMPTZ;
