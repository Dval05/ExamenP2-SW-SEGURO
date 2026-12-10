# Ejecución y verificación de SecureShop

El entorno se compone de tres microservicios, tres bases de datos y un gateway de API. La configuración reproducible es `compose.yaml` en la raíz.

```powershell
Copy-Item .env.example .env
docker compose up -d --build --wait
pwsh -File scripts/seed.ps1
pwsh -File scripts/verify.ps1
```

La [guía reproducible](../DocumentacionExamenPilaguanoAndrade/GUIA-REPRODUCIBLE.md) detalla requisitos, semillas, puertos, comprobaciones y manejo de volúmenes. El [diseño de seguridad](../DocumentacionExamenPilaguanoAndrade/CAMBIOS-Y-PRINCIPIOS.md) explica los controles.

El workflow de pruebas está preparado en `.github/workflows/security-tests.yml`. La publicación y un despliegue remoto no forman parte de las ejecuciones locales registradas.
