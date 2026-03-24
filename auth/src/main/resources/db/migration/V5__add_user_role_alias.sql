-- V5__add_user_role_alias.sql
-- Add USER role that the application expects

-- Insert USER role if it doesn't exist
INSERT INTO roles (id, name, description)
SELECT uuid_generate_v4(), 'USER', 'Standard user role with basic permissions'
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE name = 'USER');

-- Insert ADMIN role if it doesn't exist
INSERT INTO roles (id, name, description)
SELECT uuid_generate_v4(), 'ADMIN', 'Administrator role with full access'
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE name = 'ADMIN');

-- Assign basic permissions to USER role
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r, permissions p
WHERE r.name = 'USER'
AND p.name IN ('USER_READ_SELF', 'USER_UPDATE_SELF', 'USER_DELETE_SELF')
AND NOT EXISTS (
    SELECT 1 FROM role_permissions rp 
    WHERE rp.role_id = r.id AND rp.permission_id = p.id
);

-- Assign all permissions to ADMIN role
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r, permissions p
WHERE r.name = 'ADMIN'
AND NOT EXISTS (
    SELECT 1 FROM role_permissions rp 
    WHERE rp.role_id = r.id AND rp.permission_id = p.id
);
