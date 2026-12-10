# Diseño y principios de seguridad

## Objetivo

SecureShop permite crear y consultar órdenes cuya identidad, precios y relaciones se verifican en el backend. El diseño separa autenticación, catálogo y compras para que cada servicio mantenga su modelo de datos y sus responsabilidades.

| Responsabilidad | Componente | Criterio de aceptación |
| --- | --- | --- |
| Verificar la identidad en cada solicitud | `OrderSecurityFilter` y `DependencyClient.authenticate` | Rechazar credenciales falsas, expiradas o revocadas con 401. |
| Derivar el propietario de la credencial | `Caller` y `OrderServiceImpl.create` | No admitir userId como entrada de compra. |
| Consultar el catálogo autorizado | `DependencyClient.product` | Comprobar ID, estado, nombre, SKU y precio; rechazar respuestas inválidas. |
| Calcular importes decimales | `OrderPricing.snapshot` y `OrderPricing.total` | Dos unidades de 25.90 producen 51.80 y conservan el precio aplicado. |
| Autorizar el acceso al objeto | `OrderServiceImpl.findAll/findById` | Un cliente no consulta ni lista órdenes ajenas. |
| Validar contrato y límites | DTO, parser Jackson y filtro | Rechazar campos desconocidos, tipos ambiguos, cantidades inválidas y solicitudes excesivas. |
| Asegurar filas y relaciones | `order/db/001-schema.sql` | Aplicar PK, FK, NOT NULL, CHECK y UNIQUE también frente a SQL directo. |
| Confirmar una compra completa | `OrderServiceImpl.create` | Guardar orden, ítems y evento de auditoría en una transacción. |
| Restringir la cuenta SQL | `order/db/002-permissions.sql` | Permitir SELECT/INSERT y denegar DDL y borrado de auditoría. |
| Auditar sin secretos | Filtro y tabla `order_audit` | Registrar actor, correlación y resultado sin contraseñas, tokens ni cuerpo. |

Las clases de Órdenes se encuentran en `order/src/main/java/ec/edu/espe/order/`. Las pruebas y sus resultados se describen en [Pruebas y evidencias](PRUEBAS-Y-EVIDENCIAS.md).

## Zero Trust

Cada solicitud protegida consulta `/api/v1/auth/me`. Usuarios verifica firma, emisor, audiencia, expiración, tipo access, estado de la cuenta y versión de sesión, y obtiene los roles activos de PostgreSQL. Órdenes valida la respuesta antes de usar su identidad. No se autoriza por ubicación de red ni por cabeceras de rol enviadas por el comprador.

La comprobación de identidad se complementa con autorización por operación y por orden. Productos también aporta datos que deben validarse. Cuando una dependencia no permite verificar identidad o catálogo, la operación se rechaza sin guardar una compra provisional.

## Mínimo privilegio

CLIENTE crea para sí y consulta sus órdenes. ADMIN puede consultar todas; para crear necesita además CLIENTE. OPERADOR consulta solo las propias y no adquiere permiso de compra por ese rol. PUT, PATCH y DELETE de órdenes no forman parte del contrato.

La cuenta `order_app` solo puede leer e insertar en orders, order_items y order_audit. El esquema se inicializa con privilegio administrativo; Hibernate lo valida sin modificarlo. El contenedor de Órdenes ejecuta como usuario app. Las cuentas PostgreSQL de Usuarios y Productos tienen permisos amplios de inicialización; separar bootstrap y runtime en esas bases es una mejora pendiente y no se presenta como un control ya resuelto.

## Shift Left

La seguridad se expresa mediante criterios de aceptación que pueden ejecutarse durante el desarrollo. `scripts/verify.ps1` realiza Maven verify y conserva los reportes. La suite utiliza MySQL real y respuestas HTTP controladas para comprobar fallos, límites y rollback. El smoke verifica el flujo con los tres servicios reales y sus credenciales.

El workflow `.github/workflows/security-tests.yml` está configurado para ejecutar comprobaciones en integración. La existencia del archivo no equivale a una ejecución remota; las evidencias disponibles corresponden a pruebas locales.

## Defensa en profundidad

El filtro comprueba identidad, rol, tamaño y tasa. Los DTO validan campos y cantidades. El servicio comprueba propiedad y referencias. OrderPricing concentra las reglas de importes y las instantáneas de catálogo. MySQL restringe filas y relaciones, mientras la transacción impide compras parciales. Los permisos SQL limitan el alcance de un fallo y la auditoría permite investigar operaciones.

## Decisiones monetarias y consistencia

Se usa BigDecimal con escala 2 y RoundingMode.UNNECESSARY. Los precios incompatibles se rechazan en lugar de redondearse silenciosamente. Cada ítem conserva nombre, SKU y precio unitario aplicados; una consulta no recalcula compras con el catálogo actual.

Los CHECK comprueban las filas. La suma del agregado y la presencia de al menos un ítem se garantizan en el servicio y su transacción. No existe una restricción SQL transversal que compare la suma de todos los detalles con la cabecera. Tampoco se implementan pagos, reserva de stock ni transacciones distribuidas.

## Alcance de operación

El entorno es una demostración local reproducible con siete contenedores y entrada por gateway. El HTTP interno no proporciona mTLS; los permisos de la aplicación no protegen frente a un administrador del host. La limitación de tasa es local a la instancia y usa la IP de conexión. Estos límites deben revisarse si cambia el modelo de despliegue.
