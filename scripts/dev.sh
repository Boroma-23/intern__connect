#!/usr/bin/env bash
# One-command local dev: PostgreSQL (if a local server binary is available) + Spring Boot API + frontend proxy.
# Frontend + API are served together on http://localhost:${PORT:-3000}.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
STATE_DIR="${INTERNCONNECT_STATE_DIR:-$HOME/.internconnect-dev}"
mkdir -p "$STATE_DIR"

if [[ -f "$ROOT/.env" ]]; then
  set -a; source "$ROOT/.env"; set +a
fi

export DB_HOST="${DB_HOST:-localhost}" DB_PORT="${DB_PORT:-5432}" DB_NAME="${DB_NAME:-internconnect}"
export DB_USERNAME="${DB_USERNAME:-internconnect}" DB_PASSWORD="${DB_PASSWORD:-internconnect_dev}"
export MOBILE_WINDOW_ENFORCED="${MOBILE_WINDOW_ENFORCED:-false}"
export UPLOAD_DIR="${UPLOAD_DIR:-$STATE_DIR/uploads}"

if [[ -z "${JWT_SECRET:-}" ]]; then
  [[ -f "$STATE_DIR/jwt_secret" ]] || python3 -c "import secrets;print(secrets.token_urlsafe(48))" > "$STATE_DIR/jwt_secret"
  export JWT_SECRET="$(cat "$STATE_DIR/jwt_secret")"
fi

# Start a throwaway local PostgreSQL cluster when nothing is listening and the server binaries exist.
if ! (exec 3<>"/dev/tcp/$DB_HOST/$DB_PORT") 2>/dev/null; then
  if command -v pg_ctl >/dev/null && [[ "$DB_HOST" == "localhost" || "$DB_HOST" == "127.0.0.1" ]]; then
    PGDATA="$STATE_DIR/pgdata"
    if [[ ! -f "$PGDATA/PG_VERSION" ]]; then
      initdb -D "$PGDATA" -U postgres --auth=trust >/dev/null
    fi
    pg_ctl -D "$PGDATA" -l "$STATE_DIR/postgres.log" -o "-k /tmp -p $DB_PORT -c listen_addresses=localhost" -w start
    psql -h /tmp -p "$DB_PORT" -U postgres -tAc "SELECT 1 FROM pg_roles WHERE rolname='$DB_USERNAME'" | grep -q 1 \
      || psql -h /tmp -p "$DB_PORT" -U postgres -c "CREATE USER $DB_USERNAME WITH PASSWORD '$DB_PASSWORD';"
    psql -h /tmp -p "$DB_PORT" -U postgres -tAc "SELECT 1 FROM pg_database WHERE datname='$DB_NAME'" | grep -q 1 \
      || psql -h /tmp -p "$DB_PORT" -U postgres -c "CREATE DATABASE $DB_NAME OWNER $DB_USERNAME;"
  else
    echo "PostgreSQL is not reachable at $DB_HOST:$DB_PORT. Run 'docker compose up -d' or set DB_* in .env." >&2
    exit 1
  fi
fi

cd "$ROOT/backend"
mvn -B -q package -DskipTests
java -jar target/internconnect-backend-1.0.0.jar &
API_PID=$!
trap 'kill $API_PID 2>/dev/null || true' EXIT INT TERM

cd "$ROOT"
node frontend/dev-server.mjs
