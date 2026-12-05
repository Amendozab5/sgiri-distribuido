# `src/` — microservicios de SGIRI Distribuido (E2)

Sistema **políglota por servicio**: Java 21/Spring Boot para el núcleo transaccional y Python
3.12/FastAPI para analítica y documentos. El contrato OpenAPI y el API Gateway son el acoplamiento;
ningún servicio importa código de otro.

## Servicios

| Módulo | Lenguaje | Responsabilidad |
|---|---|---|
| `comun` | Java | Librería compartida: JWT RS256, errores `Problem`, correlación, resiliencia, eventos |
| `svc-identidad` | Java | Login, refresh, logout, usuarios y roles |
| `svc-incidencias` | Java | Ticket, estados, SLA, asignación, comentarios y consulta pública |
| `svc-directorio` | Java | Técnicos, clientes, sucursales y catálogos |
| `svc-notificaciones` | Java | Consumidor RabbitMQ, bandeja y preferencias |
| `svc-campo` | Java | Esqueleto de visitas, informe y firmas |
| `svc-inventario` | Java | Esqueleto de repuestos y movimientos |
| `svc-auditoria` | Java | Esqueleto de eventos auditados |
| `svc-analitica` | Python | Proyecciones, SLA, indicadores y reportes PDF/XLSX |
| `svc-documentos` | Python | Carga, hash, metadatos y descarga de evidencias |

El gateway está en `../gateway/` y es el único que publica el puerto 8080 al host. La librería Python
compartida está en `../py/comun/`.

## Compilar y probar

Java (JDK 21 y Maven 3.9):

```bash
mvn -DskipTests package
```

Todo el sistema, con Docker:

```bash
cp .env.example .env      # cambiar las contraseñas
docker compose up --build -d
docker compose ps
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/prueba_poc.ps1
```

Salida esperada: `19/19 comprobaciones OK en contenedores`.

## Esqueleto histórico de la E1

`servicio_incidencias/` y `servicio_tecnicos/` son los dos servicios **Python** de la entrega 1. Se
conservan como registro histórico, pero no forman parte de la E2: el compose no los usa y la E2 los
reemplaza por los servicios Java y Python de la tabla. La migración se registra en el apartado de
cambios del documento, en el ADR-006 y en la bitácora.
