#!/usr/bin/env bash
set -euo pipefail

test_dir="$(cd "$(dirname "$0")" && pwd)"
app_url="${APP_URL:-http://localhost:8085}"
grafana_url="${GRAFANA_URL:-http://localhost:3002}"
starting_spins=20
run_id="$(date +%Y%m%d-%H%M%S)"
report_dir="$test_dir/reports"
work_dir="$(mktemp -d)"
trap 'rm -rf "$work_dir"' EXIT
steps_file="$work_dir/steps.jsonl"
response_file="$work_dir/response"
touch "$steps_file"

green=$'\033[32m' red=$'\033[31m' grey=$'\033[90m' bold=$'\033[1m' reset=$'\033[0m'
failures=0

call_api() {
  local method="$1" path="$2" body="${3:-}" trace="${4:-}"
  local arguments=(-s -o "$response_file" -w '%{http_code} %{time_total}' -X "$method" --connect-timeout 2 --max-time 10)
  if [[ -n "$trace" ]]; then
    arguments+=(-H "traceparent: 00-$trace-$(openssl rand -hex 8)-01")
  fi
  if [[ -n "$body" ]]; then
    arguments+=(-H 'Content-Type: application/json' -d "$body")
  fi
  : > "$response_file"
  local result
  result="$(curl "${arguments[@]}" "$app_url$path")" || true
  status="${result%% *}"
  duration="${result##* }"
  response="$(cat "$response_file")"
}

build_trace_url() {
  local panes
  panes="$(jq -cn --arg trace "$1" '{trace: {datasource: "tempo", queries: [{refId: "A", datasource: {type: "tempo", uid: "tempo"}, queryType: "traceql", query: $trace}], range: {from: "now-6h", to: "now"}}}')"
  echo "$grafana_url/explore?schemaVersion=1&orgId=1&panes=$(jq -rn --arg panes "$panes" '$panes | @uri')"
}

start_case() {
  case_name="$1"
  case_trace="$(openssl rand -hex 16)"
  case_trace_url="$(build_trace_url "$case_trace")"
  case_failed=""
  step=0
  printf '\n%s%s%s\n' "$bold" "$case_name" "$reset"
}

record_step() {
  local outcome="$1" name="$2" method="$3" path="$4" body="$5" expected_status="$6" expected_body="$7"
  jq -cn --arg case "$case_name" --arg trace_url "$case_trace_url" --argjson step "$step" --arg case_id "$case_trace" \
    --arg outcome "$outcome" --arg name "$name" --arg method "$method" --arg path "$path" --arg request "$body" \
    --arg expected_status "$expected_status" --arg expected_body "$expected_body" \
    --arg status "$status" --arg duration "$duration" --arg response "$response" \
    '$ARGS.named' >> "$steps_file"
}

check() {
  local name="$1" expected_status="$2" expected_body="$3" method="$4" path="$5" body="${6:-}"
  step=$((step + 1))
  status="" duration="" response=""
  if [[ -n "$case_failed" ]]; then
    record_step skipped "$name" "$method" "$path" "$body" "$expected_status" "$expected_body"
    printf '  %sSKIP %d. %s: %s %s%s\n' "$grey" "$step" "$name" "$method" "$path" "$reset"
    return
  fi
  call_api "$method" "$path" "$body" "$case_trace"
  if [[ "$status" == "$expected_status" ]] && jq -e "$expected_body" <<< "$response" > /dev/null 2>&1; then
    record_step passed "$name" "$method" "$path" "$body" "$expected_status" "$expected_body"
    printf '  %sPASS%s %d. %s: %s %s -> %s\n' "$green" "$reset" "$step" "$name" "$method" "$path" "$status"
    return
  fi
  case_failed=yes
  failures=$((failures + 1))
  record_step failed "$name" "$method" "$path" "$body" "$expected_status" "$expected_body"
  printf '  %sFAIL %d. %s: %s %s -> %s, expected %s and %s%s\n' \
    "$red" "$step" "$name" "$method" "$path" "$status" "$expected_status" "$expected_body" "$reset"
  printf '       %s%s%s\n' "$red" "$response" "$reset"
}

find_fresh_player() {
  local excluded="${1:-}"
  if [[ -n "$case_failed" ]]; then
    player=unknown
    return
  fi
  for _ in {1..50}; do
    player="player-$((RANDOM % 30000 + 1))"
    call_api GET "/players/$player"
    [[ "$status" == 000 ]] && break
    if [[ "$player" != "$excluded" && "$(jq -r '.balance' <<< "$response" 2> /dev/null)" == "$starting_spins" ]]; then
      return
    fi
  done
  step=$((step + 1))
  case_failed=yes
  failures=$((failures + 1))
  record_step failed "find a player with all spins left" GET "/players/$player" "" 200 ".balance == $starting_spins"
  printf '  %sFAIL %d. find a player with all spins left: GET %s -> %s%s\n' "$red" "$step" "/players/$player" "$status" "$reset"
}

new_spin_request() {
  request="{\"requestId\":\"$(uuidgen)\"}"
}

start_case "A player spins and sees it in the history"
find_fresh_player
new_spin_request
check "player has all spins" 200 ".balance == $starting_spins" GET "/players/$player"
check "player spins" 200 ".balance == $((starting_spins - 1))" POST "/players/$player/spins" "$request"
spin_id="$(jq -r '.spinId // 0' <<< "$response" 2> /dev/null)"
check "spin is in the history" 200 ".balance == $((starting_spins - 1)) and .spins[0].spinId == ${spin_id:-0}" GET "/players/$player"

start_case "Repeating a request does not spin twice"
find_fresh_player
new_spin_request
check "player spins" 200 ".balance == $((starting_spins - 1))" POST "/players/$player/spins" "$request"
spin_id="$(jq -r '.spinId // 0' <<< "$response" 2> /dev/null)"
check "same request returns the same spin" 200 ".spinId == ${spin_id:-0} and .balance == $((starting_spins - 1))" POST "/players/$player/spins" "$request"
check "only one spin is stored" 200 ".balance == $((starting_spins - 1)) and (.spins | length) == 1" GET "/players/$player"

start_case "A request ID cannot be used by another player"
find_fresh_player
owner="$player"
find_fresh_player "$owner"
other="$player"
new_spin_request
check "first player spins" 200 ".balance == $((starting_spins - 1))" POST "/players/$owner/spins" "$request"
check "second player reuses the request ID" 409 '.code == "REQUEST_ID_CONFLICT"' POST "/players/$other/spins" "$request"
check "second player keeps all spins" 200 ".balance == $starting_spins" GET "/players/$other"

start_case "Unknown players and invalid requests are rejected"
find_fresh_player
check "unknown player" 404 '.code == "PLAYER_NOT_FOUND"' GET "/players/player-0"
check "spin without a request ID" 400 '.status == 400' POST "/players/$player/spins" '{}'

start_case "A player with no spins left is rejected"
find_fresh_player
for ((spins_left = starting_spins; spins_left > 0; spins_left--)); do
  new_spin_request
  check "spin with $spins_left left" 200 ".balance == $((spins_left - 1))" POST "/players/$player/spins" "$request"
done
new_spin_request
check "spin with none left" 409 '.code == "NO_SPINS_LEFT"' POST "/players/$player/spins" "$request"

mkdir -p "$report_dir"
report="$report_dir/$run_id.html"
jq -rs --arg run_id "$run_id" --arg app_url "$app_url" --arg triggered_by "${TRIGGERED_BY:-$(whoami)}" \
  -f "$test_dir/report.jq" "$steps_file" > "$report"
cp "$report" "$report_dir/latest.html"

echo
if ((failures > 0)); then
  printf '%s%d test case(s) failed%s\n' "$red" "$failures" "$reset"
else
  printf '%sAll test cases passed%s\n' "$green" "$reset"
fi
echo "Report: file://$report"
((failures == 0))
