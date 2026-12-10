# Diseño de autenticación y autorización

## Credencial y sesión

El JWT identifica al usuario mediante sub. Usuarios verifica firma HS256, issuer, audience, expiración y tipo access. JwtStrategy consulta la cuenta activa, comprueba tokenVersion y obtiene las relaciones activas de roles. No se usa una lista de roles incluida por el cliente como fuente de autorización.

La operación de logout cambia tokenVersion. Una solicitud que presenta un token con una versión distinta recibe 401. Esta comprobación también permite que Órdenes detecte la revocación al invocar `/api/v1/auth/me`.

## Permisos

RolesGuard compara los roles verificados con los requeridos por cada controlador. ADMIN gestiona cuentas y roles; OPERADOR posee las consultas declaradas; CLIENTE utiliza las operaciones de su perfil. La política concreta se consulta en los decoradores de cada endpoint, no en el nombre de una pantalla.

## Protección del protocolo

El login tiene límite de tasa y la verificación de contraseña usa Argon2. Los mensajes de error no permiten distinguir credenciales incorrectas a partir de un hash expuesto. El flujo opcional de Google comprueba estado, cookie, PKCE y nonce; el callback entrega JSON con un ticket. La autenticación local de demostración no requiere ese proveedor.

## Criterios de aceptación

- Rechazar JWT alterado, expirado o revocado.
- Obtener usuario y roles activos en cada petición protegida.
- No aceptar operaciones administrativas con un rol insuficiente.
- Rechazar un callback con estado distinto y no filtrar errores internos del proveedor.

La [evidencia de pruebas](../../DocumentacionExamenPilaguanoAndrade/PRUEBAS-Y-EVIDENCIAS.md) distingue las respuestas simuladas del servicio de las verificaciones con JWT emitidos por Usuarios real.
