#!/usr/bin/env bash
set -euo pipefail

observability_dir="$(cd "$(dirname "$0")/.." && pwd)"
lucky_draw_dir="$observability_dir/../lucky-draw"
database_name="${LAB_DB_NAME:-luckydraw_observability}"
app_port="${APP_PORT:-8085}"

docker compose -f "$lucky_draw_dir/compose.yaml" up -d --wait
until docker compose -f "$lucky_draw_dir/compose.yaml" exec -T lucky-draw-db pg_isready -U luckydraw -q; do
  sleep 1
done
docker compose -f "$lucky_draw_dir/compose.yaml" exec -T lucky-draw-db \
  psql -U luckydraw -d luckydraw -tAc "SELECT 1 FROM pg_database WHERE datname = '$database_name'" | grep -q 1 ||
  docker compose -f "$lucky_draw_dir/compose.yaml" exec -T lucky-draw-db createdb -U luckydraw "$database_name"

"$observability_dir/gradlew" -p "$observability_dir" -q copyOtelAgent
"$lucky_draw_dir/gradlew" -p "$lucky_draw_dir" -q :lucky-draw-api:bootJar

cd "$lucky_draw_dir"
export SERVER_PORT="$app_port"
export DB_URL="jdbc:postgresql://localhost:5435/$database_name"
export OTEL_SERVICE_NAME=lucky-draw
export OTEL_EXPORTER_OTLP_ENDPOINT=http://localhost:4318
export OTEL_EXPORTER_OTLP_PROTOCOL=http/protobuf
export OTEL_METRIC_EXPORT_INTERVAL=5000
export OTEL_SEMCONV_STABILITY_OPT_IN=database
export OTEL_INSTRUMENTATION_JDBC_DATASOURCE_ENABLED=true
export OTEL_INSTRUMENTATION_JDBC_EXPERIMENTAL_TRANSACTION_ENABLED=true

exec java -XX:ActiveProcessorCount=2 -XX:MaxRAM=2g -XX:MaxRAMPercentage=75 \
  -javaagent:"$observability_dir/build/otel/opentelemetry-javaagent.jar" \
  -Dlogging.level.org.springframework.web.servlet.DispatcherServlet="${REQUEST_LOG_LEVEL:-DEBUG}" \
  -jar lucky-draw-api/build/libs/lucky-draw-api-0.0.1-SNAPSHOT.jar
