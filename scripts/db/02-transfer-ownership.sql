-- InternConnect: non-destructive ownership repair.
-- Transfers ownership of every table, sequence and view in schema "public" to the application role,
-- so Flyway migrations that ALTER those objects stop failing with "must be owner of table ...".
--
-- It does NOT drop, truncate or rewrite anything. Data is untouched.
--
-- Usage (run as the CURRENT OWNER of the objects, e.g. neondb_owner on Neon, or a superuser):
--   psql "$OWNER_DATABASE_URL" -v app_role=internconnect -f scripts/db/02-transfer-ownership.sql
--
-- PostgreSQL 16+ note: a non-superuser may only run ALTER ... OWNER TO <role> if it is a member of
-- <role> with the ability to SET ROLE to it. If this script reports "must be able to SET ROLE",
-- first run (as an admin):  GRANT <app_role> TO <current_owner>;
-- On Neon, objects created from the console belong to neondb_owner; simplest fix is to point
-- DB_USERNAME at neondb_owner, or run this script as neondb_owner with app_role set to your app role.

\set ON_ERROR_STOP on
\if :{?app_role}
\else
  \echo 'ERROR: pass -v app_role=<application role>'
  \quit
\endif

BEGIN;

-- psql does not interpolate :variables inside dollar-quoted blocks, so pass the role via a setting.
SELECT set_config('internconnect.app_role', :'app_role', true);

DO $$
DECLARE
    target_role text := current_setting('internconnect.app_role');
    obj record;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = target_role) THEN
        RAISE EXCEPTION 'Role % does not exist', target_role;
    END IF;

    FOR obj IN
        SELECT c.relname, c.relkind
        FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
        WHERE n.nspname = 'public'
          AND c.relkind IN ('r', 'p', 'S', 'v', 'm')
          AND pg_get_userbyid(c.relowner) <> target_role
          -- Sequences owned by a table column move with the table automatically.
          AND NOT (c.relkind = 'S' AND EXISTS (
                SELECT 1 FROM pg_depend d WHERE d.objid = c.oid AND d.deptype IN ('a', 'i')))
    LOOP
        EXECUTE format(
            CASE obj.relkind
                WHEN 'S' THEN 'ALTER SEQUENCE public.%I OWNER TO %I'
                WHEN 'v' THEN 'ALTER VIEW public.%I OWNER TO %I'
                WHEN 'm' THEN 'ALTER MATERIALIZED VIEW public.%I OWNER TO %I'
                ELSE 'ALTER TABLE public.%I OWNER TO %I'
            END, obj.relname, target_role);
        RAISE NOTICE 'Transferred % to %', obj.relname, target_role;
    END LOOP;
END $$;

COMMIT;

-- After a successful transfer, if Flyway recorded a FAILED migration, clear only that failed row:
--   mvn -f backend/pom.xml flyway:repair   (or)   DELETE FROM flyway_schema_history WHERE success = false;
-- then restart the app so Flyway re-applies the migration. V4+ migrations use IF NOT EXISTS and are safe to re-run.
