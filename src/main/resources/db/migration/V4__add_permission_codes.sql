-- Permission codes for modules that had none (accounts, groups, chats, sidebar links), checked by @Auth(permissions = ...).

INSERT INTO permissions (name, code, category, created_at, updated_at) VALUES
('View Accounts', 'PERM_VIEW_ACCOUNTS', 'Account Management', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('Create Accounts', 'PERM_CREATE_ACCOUNTS', 'Account Management', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('Edit Accounts', 'PERM_EDIT_ACCOUNTS', 'Account Management', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('Delete Accounts', 'PERM_DELETE_ACCOUNTS', 'Account Management', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('View Groups', 'PERM_VIEW_GROUPS', 'Group Management', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('Create Groups', 'PERM_CREATE_GROUPS', 'Group Management', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('Edit Groups', 'PERM_EDIT_GROUPS', 'Group Management', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('Delete Groups', 'PERM_DELETE_GROUPS', 'Group Management', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('View Chats', 'PERM_VIEW_CHATS', 'Chat Management', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('Create Chats', 'PERM_CREATE_CHATS', 'Chat Management', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('Edit Chats', 'PERM_EDIT_CHATS', 'Chat Management', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('Delete Chats', 'PERM_DELETE_CHATS', 'Chat Management', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('Create Sidebar Links', 'PERM_CREATE_SIDEBAR_LINKS', 'System Settings', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('Edit Sidebar Links', 'PERM_EDIT_SIDEBAR_LINKS', 'System Settings', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('Delete Sidebar Links', 'PERM_DELETE_SIDEBAR_LINKS', 'System Settings', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (code) DO NOTHING;

-- Super Admin gets every permission (no-op on an empty database; sql.txt grants them there)
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
WHERE r.name = 'Super Admin'
ON CONFLICT DO NOTHING;

-- The admin app hides sidebar links whose permission the account lacks; null = always shown
ALTER TABLE setting_sidebar_links ADD COLUMN permission_code character varying(100);

UPDATE setting_sidebar_links SET permission_code = CASE path
    WHEN '/roles' THEN 'PERM_VIEW_ROLES'
    WHEN '/accounts' THEN 'PERM_VIEW_ACCOUNTS'
    WHEN '/users' THEN 'PERM_VIEW_USERS'
    WHEN '/group-topics' THEN 'PERM_VIEW_GROUPS'
    WHEN '/groups' THEN 'PERM_VIEW_GROUPS'
    WHEN '/group-articles' THEN 'PERM_VIEW_GROUPS'
    WHEN '/group-tasks' THEN 'PERM_VIEW_GROUPS'
    WHEN '/group-task-submissions' THEN 'PERM_VIEW_GROUPS'
    WHEN '/user-articles' THEN 'PERM_VIEW_POSTS'
    WHEN '/chat-rooms' THEN 'PERM_VIEW_CHATS'
    WHEN '/chat-messages' THEN 'PERM_VIEW_CHATS'
    WHEN '/settings' THEN 'PERM_VIEW_SETTINGS'
END;
