-- V7__fix_password_history_column.sql
-- Fix password_history table column name

-- Drop password column if both password and password_hash exist (created by hibernate ddl-auto)
ALTER TABLE password_history DROP COLUMN IF EXISTS password;
