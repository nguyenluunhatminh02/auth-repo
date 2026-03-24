-- V2__seed_data.sql
-- Initial seed data for roles and permissions

-- Insert default roles
INSERT INTO roles (id, name, description) VALUES
    (uuid_generate_v4(), 'ROLE_USER', 'Standard user role with basic permissions'),
    (uuid_generate_v4(), 'ROLE_ADMIN', 'Administrator role with full access'),
    (uuid_generate_v4(), 'ROLE_MODERATOR', 'Moderator role with limited admin access');

-- Insert default permissions
INSERT INTO permissions (id, name, resource, action, description) VALUES
    -- User permissions
    (uuid_generate_v4(), 'USER_READ_SELF', 'USER', 'READ_SELF', 'Read own user profile'),
    (uuid_generate_v4(), 'USER_UPDATE_SELF', 'USER', 'UPDATE_SELF', 'Update own user profile'),
    (uuid_generate_v4(), 'USER_DELETE_SELF', 'USER', 'DELETE_SELF', 'Delete own account'),
    
    -- Admin user management permissions
    (uuid_generate_v4(), 'USER_READ_ALL', 'USER', 'READ_ALL', 'Read all user profiles'),
    (uuid_generate_v4(), 'USER_UPDATE_ALL', 'USER', 'UPDATE_ALL', 'Update any user profile'),
    (uuid_generate_v4(), 'USER_DELETE_ALL', 'USER', 'DELETE_ALL', 'Delete any user account'),
    (uuid_generate_v4(), 'USER_LOCK', 'USER', 'LOCK', 'Lock user accounts'),
    (uuid_generate_v4(), 'USER_UNLOCK', 'USER', 'UNLOCK', 'Unlock user accounts'),
    
    -- Role management permissions
    (uuid_generate_v4(), 'ROLE_READ', 'ROLE', 'READ', 'Read roles'),
    (uuid_generate_v4(), 'ROLE_CREATE', 'ROLE', 'CREATE', 'Create new roles'),
    (uuid_generate_v4(), 'ROLE_UPDATE', 'ROLE', 'UPDATE', 'Update roles'),
    (uuid_generate_v4(), 'ROLE_DELETE', 'ROLE', 'DELETE', 'Delete roles'),
    (uuid_generate_v4(), 'ROLE_ASSIGN', 'ROLE', 'ASSIGN', 'Assign roles to users'),
    
    -- Audit log permissions
    (uuid_generate_v4(), 'AUDIT_READ', 'AUDIT', 'READ', 'Read audit logs'),
    
    -- IP whitelist permissions
    (uuid_generate_v4(), 'IP_WHITELIST_READ', 'IP_WHITELIST', 'READ', 'Read IP whitelist'),
    (uuid_generate_v4(), 'IP_WHITELIST_MANAGE', 'IP_WHITELIST', 'MANAGE', 'Manage IP whitelist');

-- Assign permissions to roles
-- User role permissions
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r, permissions p
WHERE r.name = 'ROLE_USER'
AND p.name IN ('USER_READ_SELF', 'USER_UPDATE_SELF', 'USER_DELETE_SELF');

-- Admin role permissions (all permissions)
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r, permissions p
WHERE r.name = 'ROLE_ADMIN';

-- Moderator role permissions
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r, permissions p
WHERE r.name = 'ROLE_MODERATOR'
AND p.name IN (
    'USER_READ_SELF', 'USER_UPDATE_SELF',
    'USER_READ_ALL', 'USER_LOCK', 'USER_UNLOCK',
    'AUDIT_READ'
);
