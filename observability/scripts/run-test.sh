#!/usr/bin/env bash
set -euo pipefail

observability_dir="$(cd "$(dirname "$0")/.." && pwd)"
lucky_draw_dir="$observability_dir/../lucky-draw"
database_name="${LAB_DB_NAME:-luckydraw_observability}"
app_port="${APP_PORT:-8085}"
rate="${RATE:-100}"
seconds="${SECONDS_TO_RUN:-60}"

"$observability_dir/gradlew" -p "$observability_dir" -q copyOtelAgent
"$lucky_draw_dir/gradlew" -p "$lucky_draw_dir" -q :lab-tools:jar

(
  cd "$lucky_draw_dir"
  OTEL_SERVICE_NAME=lucky-draw-load-test \
  OTEL_EXPORTER_OTLP_ENDPOINT=http://localhost:4318 \
  OTEL_EXPORTER_OTLP_PROTOCOL=http/protobuf \
    java -javaagent:"$observability_dir/build/otel/opentelemetry-javaagent.jar" \
    -cp lab-tools/build/libs/lab-tools-0.0.1-SNAPSHOT.jar \
    com.example.luckydraw.lab.LoadTestApplication \
    url="http://localhost:$app_port" rate="$rate" seconds="$seconds" answered=build/observability-answered.txt
)

docker compose -f "$lucky_draw_dir/compose.yaml" exec -T lucky-draw-db \
  psql -U luckydraw -d "$database_name" -c "SELECT count(*) AS stored_spins FROM spin"

"$lucky_draw_dir/gradlew" -p "$lucky_draw_dir" -q :lab-tools:verifyInvariants \
  --args="url=jdbc:postgresql://localhost:5435/$database_name answered=build/observability-answered.txt"
