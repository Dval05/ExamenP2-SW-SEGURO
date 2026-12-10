# Diseño de datos y validación de Usuarios

## Responsabilidades

Usuarios conserva la identidad y las relaciones de autorización. El servicio de órdenes consulta la identidad verificada y no recibe una copia de contraseñas o permisos administrados por el comprador.

Los DTO de `src/users/dto/` definen contratos distintos para registro, administración y perfil propio. Las propiedades no declaradas se rechazan mediante ValidationPipe. Las restricciones de formato y longitud se aplican antes de persistir; la base impone las restricciones de unicidad correspondientes.

## Rutas por responsabilidad

| Área | Operaciones |
| --- | --- |
| Registro público | POST `/api/v1/users/register`. |
| Perfil autenticado | GET y PATCH `/api/v1/users/me`; PATCH `/api/v1/users/me/password`. |
| Administración | Alta, consulta, actualización y baja de usuarios según los roles declarados en UsersController. |
| Autorización | Gestión de roles y de las relaciones usuario-rol mediante controladores protegidos. |

La política de cada endpoint está declarada con Roles y comprobada por RolesGuard. Para rutas de perfil, la identidad se obtiene de la solicitud autenticada. Los errores no incluyen el hash de contraseña ni los datos completos del objeto validado.

## Integración

Usar los comandos de [Usuarios](../README.md). Las variables DB_HOST, DB_PORT, DB_DATABASE, DB_USERNAME y DB_PASSWORD se suministran mediante Compose. Las credenciales de ejemplo están en `.env.example` de la raíz del proyecto.
