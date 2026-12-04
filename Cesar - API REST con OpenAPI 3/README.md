# César — API REST con OpenAPI 3

Carpeta de trabajo y verificación del contrato REST/JSON para la entrega **TA-PFC-E2** de **SGIRI Distribuido** (Responsable de Calidad: César Macías).

## Artefactos del contrato

- **Especificación OpenAPI:** [`../api/openapi.yaml`](../api/openapi.yaml)
- **Colección de Postman (variables `baseUrl` y `token`):** [`../api/sgiri-distribuido.postman_collection.json`](../api/sgiri-distribuido.postman_collection.json)

## Validación del contrato

1. Abrir [Swagger Editor](https://editor.swagger.io).
2. Cargar o pegar el contenido de `api/openapi.yaml` y verificar que no existan errores de esquema ni sintaxis.
3. Probar en Postman las peticiones con token (`200 OK`) y sin token (`401 Unauthorized`) contra `{{baseUrl}}`.
