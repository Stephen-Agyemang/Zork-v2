#!/usr/bin/env bash
# Smoke-tests a running Zork v2 server over HTTP: the frontend, a game session
# (start, command, state) and the leaderboard database read.
# Usage: smoke-test.sh [base-url]   (default http://localhost:8080)
set -euo pipefail

BASE="${1:-http://localhost:8080}"

fail() { echo "SMOKE TEST FAILED: $*" >&2; exit 1; }

echo "Waiting for $BASE to come up..."
for attempt in {1..30}; do
  if curl --fail --silent "$BASE/" > /dev/null; then break; fi
  [ "$attempt" -eq 30 ] && fail "server did not become ready within 60 seconds"
  sleep 2
done

curl --fail --silent "$BASE/" | grep -q '<div id="root">' \
  || fail "/ did not serve the frontend's index.html"

SESSION=$(curl --fail --silent -X POST "$BASE/game/start" \
  -H 'Content-Type: application/json' -d '{"callsign":"SMOKE_TEST"}' | jq -r '.sessionId')
[ -n "$SESSION" ] && [ "$SESSION" != "null" ] || fail "/game/start returned no sessionId"

curl --fail --silent -X POST "$BASE/game/command" \
  -H "X-Session-ID: $SESSION" -H 'Content-Type: text/plain' -d 'go south' > /dev/null \
  || fail "/game/command failed"

STATE=$(curl --fail --silent "$BASE/game/state" -H "X-Session-ID: $SESSION") \
  || fail "/game/state failed"
[ "$(echo "$STATE" | jq -r '.playerName')" = "SMOKE_TEST" ] || fail "/game/state has the wrong playerName"
[ "$(echo "$STATE" | jq -r '.moveCount')" -ge 1 ] || fail "/game/state did not record the move"

curl --fail --silent "$BASE/leaderboard/top" | jq -e 'type == "array"' > /dev/null \
  || fail "/leaderboard/top did not return a JSON array (database read)"

echo "Smoke test passed."
