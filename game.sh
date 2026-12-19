#!/bin/bash
# Minimal terminal client for a locally running server — no frontend needed.
# Usage: ./game.sh [callsign]      (override the server with BASE_URL=...)
BASE_URL="${BASE_URL:-http://localhost:8080}/game"
CALLSIGN="${1:-OPERATOR_01}"

echo "Starting game as $CALLSIGN..."
start_response=$(curl -s -X POST "$BASE_URL/start" \
  -H "Content-Type: application/json" \
  -d "{\"callsign\":\"$CALLSIGN\"}")
SESSION_ID=$(echo "$start_response" | sed -n 's/.*"sessionId":"\([^"]*\)".*/\1/p')

if [[ -z "$SESSION_ID" ]]; then
  echo "Could not start a session. Is the server running at $BASE_URL?"
  echo "$start_response"
  exit 1
fi

echo "Type commands (look, go north, inventory, status, quit). Ctrl+C to exit."
echo ""

while true; do
  read -r -p ">>> " command || break
  [[ -z "$command" ]] && continue
  response=$(curl -s -X POST "$BASE_URL/command" \
    -H "Content-Type: text/plain" \
    -H "X-Session-ID: $SESSION_ID" \
    -d "$command")
  echo ""
  echo "$response"
  echo ""
done
