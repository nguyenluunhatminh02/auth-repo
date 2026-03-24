-- V6__fix_users_table_columns.sql
-- Fix users table to match entity definition

-- Drop password column if both password and password_hash exist (created by hibernate ddl-auto)
ALTER TABLE users DROP COLUMN IF EXISTS password;

-- Make password_hash nullable (entity allows it for OAuth users)
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'users' AND column_name = 'password_hash') THEN
        ALTER TABLE users ALTER COLUMN password_hash DROP NOT NULL;
    END IF;
END $$;

-- Add missing columns
ALTER TABLE users ADD COLUMN IF NOT EXISTS max_devices INTEGER NOT NULL DEFAULT 3;
ALTER TABLE users ADD COLUMN IF NOT EXISTS email_verified_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE users ADD COLUMN IF NOT EXISTS password_changed_at TIMESTAMP WITH TIME ZONE;

-- Remove failed_login_attempts column (managed in login_attempts table)
ALTER TABLE users DROP COLUMN IF EXISTS failed_login_attempts;

-- Make first_name and last_name nullable to match entity
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'users' AND column_name = 'first_name') THEN
        ALTER TABLE users ALTER COLUMN first_name DROP NOT NULL;
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'users' AND column_name = 'last_name') THEN
        ALTER TABLE users ALTER COLUMN last_name DROP NOT NULL;
    END IF;
END $$;

-- Increase length of first_name and last_name columns
ALTER TABLE users ALTER COLUMN first_name TYPE VARCHAR(100);
ALTER TABLE users ALTER COLUMN last_name TYPE VARCHAR(100);
