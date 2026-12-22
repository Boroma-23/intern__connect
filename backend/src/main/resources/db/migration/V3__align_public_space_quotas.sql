-- Align Public Space daily post limits with the agreed connection tiers:
-- 0 connections: 0; 1: 1; 2-5: 2; 6-10: 5; >10: unlimited.
UPDATE app_settings SET setting_value = '1' WHERE setting_key = 'public_space.tier1.max_connections';
UPDATE app_settings SET setting_value = '1' WHERE setting_key = 'public_space.tier1.daily_limit';
UPDATE app_settings SET setting_value = '5' WHERE setting_key = 'public_space.tier2.max_connections';
UPDATE app_settings SET setting_value = '2' WHERE setting_key = 'public_space.tier2.daily_limit';
UPDATE app_settings SET setting_value = '10' WHERE setting_key = 'public_space.tier3.max_connections';
UPDATE app_settings SET setting_value = '5' WHERE setting_key = 'public_space.tier3.daily_limit';
INSERT INTO app_settings (setting_key, setting_value, description)
VALUES ('public_space.tier4.daily_limit', '-1', 'Daily post limit above 10 connections (-1 = unlimited)')
ON CONFLICT (setting_key) DO UPDATE SET setting_value = EXCLUDED.setting_value;
