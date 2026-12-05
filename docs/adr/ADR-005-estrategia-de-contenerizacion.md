# ADR-005 — Estrategia de contenerización

- **Estado:** aceptado
- **Fecha:** 2026-12-02
- **Decisores:** Zambrano Yong Angel (Arquitecto), Mendoza Bermello Angello (Líder de Desarrollo), Macías Vásquez César (Calidad)
- **Requisitos afectados:** RNF-01, RNF-06, RNF-08, RNF-10
- **Relacionado:** ADR-003, ADR-004, `docker-compose.yml`, `src/*/Dockerfile`, `gateway/Dockerfile`

## Contexto

La E2 debe demostrar que el diseño es ejecutable en una máquina de estudiante, sin depender de un
clúster ni de un registro de imágenes. El equipo trabaja en Windows con Docker Desktop y dispone de
un solo equipo para la demostración. La estrategia tiene que cumplir cuatro cosas: reproducir el
sistema desde un clon, aislar los servicios en la red, no publicar secretos y permitir que la POC
levante gateway, dos servicios con su base y los brokers.

## Decisión

**Una imagen por servicio, construida en dos etapas.** Cada `src/<servicio>/Dockerfile` compila el
reactor Maven en una etapa `builder` (`mvn -pl <servicio> -am package`) y copia el `.jar` a una etapa
`runtime` sobre `eclipse-temurin:21-jre-alpine`, sin Maven ni código fuente. El proceso corre con un
usuario `app` sin privilegios. El gateway usa su propio `Dockerfile` con contexto en la raíz para
depender de `src/comun`.

**Un `docker-compose.yml` con todos los contenedores.** El archivo declara 20 definiciones: 9 servicios
de dominio, 6 bases PostgreSQL (4 del núcleo Java y 2 de los servicios Python), el gateway, RabbitMQ,
Kafka, Redis y el generador de claves. Los tres esqueletos Java (campo, inventario y auditoría) no
tienen persistencia en la E2; su base se implementa en la E3. Analítica y documentos son servicios
Python completos con su propia base. Todos tienen *healthcheck* salvo el generador, que termina y se
considera completado. La POC se levanta con
`docker compose up --build`.

**Redes.** Dos redes: `borde` (solo el gateway) e `interno` (`internal: true`, con servicios, bases y
brokers). Ningún servicio de dominio publica puertos al host; el único puerto publicado es el 8080 del
gateway. Así se cumple la lección del caso X: solo el borde queda expuesto.

**Volúmenes.** Uno por base (`pg-*`), uno para RabbitMQ, uno para Kafka, uno para Redis y uno para las
evidencias (`uploads`). Las claves JWT se separan en dos volúmenes: `jwt-public` se monta en todos los
servicios y el gateway; `jwt-private` solo en `svc-identidad`. Ninguna clave se versiona.

**Variables de entorno.** Todo lo configurable llega por entorno. `.env.example` documenta las claves
sin valores reales y `.env` está en `.gitignore`. Las contraseñas de PostgreSQL y RabbitMQ se exigen
con `${VAR:?mensaje}`, de modo que el sistema no arranca con valores por defecto.

**Orden de arranque.** `claves` genera el par RS256 → las bases quedan saludables → arrancan los
servicios → el gateway espera a que los nueve estén saludables y a que Redis responda. Las
dependencias se declaran con `depends_on: condition: service_healthy` y
`service_completed_successfully`, no con `sleep`.

| Contenedor | Puerto interno | Healthcheck | Depende de |
|---|---|---|---|
| `claves` | — | termina con código 0 | — |
| `db-*` (9) | 5432 | `pg_isready` | — |
| `rabbitmq` | 5672 | `rabbitmq-diagnostics ping` | — |
| `kafka` | 9092 | `kafka-topics --list` | — |
| `redis` | 6379 | `redis-cli ping` | — |
| `svc-identidad` | 8000 | `GET /health` | `db-identidad`, `claves` |
| `svc-directorio` | 8000 | `GET /health` | `db-directorio`, `claves` |
| `svc-incidencias` | 8000 | `GET /health` | `db-incidencias`, `svc-directorio`, `rabbitmq`, `claves` |
| `svc-notificaciones` | 8000 | `GET /health` | `db-notificaciones`, `rabbitmq`, `claves` |
| `svc-campo` | 8000 | `GET /health` | `db-campo`, `claves` |
| `svc-inventario` | 8000 | `GET /health` | `db-inventario`, `claves` |
| `svc-documentos` | 8000 | `GET /health` | `db-documentos`, `claves` |
| `svc-analitica` | 8000 | `GET /health` | `db-analitica`, `claves` |
| `svc-auditoria` | 8000 | `GET /health` | `db-auditoria`, `claves` |
| `gateway` | 8080 | `GET /health` | los 9 servicios y `redis` |

## Alternativas descartadas

| Alternativa | Por qué no |
|---|---|
| Un solo contenedor con todos los servicios | Reproduce el monolito y no demuestra despliegue independiente |
| Kubernetes | Excede el alcance académico y el equipo no podría explicarlo en la defensa |
| Máquinas virtuales | No son reproducibles desde un clon y pesan más que las imágenes |
| Una base compartida con un esquema por servicio | Acopla recursos y contradice el ADR-003 |

## Consecuencias

**Positivas.** El sistema se levanta desde un clon con dos comandos; cada servicio se puede reconstruir
solo (`docker compose build svc-incidencias`); la red interna reduce la superficie expuesta; el
`healthcheck` convierte el orden de arranque en una condición verificable y no en una esperanza.

**Negativas.** La primera construcción descarga dependencias y tarda varios minutos; 23 contenedores
consumen memoria y el equipo debe cerrar otras aplicaciones. Se asume: la demostración se hace en un
equipo con al menos 8 GB disponibles y el README indica cómo levantar solo el núcleo
(`docker compose up gateway svc-identidad svc-incidencias db-identidad db-incidencias rabbitmq claves`).

**Qué invalidaría la decisión.** Que la construcción no quepa en el equipo de la demostración; en ese
caso se reduce el perfil a los cinco contenedores del núcleo y se documenta en este ADR.
