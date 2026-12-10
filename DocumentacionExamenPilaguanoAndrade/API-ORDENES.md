# Contrato HTTP de órdenes

Base local: `http://localhost:8088/api/v1/orders`. Autenticación: `Authorization: Bearer <accessToken>`. En cada solicitud Órdenes consulta `/api/v1/auth/me` de Usuarios. Usuarios valida firma HS256, emisor, audiencia, expiración, tipo access, versión de sesión, usuario activo y roles activos de base de datos; los roles no provienen de cabeceras del cliente.

## Operaciones y permisos

| Operación | CLIENTE | ADMIN | OPERADOR |
| --- | --- | --- | --- |
| POST `/orders` | Crear para sí mismo | 403 salvo que también posea CLIENTE | 403 salvo que también posea CLIENTE |
| GET `/orders?page=0&size=20` | Solo propias | Todas | Solo propias |
| GET `/orders/{uuid}` | Solo propia | Cualquier orden | Solo propia |
| PUT/PATCH/DELETE | 405 | 405 | 405 |

Un rol desconocido recibe 403. Una orden ajena y una inexistente devuelven 404 para no confirmar su existencia. Las operaciones de modificación no pertenecen al contrato. El alcance del PDF pide creación y consulta. `/actuator/health` es la única ruta pública de Órdenes, usada internamente por Compose y sin detalles de base de datos.

## Crear y consultar en PowerShell

```powershell
$base = 'http://localhost:8088'
$login = Invoke-RestMethod -Method Post -Uri "$base/api/v1/auth/login" -ContentType 'application/json' -Body '{"identifier":"mgomez","password":"ClaveSegura2026!"}'
$headers = @{ Authorization = "Bearer $($login.accessToken)"; 'X-Request-Id' = 'demo-orden-001' }
$products = Invoke-RestMethod -Uri "$base/api/v1/products/?limit=100" -Headers $headers
$product = $products | Where-Object sku -eq 'PROD-002'
$body = @{ observations = 'Compra de demostración'; items = @(@{ productId = $product.id; quantity = 2 }) } | ConvertTo-Json -Depth 5
$order = Invoke-RestMethod -Method Post -Uri "$base/api/v1/orders" -Headers $headers -ContentType 'application/json' -Body $body
Invoke-RestMethod -Uri "$base/api/v1/orders/$($order.id)" -Headers $headers
Invoke-RestMethod -Uri "$base/api/v1/orders?page=0&size=20" -Headers $headers
```

Solicitud (reemplazar UUID_PRODUCTO por el UUID consultado):

```json
{"observations":"Compra de demostración","items":[{"productId":"UUID_PRODUCTO","quantity":2}]}
```

Respuesta 201: objeto con `id`, `userId` verificado, `status: "PENDING"`, `observations`, `total: 51.80`, `items`, `version`, `createdAt` y `updatedAt`. Cada ítem contiene su `id`, `productId`, `productSku: "PROD-002"`, nombre consultado, `unitPrice: 25.90`, `quantity: 2` y `subtotal: 51.80`. UUID y fechas se generan en ejecución. JSON puede representar 51.80 como 51.8; la columna SQL es DECIMAL(14,2) y el cálculo usa BigDecimal.

La consulta individual devuelve 200 con el mismo objeto. El listado devuelve una página con `content`, `totalElements`, `totalPages`, `number`, `size` y metadatos de Spring Data. Una página de un cliente sin órdenes tiene `content: []` y `totalElements: 0`.

## Validaciones y consistencia

- `items` obligatorio, entre 1 y 20, sin elementos nulos ni productos repetidos.
- `productId` UUID obligatorio; `quantity` entero obligatorio entre 1 y 100. Se rechazan fracciones.
- `observations` opcional, máximo 500 caracteres. Cuerpo máximo 32 KiB y páginas entre 1 y 50 registros, índice 0 a 10000.
- `userId`, `unitPrice`, `subtotal`, `total`, nombre, SKU, estado y roles no se reciben del comprador: los campos no declarados producen 400.
- La identidad procede de `/auth/me`. Cada producto se consulta con el token y correlación del solicitante; se validan ID coincidente, estado booleano activo, SKU/nombre con límites, precio positivo y máximo de dos decimales. El total no excede DECIMAL(14,2).
- Producto inexistente o inactivo: 422; Usuarios/Productos indisponible, 429 remoto o timeout: 503; respuesta de dependencia inesperada o semánticamente inválida: 502. No se persiste una orden en estos casos.
- Orden, ítems y evento de creación se confirman en una transacción. Si falla cualquier inserción se revierte todo. Se conserva el precio y nombre aplicado aunque Productos cambie posteriormente.
- No hay FK entre bases de distintos servicios: las referencias se verifican por HTTP, la FK local une `order_items.order_id` con `orders.id`. No se reserva stock ni se implementan pagos ni transacción distribuida; no lo solicita el PDF.

## Errores y auditoría

| Estado | Ejemplo |
| --- | --- |
| 400 | Campos desconocidos, UUID inválido, cantidades o límites incorrectos. |
| 401 | Sin Bearer, JWT manipulado, expirado, sesión revocada o usuario desactivado. |
| 403 | Rol no autorizado para la operación. |
| 404 | Orden inexistente o de otro propietario. |
| 409 | Producto repetido o violación de integridad SQL. |
| 413 | Cuerpo supera 32 KiB. |
| 429 | Más de 120 solicitudes por IP y minuto; `Retry-After: 60`. |
| 500 | Fallo interno imprevisto; mensaje genérico y rollback. |
| 502/503 | Dependencia inválida/no disponible según clasificación anterior. |

Los rechazos del filtro devuelven `{"status":401,"message":"Solicitud rechazada"}` (cambia status). Los errores del controlador incluyen timestamp, status, error, message, path y fieldErrors; nunca stack trace, SQL, contraseñas ni tokens. Todos incluyen cabecera `X-Request-Id`, `Cache-Control: no-store` y `X-Content-Type-Options: nosniff`.

`X-Request-Id` acepta únicamente letras, números, guion y guion bajo, máximo 64 caracteres. Si falta o es inválido se genera UUID. Se propaga a dependencias y logs. Un cliente puede elegir un identificador válido; no es prueba de identidad ni clave única. La tabla `order_audit` conserva actor verificado, orden, evento, total, correlación y fecha en la misma transacción. Los logs registran método, resultado y actor; los rechazos sin identidad usan `anonymous`. No se registra cuerpo, URL arbitraria, token ni contraseña.
