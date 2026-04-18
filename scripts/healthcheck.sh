#!/usr/bin/env bash
# Verify all services report UP. Run after docker-compose up.
set -uo pipefail

services=(
  "config-server:8888"
  "eureka-server:8761"
  "api-gateway:8080"
  "user-service:8081"
  "product-service:8082"
  "order-service:8083"
  "payment-service:8084"
  "inventory-service:8085"
  "notification-service:8086"
)

failed=0
for entry in "${services[@]}"; do
  name="${entry%%:*}"
  port="${entry##*:}"
  url="http://localhost:${port}/actuator/health"
  if curl -sf --max-time 3 "$url" | grep -q '"status":"UP"'; then
    echo "✓ ${name} (${port})"
  else
    echo "✗ ${name} (${port}) — ${url}"
    failed=$((failed+1))
  fi
done

if [[ $failed -eq 0 ]]; then
  echo "All services healthy."
else
  echo "$failed service(s) unhealthy."
  exit 1
fi
