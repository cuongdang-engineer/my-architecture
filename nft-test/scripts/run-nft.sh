#!/usr/bin/env bash
set -euo pipefail

nft_dir="$(cd "$(dirname "$0")/.." && pwd)"
profile="${1:-load}"
app_port="${APP_PORT:-8085}"
grafana_url="${GRAFANA_URL:-http://localhost:3002}"
triggered_by="${TRIGGERED_BY:-$(whoami)}"

case "$profile" in
  smoke | load | stress | spike) ;;
  *)
    echo "Unknown profile $profile, use smoke, load, stress or spike" >&2
    exit 2
    ;;
esac

if ! curl -sf "http://localhost:$app_port/actuator/health" > /dev/null; then
  echo "The app is not running on port $app_port, start it with observability/scripts/run-app.sh" >&2
  exit 2
fi

test_id="$(date +%Y%m%d-%H%M%S)-$profile"
started_at="$(($(date +%s) - 10))000"
dashboard="$grafana_url/d/nft-results?var-testid=$test_id"

echo "Test $test_id triggered by $triggered_by"
echo "Live dashboard: $dashboard&from=$started_at&to=now&refresh=5s"

status=0
docker run --rm \
  --network observability_default \
  --add-host host.docker.internal:host-gateway \
  --volume "$nft_dir/k6:/scripts:ro" \
  --env APP_URL="http://host.docker.internal:$app_port" \
  --env PROFILE="$profile" \
  --env K6_PROMETHEUS_RW_SERVER_URL=http://mimir:9009/api/v1/push \
  --env K6_PROMETHEUS_RW_TREND_AS_NATIVE_HISTOGRAM=true \
  --env K6_PROMETHEUS_RW_PUSH_INTERVAL=5s \
  grafana/k6:2.4.0 run --quiet \
  --out experimental-prometheus-rw \
  --tag testid="$test_id" \
  --tag profile="$profile" \
  --tag triggered_by="$triggered_by" \
  /scripts/spin-load.js || status=$?

echo "Test $test_id finished with exit code $status"
echo "Dashboard: $dashboard&from=$started_at&to=$(($(date +%s) + 15))000"
exit "$status"
