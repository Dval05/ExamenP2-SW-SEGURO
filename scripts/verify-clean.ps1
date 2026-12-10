# Creates and removes ONLY the temporary Compose project allocated by this script.
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath (Split-Path -Parent $PSScriptRoot)
$previousProject = $env:COMPOSE_PROJECT_NAME
$previousPort = $env:GATEWAY_PORT
$previousBase = $env:SEED_BASE_URL
$previousEvidence = $env:SMOKE_EVIDENCE_PATH
$testProject = 'secureshop-repro-' + (Get-Date -Format 'yyyyMMddHHmmss')
$env:COMPOSE_PROJECT_NAME = $testProject
$env:GATEWAY_PORT = if ($env:REPRO_PORT) { $env:REPRO_PORT } else { '8089' }
$env:SEED_BASE_URL = 'http://localhost:' + $env:GATEWAY_PORT
$env:SMOKE_EVIDENCE_PATH = 'DocumentacionExamenPilaguanoAndrade/evidencias/repro-smoke-e2e.json'
try {
    Write-Output "Isolated empty project: $testProject"
    docker compose up -d --build --wait --wait-timeout 300
    if ($LASTEXITCODE -ne 0) { throw 'Fallo de arranque limpio' }
    docker compose ps
    & ./scripts/seed.ps1
    python scripts/smoke-test.py
    if ($LASTEXITCODE -ne 0) { throw 'Fallo de smoke en entorno limpio' }
    docker compose logs --no-color orders > DocumentacionExamenPilaguanoAndrade/evidencias/repro-orders-audit.log
    Write-Output 'REPRODUCCION DESDE BASE VACIA: CORRECTA'
} finally {
    # This generated project did not exist before the script and contains only its test fixtures.
    docker compose down --volumes
    $env:COMPOSE_PROJECT_NAME = $previousProject
    $env:GATEWAY_PORT = $previousPort
    $env:SEED_BASE_URL = $previousBase
    $env:SMOKE_EVIDENCE_PATH = $previousEvidence
}
