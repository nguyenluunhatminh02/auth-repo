-- V8__fix_verification_tokens_column.sql
-- Fix verification_tokens table to match VerificationToken entity
-- Entity uses 'token_hash' but V1 migration created 'token' column

-- Drop the old 'token' column (entity uses 'token_hash')
ALTER TABLE verification_tokens DROP COLUMN IF EXISTS token;

-- Also drop 'verified' column if it exists (entity uses 'used' instead)
ALTER TABLE verification_tokens DROP COLUMN IF EXISTS verified;
