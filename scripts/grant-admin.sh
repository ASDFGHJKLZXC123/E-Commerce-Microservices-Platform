#!/usr/bin/env bash
# Grant ADMIN role to a given email directly in the user_db.
# Used because the API has no public "create admin" endpoint by design.
set -euo pipefail

EMAIL="${1:-admin@ecommerce.local}"
PASSWORD="${POSTGRES_PASSWORD:-dev_password_change_me}"

docker exec -i -e PGPASSWORD="$PASSWORD" \
  "$(docker compose ps -q postgres-user)" \
  psql -U admin -d user_db <<SQL
INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id
FROM users u, roles r
WHERE u.email = '$EMAIL' AND r.name = 'ADMIN'
ON CONFLICT DO NOTHING;
SELECT u.email, array_agg(r.name) AS roles
FROM users u
LEFT JOIN user_roles ur ON u.id = ur.user_id
LEFT JOIN roles r ON ur.role_id = r.id
WHERE u.email = '$EMAIL'
GROUP BY u.email;
SQL
