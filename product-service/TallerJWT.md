# Política de seguridad de Productos

## Identidad

Productos verifica el token con Usuarios mediante `/api/v1/auth/me`. Se propaga la correlación y se aplican tiempos de espera. Una dependencia caída no produce una identidad anónima autorizada: se responde con error sin continuar la operación.

## Roles del catálogo

| Operación | Roles permitidos |
| --- | --- |
| Consulta de catálogo | ADMIN, OPERADOR, CLIENTE y VENDEDOR, si el usuario posee ese rol activo. |
| Escritura de productos | ADMIN y OPERADOR. |
| Escritura de categorías | ADMIN y OPERADOR. |
| Escritura de relaciones producto-categoría | ADMIN y OPERADOR. |
| Operaciones marcadas ADMIN_ONLY | ADMIN. |

Los conjuntos están declarados en `app/security/roles.py`. Cada endpoint selecciona la política aplicable. El seed de evaluación carga ADMIN, OPERADOR y CLIENTE; no presupone una cuenta VENDEDOR.

## Criterios de aceptación

Se debe rechazar una credencial inválida, un rol sin permiso y una respuesta de identidad incompatible con el esquema. La base mantiene la unicidad del SKU. Los fallos de escritura deben revertirse y devolver un error de conflicto cuando corresponda.

Órdenes debe tratar el precio como dato del catálogo, comprobar el producto y guardar el precio aplicado. Una modificación posterior del catálogo no debe alterar órdenes confirmadas.

Consulte los [endpoints](GuiaEndpoints.md) y el [modelo de amenazas](../DocumentacionExamenPilaguanoAndrade/ExamenP2-SW-SEGURO-threat-model.md).
