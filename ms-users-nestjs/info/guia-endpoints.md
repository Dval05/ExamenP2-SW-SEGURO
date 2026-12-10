# Endpoints de Usuarios

Base por gateway: `http://localhost:8088/api/v1`. Las rutas protegidas requieren Authorization Bearer. Las restricciones específicas están en los decoradores de los controladores.

| Método y ruta | Uso | Autorización |
| --- | --- | --- |
| POST `/auth/login` | Obtener una sesión con identifier y password. | Pública con límite de tasa. |
| GET `/auth/me` | Consultar identidad y roles verificados. | JWT vigente. |
| POST `/auth/logout` | Invalidar la versión de sesión. | JWT vigente. |
| POST `/users/register` | Registrar una cuenta. | Pública y validada. |
| GET `/users/me` | Consultar perfil propio. | JWT vigente. |
| PATCH `/users/me` | Actualizar perfil propio. | JWT vigente. |
| PATCH `/users/me/password` | Cambiar contraseña propia. | JWT vigente y validaciones del DTO. |
| POST `/users` | Crear un usuario administrativamente. | ADMIN. |
| GET `/users` | Consultar usuarios. | ADMIN u OPERADOR. |
| GET `/users/:id` | Consultar por identificador. | ADMIN u OPERADOR. |
| PATCH `/users/:id` | Actualizar un usuario. | ADMIN. |
| DELETE `/users/:id` | Dar de baja un usuario. | ADMIN. |
| GET `/roles` | Consultar roles. | ADMIN u OPERADOR. |
| POST PATCH DELETE `/roles` y rutas por ID | Administrar roles. | ADMIN. |
| GET `/user-roles/user/:userId` | Consultar asignaciones. | ADMIN u OPERADOR. |
| POST `/user-roles` | Asignar un rol. | ADMIN. |
| PATCH DELETE `/user-roles/:userId/:roleId` | Administrar la relación. | ADMIN. |

Los cuerpos de registro, actualización y roles se describen por los DTO de `src/users/dto`, `src/roles/dto` y `src/user-roles/dto`. No debe reutilizarse un DTO administrativo para modificar un perfil propio.

## Ejemplo de sesión

```json
{"identifier":"mgomez","password":"ClaveSegura2026!"}
```

Después de POST `/auth/login`, copiar accessToken al Bearer para GET `/auth/me`. No guardar el token en evidencias ni registros. Las credenciales anteriores son exclusivamente de demostración.

Consulte [la ejecución del servicio](../README.md) y [la API de órdenes](../../DocumentacionExamenPilaguanoAndrade/API-ORDENES.md) para el uso de la identidad entre servicios.
