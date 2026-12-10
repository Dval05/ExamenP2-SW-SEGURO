#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")/.."
docker compose exec -T users node dist/database/seed.js
docker compose exec -T products python -m app.db.seed
python3 scripts/seed-orders.py
