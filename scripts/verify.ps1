$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$evidence = Join-Path $projectRoot 'DocumentacionExamenPilaguanoAndrade/evidencias'
New-Item -ItemType Directory -Force -Path $evidence | Out-Null
Push-Location (Join-Path $projectRoot 'order')
try {
    & .\mvnw.cmd -B verify 2>&1 | Tee-Object -FilePath (Join-Path $evidence 'maven-test.log')
    if ($LASTEXITCODE -ne 0) { throw 'Pruebas de ordenes fallidas' }
    Copy-Item -Path 'target/surefire-reports/*.xml','target/surefire-reports/*.txt' -Destination $evidence -Force
} finally { Pop-Location }
