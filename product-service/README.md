# Servicio de Productos

El catálogo usa FastAPI, SQLAlchemy y PostgreSQL. Proporciona productos, categorías y sus relaciones. Órdenes consulta el catálogo para obtener el precio vigente y conserva una instantánea al registrar la compra.

## Ejecución

Desde la raíz del proyecto:

```powershell
docker compose up -d --build --wait
pwsh -File scripts/seed.ps1
```

El servicio escucha internamente en products:8000 y el gateway publica sus rutas bajo `http://localhost:8088/api/v1`. Su salud se consulta en `/api/v1/health/products`.

## Catálogo de demostración

`app/db/seed.py` carga cinco productos, cinco categorías y diez relaciones. PROD-002 es un mouse con precio 25.90. El seed resuelve relaciones por SKU y código de categoría, sin depender de UUID elegidos de antemano.

```powershell
docker compose exec -T products python -m app.db.seed
```

## Autorización y persistencia

Las solicitudes de negocio usan un token emitido por Usuarios. El servicio consulta la identidad mediante un cliente HTTP con timeout y distingue credenciales rechazadas de una dependencia no disponible. Los datos se validan con esquemas Pydantic y se persisten en su propia base.

Las políticas están en `app/security/roles.py` y se aplican en los endpoints de `app/api/v1/endpoints/`. Los errores de unicidad se convierten en conflictos y las transacciones fallidas se revierten.

Consultar [endpoints](GuiaEndpoints.md), [autorización](TallerJWT.md) y [guía del sistema](../DocumentacionExamenPilaguanoAndrade/GUIA-REPRODUCIBLE.md).
