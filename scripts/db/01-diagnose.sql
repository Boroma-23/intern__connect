-- InternConnect database diagnostics. READ-ONLY: this script never modifies data or schema.
-- Run with the same role the application uses:
--   psql "$DATABASE_URL" -f scripts/db/01-diagnose.sql

\echo '== Connection =='
SELECT current_user AS connected_as, session_user, current_database(), version();

\echo '== Is the app role a superuser / can it create in public? =='
SELECT rolname, rolsuper, rolcreaterole, rolcreatedb FROM pg_roles WHERE rolname = current_user;
SELECT has_schema_privilege(current_user, 'public', 'CREATE') AS can_create_in_public,
       has_schema_privilege(current_user, 'public', 'USAGE')  AS can_use_public;

\echo '== Tables/sequences/views in public NOT owned by the current role (ALTER TABLE on these will fail) =='
SELECT c.relkind, c.relname, pg_get_userbyid(c.relowner) AS owner
FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
WHERE n.nspname = 'public' AND c.relkind IN ('r', 'p', 'S', 'v', 'm')
  AND pg_get_userbyid(c.relowner) <> current_user
ORDER BY c.relkind, c.relname;

\echo '== Is the current role a member of each foreign owner? (PostgreSQL 16+ requires this for ALTER ... OWNER) =='
SELECT DISTINCT pg_get_userbyid(c.relowner) AS owner,
       pg_has_role(current_user, c.relowner, 'MEMBER') AS current_user_is_member
FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
WHERE n.nspname = 'public' AND pg_get_userbyid(c.relowner) <> current_user;

\echo '== Flyway history (failed rows have success = false and block further migrations) =='
SELECT installed_rank, version, description, type, success, installed_on, installed_by
FROM flyway_schema_history ORDER BY installed_rank;

\echo '== Row counts of key tables (sanity check that data is intact) =='
SELECT 'users' AS t, count(*) FROM users
UNION ALL SELECT 'payments', count(*) FROM payments
UNION ALL SELECT 'subscriptions', count(*) FROM subscriptions
UNION ALL SELECT 'applications', count(*) FROM applications;

\echo '== Duplicate active subscriptions per user (should be 0 rows) =='
SELECT user_id, count(*) FROM subscriptions WHERE status = 'ACTIVE' GROUP BY user_id HAVING count(*) > 1;
