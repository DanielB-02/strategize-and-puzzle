#!/usr/bin/env bash
# Runs the app locally: Postgres in Docker, the frontend built into the server, the server on localhost:8080.
# One origin, as in production (docs/brief.md, Stack). Also sets core.hooksPath, so the pre-commit hook is active.
#
#   scripts/dev.sh                 start everything; Ctrl-C stops the server and Postgres
#   scripts/dev.sh --background    start everything, wait until the server is live, return
#   scripts/dev.sh --stop          stop what --background started
#
# Postgres data lives only as long as its container. The server's log and PID are in backend/server/target/dev/.
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"

CONTAINER=sap-postgres
IMAGE=postgres:18-alpine            # same major version as the Testcontainers tests and Neon's default
PORT=8080
RUN_DIR=backend/server/target/dev
LIVENESS="http://localhost:$PORT/actuator/health/liveness"
export DATABASE_URL="jdbc:postgresql://localhost:5432/sap?user=sap&password=dev"

stop() {
  if [[ -f "$RUN_DIR/server.pid" ]]; then
    kill "$(cat "$RUN_DIR/server.pid")" 2>/dev/null || true
    rm -f "$RUN_DIR/server.pid"
  fi
  docker stop "$CONTAINER" >/dev/null 2>&1 || true
}

if [[ "${1:-}" == --stop ]]; then
  stop
  echo "dev: stopped"
  exit 0
fi

git config core.hooksPath .githooks

echo "dev: Postgres ($IMAGE) on localhost:5432"
if [[ -z "$(docker ps -q --filter "name=^$CONTAINER$")" ]]; then
  docker run -d --rm --name "$CONTAINER" -p 127.0.0.1:5432:5432 \
    -e POSTGRES_DB=sap -e POSTGRES_USER=sap -e POSTGRES_PASSWORD=dev "$IMAGE" >/dev/null
fi
for _ in $(seq 1 30); do
  docker exec "$CONTAINER" pg_isready -U sap -d sap >/dev/null 2>&1 && break
  sleep 1
done
docker exec "$CONTAINER" pg_isready -U sap -d sap >/dev/null || { echo "dev: Postgres did not start" >&2; exit 1; }

echo "dev: building the frontend and the server"
npm --prefix frontend run -s build
./mvnw -B -q package -DskipTests
jar=$(ls backend/server/target/server-*.jar | grep -v '\.original$' | head -n 1)

mkdir -p "$RUN_DIR"
echo "dev: server on http://localhost:$PORT (log: $RUN_DIR/server.log)"
java -jar "$jar" --server.port="$PORT" >"$RUN_DIR/server.log" 2>&1 &
echo $! >"$RUN_DIR/server.pid"

for _ in $(seq 1 90); do
  curl -fsS "$LIVENESS" >/dev/null 2>&1 && break
  kill -0 "$(cat "$RUN_DIR/server.pid")" 2>/dev/null || { echo "dev: the server stopped; see $RUN_DIR/server.log" >&2; stop; exit 1; }
  sleep 1
done
curl -fsS "$LIVENESS" >/dev/null || { echo "dev: the server is not live after 90 s" >&2; stop; exit 1; }
echo "dev: live at http://localhost:$PORT"

if [[ "${1:-}" == --background ]]; then
  exit 0
fi
trap stop EXIT INT TERM
tail -f "$RUN_DIR/server.log"
