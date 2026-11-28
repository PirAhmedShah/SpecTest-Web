-- Fix demo account BCrypt(10) password hashes (Phase 1 V2 hashes did not match documented passwords)
-- Credentials:
--   admin@spectest.local / AdminPass123!
--   demo@spectest.local  / DemoUser123!

UPDATE app_user
SET password_hash = '$2b$10$ZMACxzLhncZy2Ke30d4.2.VZt4KikQhsPA.FXWfovGU0Pa07982b.'
WHERE email = 'admin@spectest.local';

UPDATE app_user
SET password_hash = '$2b$10$J5uN0aHWFMknZO0q3PfNUuV.bdbhvsA1ES9Cmg1wH4BqvkLDfAbny'
WHERE email = 'demo@spectest.local';
