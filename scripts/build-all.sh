#!/usr/bin/env bash
# Pre-build all service JARs so docker-compose can package them into images.
# Requires a local Maven install. Run from the ecommerce-platform/ root.
set -euo pipefail

cd "$(dirname "$0")/.."
mvn -B -DskipTests clean package
echo "All modules built. Now run: docker-compose up -d --build"
