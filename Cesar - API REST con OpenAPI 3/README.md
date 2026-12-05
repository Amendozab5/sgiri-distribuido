# César — API REST con OpenAPI 3 (GA-TL-04 —SUM—)

Carpeta de trabajo y entregables completos de **GA-TL-04 —SUM—** para el microservicio principal **`svc-incidencias`** de **SGIRI Distribuido** (Responsable de Calidad: César Abrahan Macías Vásquez, `@CesarMacias007`).

## Artefactos incluidos

- **Contrato OpenAPI 3.0.3 (`svc-incidencias`):** [`docs/api/openapi.yaml`](docs/api/openapi.yaml)
- **Captura de validación en Swagger Editor (0 errores, fecha y hora del sistema):** [`docs/api/evidencias/validacion-swagger-editor.jpg`](docs/api/evidencias/validacion-swagger-editor.jpg)
- **Colección de Postman v2.1 (6 endpoints y ejemplos 1:1):** [`docs/api/sgiri-tickets.postman_collection.json`](docs/api/sgiri-tickets.postman_collection.json)
- **Variables de entorno de Postman (`base_url` y `token`):** [`docs/api/sgiri-local.postman_environment.json`](docs/api/sgiri-local.postman_environment.json)
- **Documento técnico breve en LaTeX (2 páginas):** [`docs/GA-TL-04-diseno-api.tex`](docs/GA-TL-04-diseno-api.tex) · [`docs/GA-TL-04-diseno-api.pdf`](docs/GA-TL-04-diseno-api.pdf)
- **Portada institucional SGA (1 página):** [`docs/sga/sga-entrega.tex`](docs/sga/sga-entrega.tex) · [`docs/sga/sga-entrega.pdf`](docs/sga/sga-entrega.pdf)

> **Nota:** El contrato grupal extendido de la entrega E2 (`gateway`, `svc-identidad`, `svc-directorio` y `svc-incidencias`) permanece en [`../api/openapi.yaml`](../api/openapi.yaml) y [`../api/sgiri-distribuido.postman_collection.json`](../api/sgiri-distribuido.postman_collection.json).

## Validación y compilación

1. **Swagger Editor:** abrir [editor.swagger.io](https://editor.swagger.io/), importar `docs/api/openapi.yaml` y verificar 0 errores.
2. **Postman:** importar `docs/api/sgiri-tickets.postman_collection.json` y `docs/api/sgiri-local.postman_environment.json`.
3. **Documento breve LaTeX** (desde `Cesar - API REST con OpenAPI 3/docs/`):

```bash
pdflatex -interaction=nonstopmode GA-TL-04-diseno-api.tex
pdflatex -interaction=nonstopmode GA-TL-04-diseno-api.tex
```

4. **Portada SGA** (desde `Cesar - API REST con OpenAPI 3/docs/sga/`):

```bash
pdflatex -interaction=nonstopmode sga-entrega.tex
pdflatex -interaction=nonstopmode sga-entrega.tex
```
