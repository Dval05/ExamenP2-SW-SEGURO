# Ejecución reproducible desde una base vacía

## Entorno y requisitos

Entorno académico local reproducible. Docker Compose v2 o posterior y Docker Engine 25 o posterior activo con contenedores Linux; al menos 6 GB de RAM disponibles y espacio para las imágenes. Acceso a Docker Hub, Maven Central, npm y PyPI para la primera construcción. Para las pruebas fuera de contenedores: JDK 21 y PowerShell 7 o un shell POSIX. Maven se descarga mediante el wrapper incluido; no es necesario instalarlo. Python 3.10 o posterior para los scripts HTTP (solo biblioteca estándar).

Las rutas no están codificadas en la aplicación: se puede copiar o clonar la carpeta completa a otro equipo. Los scripts se posicionan en la raíz del proyecto. Los contenedores usan DNS de Compose, no IP del equipo original. Las imágenes se construyen desde el código incluido; no requieren imágenes privadas del autor. `package-lock.json`, `requirements.txt`, `pom.xml` y Maven Wrapper fijan dependencias o sus rangos administrados. Las etiquetas de imágenes pueden recibir parches; la evidencia registra las versiones usadas, no promete reconstrucciones idénticas bit a bit.

## Configuración

Desde la raíz `ExamenP2-SW-SEGURO`:

```powershell
Copy-Item .env.example .env
docker version
docker compose config --quiet
```

Linux/macOS: `cp .env.example .env`. Los valores del ejemplo son exclusivamente de demostración local. `.env` está excluido de Git. No se necesita Google OAuth, Gmail, correo ni una cuenta externa: `EMAIL_MFA_ENABLED=false` permite autenticar las cuentas del seed directamente. No cargar secretos reales para esta evaluación.

## Arranque con bases vacías

```powershell
docker compose up -d --build --wait --wait-timeout 300
docker compose ps
pwsh -File scripts/seed.ps1
```

Linux/macOS:

```sh
docker compose up -d --build --wait --wait-timeout 300
sh scripts/seed.sh
```

La primera descarga puede tardar varios minutos. Si falla la red, corregir la conectividad y repetir `docker compose build` y `docker compose up -d --wait`. Si 8088 está ocupado, definir otro `GATEWAY_PORT` en `.env`, y `SEED_BASE_URL=http://localhost:OTRO_PUERTO` en el entorno al ejecutar el seed HTTP.

Solo el gateway se publica en `127.0.0.1:8088`. Usuarios, Productos, Órdenes y sus bases están en la red interna de Compose. El entorno incluye únicamente backend: tres microservicios, tres bases de datos y el gateway (siete contenedores). El alcance de ejecución comprende exclusivamente las API. El acceso se realiza por HTTP con curl, Postman o los scripts incluidos.

## Inicialización y seeds: orden exacto

| Paso | Acción | Motivo |
| --- | --- | --- |
| 1 | MySQL ejecuta `order/db/001-schema.sql`, después `002-permissions.sql` | Crea PK, FK, NOT NULL, CHECK, UNIQUE e índices; reduce permisos de `order_app`. Solo se ejecuta automáticamente con volumen vacío. |
| 2 | Usuarios inicia y TypeORM inicializa su esquema; Productos crea sus tablas | Esquemas de los servicios y bases PostgreSQL independientes. |
| 3 | `docker compose exec -T users node dist/database/seed.js` | Carga tres roles, cinco usuarios y seis asignaciones. |
| 4 | `docker compose exec -T products python -m app.db.seed` | Carga cinco categorías, cinco productos y diez relaciones. |
| 5 | `python scripts/seed-orders.py` | Inicia sesión como `mgomez`, consulta el UUID real de `PROD-002` y crea una orden de dos unidades. No inventa referencias ni inserta precios por SQL. |

`scripts/seed.ps1` y `seed.sh` ejecutan los pasos 3 a 5 y se detienen ante errores. El seed de órdenes busca `SEED-EXAMEN-P2` entre sus primeras 50 órdenes para evitar duplicados en la demostración. No es un mecanismo de idempotencia para producción ni está diseñado para ejecución concurrente.

## Credenciales de demostración

Todas estas cuentas usan `ClaveSegura2026!`, almacenada por Usuarios mediante Argon2, no en texto plano en PostgreSQL.

| Usuario | Rol(es) | Uso |
| --- | --- | --- |
| `jperez` | ADMIN | Consultar todas las órdenes. |
| `mgomez` | CLIENTE | Crear y consultar sus propias órdenes; dueño de la orden de ejemplo. |
| `cvega` | CLIENTE, OPERADOR | Segundo propietario para verificar aislamiento. |
| `amendoza` | OPERADOR | Consultar únicamente órdenes propias; no puede crear. |
| `lcastro` | CLIENTE | Otro cliente de prueba. |

No se necesita conocer los UUID antes del seed: se resuelven en tiempo de ejecución. El producto `PROD-002` cuesta 25.90; dos unidades producen subtotal y total de 51.80.

## Pruebas antes de integrar cambios

```powershell
pwsh -File scripts/verify.ps1
python scripts/smoke-test.py
```

Alternativa POSIX:

```sh
cd order
sh mvnw -B verify
cd ..
python3 scripts/smoke-test.py
```

La suite Java levanta un MySQL 8.4 efímero mediante Testcontainers, ejecuta los mismos SQL de esquema y permisos y arranca la API en puerto aleatorio. Usuarios y Productos se sustituyen por servidores HTTP controlados solo en esa suite, para provocar errores y timeouts reproducibles. El smoke test usa los tres microservicios reales de Compose y JWT reales de Usuarios. No ejecutar las pruebas por separado con H2: no comprueba los CHECK y permisos de MySQL.

El workflow `.github/workflows/security-tests.yml` ejecutará `verify` en cada PR o push cuando se publique el repositorio. Su existencia local no ha ejecutado ningún workflow remoto. Hasta entonces debe ejecutarse `verify.ps1` antes de integrar cambios.

## Inspección y diagnóstico

```powershell
docker compose logs --tail 100 orders
docker compose logs --tail 100 users products
docker compose exec -T order-db sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" "$MYSQL_DATABASE" -e "SHOW GRANTS FOR CURRENT_USER; SELECT COUNT(*) AS orders_count FROM orders; SELECT COUNT(*) AS items_count FROM order_items;"'
```

La cuenta runtime solo dispone de SELECT e INSERT sobre las tres tablas de órdenes. Las migraciones son tarea administrativa: `ddl-auto=validate` impide que Hibernate modifique el esquema. La cuenta raíz no es usada por Órdenes.

## Parar, reiniciar y volver a una base vacía

`docker compose stop` detiene conservando datos; `docker compose start` reanuda. `docker compose down` retira contenedores y red, conservando volúmenes.

Solo para descartar deliberadamente todos los datos de esta demostración: `docker compose down --volumes`. Elimina las tres bases de este proyecto. Después repetir arranque y seeds. No ejecutar contra datos que se quieran conservar. Cambiar contraseñas en `.env` no cambia cuentas de un volumen ya inicializado: para una base existente se necesita una migración administrativa.

No se ha configurado despliegue público. Si se cambia a Internet se requiere revisar el modelo, HTTPS/mTLS, secretos, permisos PostgreSQL, rate limiting distribuido, retención de auditoría y exposición de servicios. `render.yaml` no constituye una ruta de despliegue validada de esta entrega.
