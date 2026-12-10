# Gateway de API

Traefik proporciona una entrada única en `http://localhost:8088`. El puerto se limita a loopback y los microservicios permanecen en la red interna de Compose.

| Ruta | Destino |
| --- | --- |
| `/api/v1/auth`, `/users`, `/roles` y rutas de administración declaradas | users:3001. |
| `/api/v1/products`, `/categories` y `/product-categories` | products:8000. |
| `/api/v1/orders` | orders:8080. |
| `/api/v1/health/products` | Salud interna de Productos. |

Las reglas completas están en `api-gateway/routes.yml`. Cada servicio verifica sus permisos; el gateway no sustituye la autenticación de la aplicación. Una ruta sin router devuelve 404.

Consulte la [guía reproducible](../../DocumentacionExamenPilaguanoAndrade/GUIA-REPRODUCIBLE.md) y el [contrato de órdenes](../../DocumentacionExamenPilaguanoAndrade/API-ORDENES.md).
