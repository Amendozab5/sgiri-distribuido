# ADR-006 — Poliglotía por servicio

- **Estado:** aceptado
- **Fecha:** 2026-12-02
- **Decisores:** Zambrano Yong Angel (Arquitecto), Mendoza Bermello Angello (Líder de Desarrollo), Macías Vásquez César (Calidad)
- **Requisitos afectados:** RNF-06, RNF-07, RNF-10
- **Relacionado:** ADR-003, ADR-004, ADR-005

## Contexto

SGIRI está construido en Java/Spring Boot y el equipo lo conoce. La analítica necesita leer y
transformar datos, generar reportes PDF/XLSX y mantener proyecciones; los documentos necesitan
procesar archivos, calcular hashes y servir descargas. Esas dos cargas se resuelven con menos código
en Python, y el contrato OpenAPI ya desacopla a los clientes del lenguaje del servicio.

La pregunta no es «qué lenguaje es mejor», sino «qué lenguaje conviene a cada servicio sin romper el
contrato ni duplicar la operación».

## Decisión

El sistema es **políglota por servicio**:

| Servicio | Lenguaje | Razón |
|---|---|---|
| API Gateway | Java 21 / Spring Boot | Validación JWT, cuota, disyuntor y proxy con el mismo stack del núcleo |
| `svc-identidad` | Java 21 / Spring Boot | Transacciones, JPA y Spring Security Crypto |
| `svc-incidencias` | Java 21 / Spring Boot | Estado del ticket, JPA, transacciones y Spring AMQP |
| `svc-directorio` | Java 21 / Spring Boot | Datos maestros y JPA |
| `svc-notificaciones` | Java 21 / Spring Boot | Consumidor RabbitMQ y JPA |
| `svc-campo` | Java 21 / Spring Boot | Esqueleto JVM para la E3 |
| `svc-inventario` | Java 21 / Spring Boot | Esqueleto JVM para la E3 |
| `svc-auditoria` | Java 21 / Spring Boot | Esqueleto JVM para la E3 |
| `svc-analitica` | Python 3.12 / FastAPI | Proyecciones, reportes y PDF/XLSX con `openpyxl` |
| `svc-documentos` | Python 3.12 / FastAPI | Carga, hash, metadatos y descarga de archivos |

**El contrato es el acoplamiento.** Todos los servicios publican el mismo `api/openapi.yaml`, hablan
REST/JSON en el borde y se comunican por HTTP o RabbitMQ; el gateway no sabe en qué lenguaje está el
servicio. Cada uno tiene su `Dockerfile` multi-stage, su base y su `healthcheck`.

Kotlin se evaluó y queda como opción para un servicio de soporte en la E3. No se adopta ahora porque
añadir una tercera cadena de build (Kotlin/Maven) al periodo de cierre aumenta el riesgo sin aportar
una capacidad que la E2 necesite.

## Alternativas descartadas

| Alternativa | Por qué no |
|---|---|
| Todo en Java | Analítica y documentos exigirían más código y librerías; se pierde la ventaja de Python para datos y archivos |
| Todo en Python | Inconsistente con SGIRI, más débil en transacciones/JPA y obliga a reescribir el núcleo ya probado |
| Kotlin en todo el núcleo | Migración grande y sin tiempo para el cierre; el equipo no lo domina |
| Un servicio políglota sin contrato | El cliente tendría que conocer cada lenguaje; se pierde el punto único de entrada |

## Consecuencias

**Positivas.** Cada servicio usa la herramienta adecuada; el contrato permite reescribir un servicio
sin tocar a los demás; la analítica y los documentos se implementan con menos código; la defensa oral
puede explicar por qué el borde es uniforme y el interior diverso.

**Negativas y cómo se asumen.** Hay dos cadenas de build (Maven y pip) y dos imágenes base; el compose
y el README documentan ambas. El equipo debe conocer las dos; se acota a dos servicios Python y se
mantiene el núcleo en Java. La observabilidad es común (`X-Correlation-Id` y `Problem`).

**Qué invalidaría la decisión.** Que el equipo no pueda mantener las dos cadenas o que un servicio
Python necesite una transacción distribuida con el núcleo; en ese caso se migra ese servicio a Java y
se registra en un ADR nuevo.
