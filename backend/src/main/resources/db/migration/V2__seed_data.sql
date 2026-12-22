-- InternConnect Reference & Clearly-Labelled Development Seed Data (V2)

-- Subscription Plans (authoritative pricing & monthly quotas)
INSERT INTO subscription_plans (code, name, price_inr, monthly_limit, description, active) VALUES
('FREE',   'Free',   0,    1,  'Get started with 1 internship application per month.', TRUE),
('BRONZE', 'Bronze', 100,  3,  'Apply to up to 3 internships per month.', TRUE),
('SILVER', 'Silver', 300,  5,  'Apply to up to 5 internships per month.', TRUE),
('GOLD',   'Gold',   1000, -1, 'Unlimited internship applications every month.', TRUE);

-- Configurable Public Space Rules (matches agreed configurable defaults)
INSERT INTO app_settings (setting_key, setting_value, description) VALUES
('public_space.tier0.max_connections', '0',  'Upper bound for tier 0 connection count'),
('public_space.tier0.daily_limit',     '0',  'Daily post limit for tier 0 (0 connections)'),
('public_space.tier1.max_connections', '2',  'Upper bound for tier 1 connection count (1-2)'),
('public_space.tier1.daily_limit',     '1',  'Daily post limit for tier 1'),
('public_space.tier2.max_connections', '10', 'Upper bound for tier 2 connection count (3-10)'),
('public_space.tier2.daily_limit',     '2',  'Daily post limit for tier 2'),
('public_space.tier3.daily_limit',     '-1', 'Daily post limit above tier 2 (-1 = unlimited)'),
('public_space.default_visibility',    'PUBLIC', 'Default visibility for new Public Space posts');

-- Demo Companies (development seed only; clearly labelled)
INSERT INTO companies (name, industry, website, headquarters, description, verified) VALUES
('Northstar Labs (Demo)',     'Software Engineering', 'https://example.org/northstar', 'Bengaluru', 'Demo engineering team building web and cloud learning tools.', TRUE),
('CivicMetrics (Demo)',       'Data & Analytics',     'https://example.org/civic',     'Mumbai',    'Demo analytics startup focusing on public transit and energy insights.', TRUE),
('CraftGrid Studio (Demo)',   'Design & Product',     'https://example.org/craftgrid', 'Pune',      'Demo product design collective mentoring student designers.', TRUE);
