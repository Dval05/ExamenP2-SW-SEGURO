# SecureShop

Backend de comercio electrónico para la evaluación conjunta de Desarrollo de Software Seguro. El sistema se organiza en Usuarios, Productos y Órdenes, con una base independiente por servicio y un gateway HTTP. La aplicación se utiliza mediante sus API.

| Integrante | Responsabilidad |
| --- | --- |
| Andrade Lucio Danna Valentina | Documentación técnica y análisis de seguridad de SecureShop. |
| Pilaguano Chisaguano David Alexander | Programación e implementación de los controles de seguridad de SecureShop. |

## Ejecución

Desde esta carpeta:

```powershell
Copy-Item .env.example .env
docker compose up -d --build --wait
pwsh -File scripts/seed.ps1
```

Base de las API: `http://localhost:8088/api/v1`. Autenticación: POST `/api/v1/auth/login`. Los ejemplos usan exclusivamente cuentas de demostración.

## Diseño y validación

La [documentación del examen](DocumentacionExamenPilaguanoAndrade/INDICE.md) incluye el modelo STRIDE, las decisiones de diseño, el contrato de órdenes, la reproducción desde bases vacías y las evidencias de pruebas.

```powershell
pwsh -File scripts/verify.ps1
python scripts/smoke-test.py
```

La política monetaria se concentra en `OrderPricing`: toma una instantánea del producto verificado, calcula subtotales y valida el total decimal. La creación persiste orden, ítems y auditoría dentro de una transacción.

El repositorio está disponible localmente. La publicación pública y la ejecución de CI remoto están pendientes.
