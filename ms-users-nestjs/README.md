# Servicio de Usuarios

El servicio administra cuentas, roles y sesiones. La API usa NestJS y PostgreSQL; el token identifica al usuario y los permisos se consultan en base de datos en cada solicitud protegida.

## Ejecución con Compose

Desde la raíz de SecureShop:

```powershell
docker compose up -d --build --wait
pwsh -File scripts/seed.ps1
```

El gateway publica `http://localhost:8088/api/v1`. PostgreSQL y el puerto interno 3001 no se publican al host.

## Autenticación

```http
POST /api/v1/auth/login
Content-Type: application/json

{"identifier":"mgomez","password":"ClaveSegura2026!"}
```

La respuesta contiene accessToken. Las siguientes solicitudes deben incluir `Authorization: Bearer <accessToken>`. GET `/auth/me` devuelve la identidad verificada; POST `/auth/logout` incrementa la versión de sesión e invalida credenciales emitidas con otra versión.

La cuenta mgomez tiene CLIENTE; jperez tiene ADMIN; cvega tiene CLIENTE y OPERADOR; amendoza tiene OPERADOR y lcastro tiene CLIENTE. Son datos exclusivamente de demostración.

## Persistencia y seguridad

Las contraseñas se almacenan mediante Argon2. La validación rechaza propiedades no declaradas. El JWT debe tener firma HS256, issuer y audience configurados, expiración vigente, tipo access y una versión de sesión coincidente. Los roles se obtienen de relaciones activas entre usuarios y roles.

OAuth y verificación por correo son capacidades opcionales del backend. La demostración usa EMAIL_MFA_ENABLED=false y no requiere cuentas externas. El callback de Google devuelve un ticket JSON o un error, sin redirigir a una interfaz propia.

## Construcción y pruebas

```powershell
npm ci
npm run build
npm test -- src/auth/auth.controller.spec.ts
```

El seed se ejecuta dentro del contenedor con `docker compose exec -T users node dist/database/seed.js`.

Consultar la [guía reproducible](../DocumentacionExamenPilaguanoAndrade/GUIA-REPRODUCIBLE.md) y el [modelo STRIDE](../DocumentacionExamenPilaguanoAndrade/ExamenP2-SW-SEGURO-threat-model.md).
