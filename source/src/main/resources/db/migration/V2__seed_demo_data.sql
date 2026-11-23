-- Seed demo accounts and shared demo workspace
-- Demo credentials (BCrypt strength 10):
--   admin@spectest.local / AdminPass123!
--   demo@spectest.local  / DemoUser123!

INSERT INTO app_user (email, display_name, password_hash, role, active)
VALUES
    ('admin@spectest.local', 'SpecTest Admin', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'ADMIN', TRUE),
    ('demo@spectest.local',  'Demo Developer', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'USER',  TRUE);

INSERT INTO workspace (owner_id, name, root_path, source_hash, state, shared_demo)
SELECT user_id,
       'Shared Demo Calculator Project',
       './data/workspaces/demo-calculator',
       'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855',
       'PARSED',
       TRUE
FROM app_user
WHERE email = 'admin@spectest.local';

INSERT INTO requirement (workspace_id, external_key, title, statement, target_class, target_method)
SELECT workspace_id,
       'REQ-001',
       'Non-negative discount calculation',
       'calculateDiscount(int price, int percent) must return a value between 0 and price for valid inputs.',
       'com.demo.Calculator',
       'calculateDiscount(int, int)'
FROM workspace
WHERE shared_demo = TRUE;
