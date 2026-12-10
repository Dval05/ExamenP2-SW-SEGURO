$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath (Split-Path -Parent $PSScriptRoot)
docker compose exec -T users node dist/database/seed.js
if ($LASTEXITCODE -ne 0) { throw 'Fallo seed Usuarios' }
docker compose exec -T products python -m app.db.seed
if ($LASTEXITCODE -ne 0) { throw 'Fallo seed Productos' }
python scripts/seed-orders.py
if ($LASTEXITCODE -ne 0) { throw 'Fallo seed Ordenes' }
