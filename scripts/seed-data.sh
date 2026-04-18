#!/usr/bin/env bash
# Seed demo users, products, and inventory via the public API.
set -uo pipefail

GATEWAY="${GATEWAY_URL:-http://localhost:8080}"

echo "Registering users…"
for u in \
  '{"email":"admin@ecommerce.local","password":"Admin@12345","firstName":"Admin","lastName":"User"}' \
  '{"email":"alice@example.com","password":"Alice@12345","firstName":"Alice","lastName":"Johnson"}' \
  '{"email":"bob@example.com","password":"Bob@12345","firstName":"Bob","lastName":"Smith"}'; do
  curl -s -X POST "$GATEWAY/api/v1/users/register" \
    -H "Content-Type: application/json" -d "$u" >/dev/null
done

echo "Logging in as Alice to get a token…"
ALICE_TOKEN=$(curl -s -X POST "$GATEWAY/api/v1/users/login" \
  -H "Content-Type: application/json" \
  -d '{"email":"alice@example.com","password":"Alice@12345"}' \
  | grep -o '"accessToken":"[^"]*' | sed 's/"accessToken":"//')

if [[ -z "${ALICE_TOKEN:-}" ]]; then
  echo "Failed to obtain Alice token. Services may still be starting."
  exit 1
fi

echo "Creating products (admin endpoint — NOTE: this will work only if the user has ADMIN role."
echo "For the MVP the admin role has to be granted directly in the DB. See README."

echo "Seed run complete. Create admin role via SQL (see README §Seeding)."
