#!/usr/bin/env bash
# Checks a running server from the outside: the deploy job runs it against Cloud Run after every deploy, and you
# can run it against scripts/dev.sh.
#
#   scripts/check-live.sh https://<service>.run.app
#   scripts/check-live.sh http://localhost:8080
#
# It checks what only a real deployment shows: the liveness probe, the frontend with its security headers, a game
# created in the real database (so Flyway ran), the invite link, and a WebSocket handshake from the page's own
# origin through the proxy (review G-2 and G-18). Each run creates one game; it is removed after 7 days.
set -euo pipefail

url="${1:?usage: scripts/check-live.sh <base URL>}"
url="${url%/}"
fail() { echo "check-live: $*" >&2; exit 1; }

# The first request after a deploy also shows how long a start takes (N-05.2).
read -r status seconds < <(curl -sS -o /dev/null -m 120 -w '%{http_code} %{time_total}\n' "$url/actuator/health/liveness")
[ "$status" = 200 ] || fail "liveness answered $status"
echo "check-live: liveness 200 after ${seconds}s"

headers="$(curl -sS -m 30 -D - -o /dev/null "$url/")"
grep -qi "^content-security-policy: default-src 'self'" <<<"$headers" || fail "/ has no Content-Security-Policy"
grep -qi '^x-content-type-options: nosniff' <<<"$headers" || fail "/ has no X-Content-Type-Options"
echo "check-live: / is served with security headers"

game="$(curl -sS -m 60 -X POST -w '\n%{http_code}' "$url/api/games")"
status="${game##*$'\n'}"
[ "$status" = 201 ] || fail "POST /api/games answered $status (is the database reachable, did Flyway run?)"
id="$(sed -nE 's/.*"gameId" *: *"([0-9a-f-]{36})".*/\1/p' <<<"$game")"
[ -n "$id" ] || fail "POST /api/games returned no gameId"
echo "check-live: created game $id"

status="$(curl -sS -o /dev/null -m 30 -w '%{http_code}' "$url/join/$id")"
[ "$status" = 200 ] || fail "the invite link answered $status"
echo "check-live: the invite link opens"

# curl keeps a WebSocket open until --max-time; the status code is what counts.
nonce="$(head -c 16 /dev/urandom | base64)"
handshake() {
  curl -sS -o /dev/null --http1.1 -m 5 -w '%{http_code}' \
    -H 'Connection: Upgrade' -H 'Upgrade: websocket' -H 'Sec-WebSocket-Version: 13' \
    -H "Sec-WebSocket-Key: $nonce" -H "Origin: $1" "$url/ws/games" 2>/dev/null || true
}
status="$(handshake "$url")"
[ "$status" = 101 ] || fail "the WebSocket handshake from the app's own origin answered $status, not 101"
status="$(handshake 'https://evil.example')"
[ "$status" = 403 ] || fail "the WebSocket handshake from a foreign origin answered $status, not 403"
echo "check-live: the WebSocket accepts the app's own origin and refuses a foreign one"

echo "check-live: ok"
