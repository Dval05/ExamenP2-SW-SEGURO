# API del catálogo

Base: `http://localhost:8088/api/v1`. Incluir `Authorization: Bearer <accessToken>` en las operaciones protegidas.

| Recurso | Operaciones | Ubicación del contrato |
| --- | --- | --- |
| `/products/` | POST y GET de colección. | `app/schemas/product.py` y `app/api/v1/endpoints/products.py`. |
| `/products/{product_id}` | GET, PATCH y DELETE. | UUID de producto y DTO de actualización. |
| `/categories/` | Operaciones de categorías. | `app/schemas/category.py` y endpoints de categorías. |
| `/product-categories/` | Relaciones de producto y categoría. | `app/schemas/product_category.py` y endpoints de relaciones. |

## Producto

El esquema define sku, nombre, descripcion, marca, precio_venta, stock, stock_minimo y estado. El precio debe ser positivo y el stock no negativo. Las referencias de producto se expresan como UUID.

```json
{"sku":"DEMO-001","nombre":"Mouse de prueba","precio_venta":"25.90","stock":10,"stock_minimo":1,"estado":true}
```

La creación requiere un rol habilitado para escritura. Para consultar:

```http
GET /api/v1/products/?page=1&limit=20
Authorization: Bearer <accessToken>
```

La consulta individual devuelve la información que Órdenes utiliza para verificar el producto y fijar su precio aplicado. Un producto no localizado devuelve 404. Órdenes clasifica esa referencia inválida como 422 al intentar crear una compra.

La [política de autorización](TallerJWT.md) describe los roles; los valores y límites concretos de cada operación están en sus esquemas y firmas FastAPI.
