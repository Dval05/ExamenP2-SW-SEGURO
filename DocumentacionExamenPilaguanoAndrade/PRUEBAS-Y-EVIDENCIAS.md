# Pruebas ejecutadas y evidencias

Fecha de ejecución: 10 de diciembre de 2026, zona America/Guayaquil. Resultados obtenidos en este equipo; no se presentan como ejecución en GitHub ni certificación de seguridad.

## Verificación del entorno de API

El entorno está compuesto por siete contenedores. Las evidencias backend-only registran doce comprobaciones con los servicios reales, tres pruebas del callback y seis comprobaciones de rutas y cabeceras. Cada resultado conserva el contexto de la ejecución que lo produjo.

## Resultado de verificación de desarrollo

`pwsh -File scripts/verify.ps1` ejecutó Maven `verify`, compiló Java 21, ejecutó pruebas contra MySQL 8.4 efímero y generó el JAR. Resultado: **44 pruebas, cero fallos, cero errores, cero omitidas; BUILD SUCCESS**.

| Suite | Casos | Fallos | Errores | Omitidas |
| --- | --- | --- | --- | --- |
| ec.edu.espe.order.OrderApplicationTests | 42 | 0 | 0 | 0 |
| ec.edu.espe.order.OrderSecurityFilterTests | 2 | 0 | 0 | 0 |

Fuentes: [log Maven](evidencias/maven-test.log), [salida del script verify](evidencias/verify-script.log), [resumen estructurado de todos los casos](evidencias/resumen-pruebas.json), [reporte de integración](evidencias/TEST-ec.edu.espe.order.OrderApplicationTests.xml) y [reporte de filtro](evidencias/TEST-ec.edu.espe.order.OrderSecurityFilterTests.xml). Los TXT del mismo directorio permiten consultar los totales sin leer XML.

## Pruebas mínimas solicitadas en el PDF

Los conteos se expresan como órdenes / ítems / eventos de auditoría. Cada prueba Java reinicia su base efímera con credencial administrativa de prueba; la aplicación usa la cuenta restringida `order_app`. En todos los rechazos HTTP se comparan conteos antes y después mediante el helper `rejected`. Los tests SQL comparan también el conteo después de cada sentencia fallida.

| Requisito | Caso ejecutado | Resultado observado y estado final |
| --- | --- | --- |
| Creación válida | `validCreationAndDecimalSnapshot` | 201; de 0/0/0 a 1/1/1; precio 25.90, cantidad 2 y total 51.80. Al cambiar el catálogo simulado a 99.99 la orden conserva 25.90. |
| Falta de autorización | `missingCredentials`, `otherOwnerCannotRead`, `operatorCannotCreate`, `adminCannotCreate` | 401 sin token, 404 para orden ajena y 403 para roles sin permiso de creación. Conteos anteriores preservados; no se insertan órdenes. |
| Datos inválidos | `invalidQuantity`, `priceCannotBeInjected`, `emptyItems`, `nullItem`, `tooManyItems`, `fractionQuantity`, `numericStringQuantityRejected`, `duplicateJsonKeysRejected` | 400, sin cambios de tablas; duplicateProducts produce 409 sin inserciones. |
| Restricción directa de base de datos | `directDatabaseConstraints` | MySQL rechaza UPDATE de cantidad cero, subtotal incorrecto, total negativo y propietario NULL; rechaza FK a orden inexistente e INSERT de producto duplicado. Partiendo de 1/1/1, permanece 1/1/1 después de cada fallo. No pasa por controlador ni DTO. |
| Reversión ante fallo | `rollbackAfterOrderAndItemsWereInserted` | Un trigger de prueba hace fallar INSERT en order_audit **después de `saveAndFlush` de orden e ítems**. HTTP 500; de 0/0/0 se vuelve a 0/0/0. Prueba que no queda cabecera ni detalle parcial. |

## Cobertura de seguridad e integridad

| Grupo | Casos y resultados |
| --- | --- |
| Identidad y autorización | Credencial ausente/falsa/revocada -> 401; identidad remota inválida -> 502; rol desconocido -> 403; acceso por dueño y ADMIN -> 200; otro dueño -> 404; listado ajeno vacío. |
| Contrato estricto | UUID inválido, observación >500, ítems nulos/vacíos/>20, fracciones, cantidades fuera de 1..100, número como texto y claves JSON repetidas -> 400; cuerpo >32 KiB -> 413; página fuera de límite -> 400. |
| Catálogo y aritmética | Precio del cliente -> 400; producto inexistente/inactivo -> 422; referencia remota a otro ID, campos mal tipados, precio NaN o JSON inválido -> 502; precio y total histórico verificados. |
| Dependencias | Usuarios/Productos 503 y demora >timeout -> 503; conteos no cambian. Las respuestas adversas se simulan por HTTP para que sean reproducibles. |
| Auditoría | Registro transaccional con actor y correlación; propagación de X-Request-Id; cabecera inválida sustituida por UUID; logs de rechazos presentes sin body, contraseña ni token. |
| Disponibilidad | Límite de tasa probado con umbral reducido a dos: la tercera solicitud devuelve 429 y no llama a Usuarios. El umbral runtime es 120; no se realiza un ensayo de carga masivo. |
| Permisos SQL | Cuenta runtime puede crear una compra válida y consultar; DELETE de audit y CREATE TABLE fallan. |
| Confidencialidad | Respuesta exitosa contiene no-store; errores no incluyen SQL ni token; las órdenes ajenas no se consultan ni listan. |

## Comprobación con los tres microservicios reales

`scripts/smoke-test.py` usa JWT emitidos por Usuarios y consulta Productos antes de crear en Órdenes a través de Traefik. **12 comprobaciones pasan**. El [JSON del smoke](evidencias/smoke-e2e.json) conserva código esperado/observado y conteos antes/después de cada operación. No guarda JWT ni contraseñas.

Los casos incluyen creación 201, lectura de propietario/ADMIN 200, lectura ajena 404, firma real alterada 401, falta de token 401, ADMIN sin rol CLIENTE 403, cantidad inválida 400, precio inyectado 400, producto inexistente 422, filtro de listado y JWT rechazado tras un logout real. Los tests Java de identidad usan un servidor HTTP simulado; la comprobación de firma y revocación de este smoke sí ejecuta Usuarios real.

## Reproducción desde bases completamente nuevas

La comprobación de reproducción ejecutó `pwsh -File scripts/verify-clean.ps1` usando un proyecto Compose temporal nuevo en el puerto 8089, separado del principal de 8088. Las tres bases comenzaron sin datos ni esquema. MySQL ejecutó ambos SQL de inicialización automáticamente y la aplicación arrancó con permisos restringidos. Se sembraron usuarios/roles, productos/categorías y la orden coherente; luego pasaron las mismas **12 comprobaciones con servicios reales**.

Fuentes: [registro del arranque limpio, seeds y verificación](evidencias/repro-clean.log), [resultados estructurados](evidencias/repro-smoke-e2e.json) y [auditoría del entorno temporal](evidencias/repro-orders-audit.log). El log contiene `REPRODUCCION DESDE BASE VACIA: CORRECTA`. Al finalizar, el script retiró únicamente los contenedores, red y volúmenes de su proyecto temporal. La demostración principal permanece disponible.

## Evidencias del entorno

| Archivo | Qué demuestra |
| --- | --- |
| [compose-status.txt](evidencias/compose-status.txt) | Siete contenedores del entorno principal ejecutándose y saludables. |
| [mysql-schema-permissions.txt](evidencias/mysql-schema-permissions.txt) | SHOW CREATE TABLE con restricciones efectivas y SHOW GRANTS con SELECT/INSERT sobre tres tablas. |
| [seed-users.log](evidencias/seed-users.log) | Cinco usuarios, tres roles y seis asignaciones. |
| [seed-products.log](evidencias/seed-products.log) | Cinco categorías, cinco productos y diez relaciones. |
| [seed-orders.log](evidencias/seed-orders.log) | Orden coherente sembrada por API, total 51.80. |
| [docker-build.log](evidencias/docker-build.log) y [docker-build-orders.log](evidencias/docker-build-orders.log) | Construcción de servicios y última imagen de Órdenes. |
| [docker-up.log](evidencias/docker-up.log) | Arranque saludable de la versión final del entorno principal. |

## Reproducir los fallos controlados

Desde la raíz:

```powershell
Push-Location order
.\mvnw.cmd -B -Dtest=OrderApplicationTests#directDatabaseConstraints test
.\mvnw.cmd -B -Dtest=OrderApplicationTests#rollbackAfterOrderAndItemsWereInserted test
Pop-Location
```

Esos comandos actúan únicamente sobre una base efímera creada por Testcontainers y no modifican los datos de la demostración. Para regenerar todas las evidencias Java: `pwsh -File scripts/verify.ps1`. Para servicios reales, arrancar Compose, ejecutar seeds y `python scripts/smoke-test.py`. Para una base nueva aislada, `pwsh -File scripts/verify-clean.ps1`.

## Límites de lo comprobado

Los rechazos verifican conteos de las tres tablas, no una comparación binaria de cada página física de MySQL. Los tests de precio comprueban también valores de la respuesta y persistencia histórica. No se ejecutó una prueba de carga, auditoría completa de dependencias, revisión de una interfaz web ni despliegue público. Los controles no prueban resistencia frente a un administrador del host o a una red interna comprometida. La publicación y los workflows remotos siguen pendientes de autorización.
