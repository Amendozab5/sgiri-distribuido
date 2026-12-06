# SGIRI Distribuido — Sistema de Gestión de Incidencias

Proyecto Fin de Curso (PFC) de **Aplicaciones Distribuidas**, 7.º nivel, paralelo B.
Entrega **TA-PFC-E2**: arquitectura de microservicios, contrato del API y estrategia de
contenerización. Cierre: **sábado 5 de diciembre de 2026, 23:59**.

SGIRI resuelve la gestión de incidencias técnicas de un proveedor de servicios de internet: alta del
ticket, asignación al técnico, seguimiento del SLA y comunicación con el cliente. El sistema se
construye como **nueve microservicios políglotas**: Java 21/Spring Boot para el núcleo transaccional y
Python 3.12/FastAPI para analítica y documentos, con una base por servicio, un API Gateway como único
punto de entrada y mensajería asíncrona para los efectos que no deben bloquear la respuesta.

> **Estado:** E2 implementada en Java 21/Spring Boot 3.5 y Python 3.12/FastAPI, verificada en
> contenedores (19/19 el 2/12/2026, con los 19 contenedores en `healthy` y el generador de claves
> terminado). Las capturas oficiales con usuario, máquina y fecha se toman el 4/12 y el video se
> enlaza al final.

## Integrantes y roles

| Integrante | GitHub | Rol | Responsable de |
|---|---|---|---|
| Zambrano Yong Angel Daniel | [@iMouraad](https://github.com/iMouraad) | Arquitecto y Documentación | C4 nivel 3, ADR-003 a 005, registro de cambios, trazabilidad, CAP/PACELC, riesgos, documento LaTeX, bitácora y entrevista de levantamiento |
| Mendoza Bermello Angello Agustín | [@Amendozab5](https://github.com/Amendozab5) | Líder de Desarrollo | Dockerfiles, `docker-compose.yml`, API Gateway, JWT y cuota, código de los servicios y prueba de concepto |
| Macías Vásquez César Abraham | [@CesarMacias007](https://github.com/CesarMacias007) | Responsable de Calidad | Validación del OpenAPI en Swagger Editor, colección de Postman, capturas, referencias y resiliencia |

Repositorio: <https://github.com/Amendozab5/sgiri-distribuido>

## Arquitectura en una vista

```
Cliente web / móvil
        │  HTTPS · REST/JSON
        ▼
   API Gateway  (JWT RS256, cuota, disyuntor, X-Correlation-Id)
        │
        ├── svc-identidad      → PostgreSQL sgiri_identidad
        ├── svc-incidencias    → PostgreSQL sgiri_incidencias
        ├── svc-directorio     → PostgreSQL sgiri_directorio
        ├── svc-campo          → PostgreSQL sgiri_campo
        ├── svc-inventario     → PostgreSQL sgiri_inventario
        ├── svc-documentos     → PostgreSQL sgiri_documentos
        ├── svc-notificaciones → PostgreSQL sgiri_notificaciones
        ├── svc-analitica      → PostgreSQL sgiri_analitica
        └── svc-auditoria      → PostgreSQL sgiri_auditoria

Mensajería: RabbitMQ (comandos y avisos) · Kafka (eventos de analítica y auditoría) · Redis (cuotas)
```

El diagrama de componentes C4 de nivel 3 está en
[`docs/diagramas/C4-nivel-3-SGIRI.png`](docs/diagramas/C4-nivel-3-SGIRI.png) y su archivo editable en
[`docs/diagramas/C4-nivel-3-SGIRI.drawio`](docs/diagramas/C4-nivel-3-SGIRI.drawio).

## Estructura del repositorio

```
/Cesar - API REST con OpenAPI 3/   entregables de la tarea individual Tarea-GA-TL-04-SUM (GA-TL-04 —SUM—)
/api/openapi.yaml           contrato OpenAPI 3.0.3
/gateway/                   código y Dockerfile del API Gateway
/src/<servicio>/            código y Dockerfile de cada microservicio
/src/comun/                 librería compartida de los servicios Java
/py/                        librería compartida de los servicios Python
/docs/                      main.tex, secciones, PDF compilado, SGA
/docs/adr/                  ADR-001 a ADR-005
/docs/diagramas/            C4 editable y exportado
/docs/referencias/          verificador y respaldo de Crossref
/evidencias/                fotos, capturas y acta
/scripts/prueba_poc.ps1      prueba de humo contra docker compose
docker-compose.yml          todos los contenedores
.env.example                variables sin valores reales
BITACORA.md                 sesiones y decisiones
```

## Levantar el sistema con Docker

Requisitos: Docker Desktop con al menos 8 GB asignados y `docker compose` v2. Para compilar fuera de
Docker hacen falta JDK 21 y Maven 3.9.

```bash
cp .env.example .env
# Editar .env y cambiar POSTGRES_PASSWORD, SEED_PASSWORD y RABBITMQ_PASSWORD.
# Usar contraseñas sin @ : / ? # para que la URL de PostgreSQL siga siendo válida.

docker compose up --build -d
docker compose ps          # esperar a que todos los contenedores digan healthy
```

La primera construcción tarda varios minutos porque compila los nueve módulos Java con Maven y las
dependencias de los dos servicios Python. La caché de BuildKit reutiliza `/root/.m2` y la de pip entre
servicios, así que las reconstrucciones son mucho más rápidas.
El orden de arranque lo garantizan los `healthchecks`: primero `claves`, después las bases, luego los
servicios y al final el gateway.

### Probar el flujo

```bash
# 1. Login (público)
curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"agente01@sgiri.example","password":"<SEED_PASSWORD>"}'

# 2. Guardar el accessToken y consultar un ticket
curl -i http://localhost:8080/api/v1/tickets/<TICKET_ID> \
  -H "Authorization: Bearer <ACCESS_TOKEN>"

# 3. Sin token debe responder 401
curl -i http://localhost:8080/api/v1/tickets/1

# 4. Consulta pública por número, sin token
curl -i http://localhost:8080/api/v1/public/tickets/SGIRI-2026-000001
```

El gateway publica el puerto **8080**. Ningún servicio de dominio publica puertos: solo se llega a
ellos por la red interna.

### Levantar solo una parte

El gateway espera a los nueve servicios y a Redis, así que no se puede omitir ninguno si se quiere
probar el flujo completo. El compose entero son 20 definiciones (19 contenedores en ejecución más el
generador de claves, que termina). Si solo se quiere validar un servicio aislado, se puede levantar su
base y su servicio, pero el gateway no arrancará hasta que los nueve estén saludables.

## Prueba de la POC

Con el compose levantado, el script recorre login, ticket, asignación, transición inválida, consulta
pública, notificación por RabbitMQ y los nueve servicios:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/prueba_poc.ps1
```

Salida esperada: `19/19 comprobaciones OK en contenedores`.

## Validar el contrato

```bash
npx --yes "@redocly/cli@2.86.0" lint --config .redocly.yaml api/openapi.yaml
# ..\api\openapi.yaml: validated in 115ms
# Woohoo! Your API description is valid.
```

También se puede abrir `api/openapi.yaml` en <https://editor.swagger.io>. El contrato incluye
`securitySchemes`, ejemplos de solicitud y respuesta, paginación y el formato único de errores.

## Carpeta `Cesar - API REST con OpenAPI 3/` (Tarea-GA-TL-04-SUM)

Esta carpeta contiene la entrega individual correspondiente al taller **GA-TL-04 —SUM—** del
repositorio [`CesarMacias007/Tarea-GA-TL-04-SUM`](https://github.com/CesarMacias007/Tarea-GA-TL-04-SUM)
para el microservicio principal `svc-incidencias` (`/api/v1/tickets`).

- **Validación del contrato OpenAPI 3.0:** abrir [Swagger Editor](https://editor.swagger.io/) e
  importar `Cesar - API REST con OpenAPI 3/docs/api/openapi.yaml` (evidencia con fecha y hora en
  `Cesar - API REST con OpenAPI 3/docs/api/evidencias/validacion-swagger-editor.jpg`).
- **Ejecución de pruebas en Postman:** importar la colección
  `Cesar - API REST con OpenAPI 3/docs/api/sgiri-tickets.postman_collection.json` y el entorno
  `Cesar - API REST con OpenAPI 3/docs/api/sgiri-local.postman_environment.json` (variables
  `base_url` = `http://localhost:8080` y `token` JWT); con el sistema levantado (`docker compose up`),
  ejecutar las peticiones contra `{{base_url}}`.
- **Compilación de documentos LaTeX:**

```bash
cd "Cesar - API REST con OpenAPI 3/docs"
pdflatex -interaction=nonstopmode GA-TL-04-diseno-api.tex
pdflatex -interaction=nonstopmode GA-TL-04-diseno-api.tex

cd sga
pdflatex -interaction=nonstopmode sga-entrega.tex
pdflatex -interaction=nonstopmode sga-entrega.tex
```

## Verificar las referencias

```bash
python docs/referencias/verificar.py
# 23/23 entradas coinciden con Crossref.
```

Cada entrada con DOI se compara contra `https://api.crossref.org/works/<DOI>`; la respuesta queda en
`docs/referencias/crossref/`. Si un dato no coincide, el script termina con código 1 y no se debe citar.

## Compilar el documento

Archivo principal: `docs/main.tex`. Bibliografía: `docs/referencias.bib` (biblatex + biber, estilo
IEEE). El PDF compilado se versiona en `docs/main.pdf`.

Dependencias: TeX Live o MiKTeX con `pdflatex`, `biber`, `babel-spanish`, `biblatex`,
`biblatex-ieee`, `csquotes`, `booktabs`, `tabularx`, `lmodern`, `microtype`, `caption`, `xcolor` y
`hyperref`.

Desde `docs/`:

```bash
pdflatex -interaction=nonstopmode -halt-on-error main.tex
biber main
pdflatex -interaction=nonstopmode -halt-on-error main.tex
pdflatex -interaction=nonstopmode -halt-on-error main.tex
```

Se compila desde cero al clonar: no hay rutas absolutas ni archivos fuera de `docs/`.

## Evidencias

- `evidencias/fotos/`: dos fotografías de la sesión de diseño, con los integrantes y la fecha visibles.
- `evidencias/capturas/`: compose saludable, contrato validado, llamada con token y llamada sin token.
- `evidencias/acta/`: acta o audio con consentimiento de la entrevista.
- `BITACORA.md`: sesiones, decisiones y problemas resueltos.

Cada captura debe mostrar el usuario en el prompt, el nombre de la máquina y la fecha y hora del
sistema en la misma imagen. No se recortan ni se editan.

## Video de presentación

**Enlace:** *(pendiente de grabación, sábado 5 de diciembre de 2026)*

Duración: 5 a 7 minutos. Cada integrante explica su parte con rostro y voz, y se muestra la prueba de
concepto desde `docker compose up`.

## Seguridad

- Ningún secreto real está en el repositorio: `.env` está en `.gitignore`, `.env.example` solo tiene
  marcadores y las claves JWT se generan en un volumen.
- El gateway valida el JWT y cada servicio vuelve a validarlo; la clave privada solo se monta en
  `svc-identidad`.
- Las contraseñas se guardan con bcrypt y los refresh tokens con SHA-256.

## Origen del proyecto

Repositorio nuevo, con historial propio de este PFC. Reutiliza de forma selectiva y atribuida piezas
del proyecto SGIRI / SGIM de Aplicaciones Web; el detalle está en
[`docs/ATRIBUCION.md`](docs/ATRIBUCION.md).
