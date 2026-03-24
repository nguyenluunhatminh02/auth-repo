-- V3__add_missing_audit_columns.sql
-- Add missing columns to audit_logs table

ALTER TABLE audit_logs ADD COLUMN IF NOT EXISTS device_id VARCHAR(255);
ALTER TABLE audit_logs ADD COLUMN IF NOT EXISTS resource_type VARCHAR(50);
ALTER TABLE audit_logs ADD COLUMN IF NOT EXISTS resource_id VARCHAR(100);
ALTER TABLE audit_logs ADD COLUMN IF NOT EXISTS details_json JSONB;
ALTER TABLE audit_logs ADD COLUMN IF NOT EXISTS success BOOLEAN NOT NULL DEFAULT TRUE;

-- Create index for device_id
CREATE INDEX IF NOT EXISTS idx_audit_logs_device ON audit_logs(device_id);
