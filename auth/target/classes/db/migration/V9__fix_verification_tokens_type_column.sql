-- V9__fix_verification_tokens_type_column.sql
-- Fix verification_tokens table - drop token_type column
-- Entity uses 'type' but V1 migration created 'token_type'

-- Drop the old 'token_type' column (entity uses 'type')
ALTER TABLE verification_tokens DROP COLUMN IF EXISTS token_type;
