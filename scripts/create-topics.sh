#!/usr/bin/env bash
# Create Kafka topics (idempotent — auto-create is on in dev, but this is explicit).
set -euo pipefail

CONTAINER="$(docker compose ps -q kafka 2>/dev/null || true)"

if [[ -z "$CONTAINER" ]]; then
  echo "Kafka container not running. Start docker compose first." >&2
  exit 1
fi

EXEC="docker exec $CONTAINER /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092"

for topic in user-events order-events payment-events inventory-events notification-dlq; do
  $EXEC --create --if-not-exists --topic "$topic" --partitions 3 --replication-factor 1
done

echo "Topics ready:"
$EXEC --list
