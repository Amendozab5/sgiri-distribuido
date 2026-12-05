# ADR-003 — Descomposición del sistema en microservicios

- **Estado:** aceptado
- **Fecha:** 2026-12-02
- **Decisores:** Zambrano Yong Angel (Arquitecto), Mendoza Bermello Angello (Líder de Desarrollo), Macías Vásquez César (Calidad)
- **Requisitos afectados:** RF-01 a RF-12, RNF-01, RNF-06, RNF-10
- **Reemplaza parcialmente:** ADR-001 (lista de servicios de la E1)
- **Relacionado:** GA-TL-03, `docs/diagramas/C4-nivel-3-SGIRI.png`

## Contexto

La E1 definió cinco contenedores: `servicio-tecnicos`, `servicio-incidencias`,
`servicio-notificaciones`, `servicio-identidad` y el API Gateway. El taller GA-TL-03 descompuso el
monolito real de SGIRI —19 controladores y 45 tablas en el esquema `soporte`— y llegó a nueve
servicios. La E2 debe fijar esa descomposición, demostrar que cada servicio tiene un dueño de datos y
un requisito, y que ninguno sobra.

El criterio de corte no fue el tamaño del código sino cuatro preguntas por cada conjunto de datos:

1. ¿Cambia por el mismo motivo y al mismo ritmo que los demás?
2. ¿Tiene un actor principal distinto?
3. ¿Puede desplegarse y escalarse solo?
4. ¿Sus datos pueden ser consistentes dentro del servicio y eventuales fuera de él?

## Decisión

Se adoptan **nueve servicios de dominio**, cada uno con su propia base de datos y sin acceso directo
a la base de otro:

| Servicio | Área de negocio | Datos que posee | Requisito que atiende |
|---|---|---|---|
| `svc-identidad` | Quién entra | usuario, rol, credencial, refresh token, token revocado | RF-10, RNF-05 |
| `svc-incidencias` | El ticket | ticket, historial de estado, SLA, asignación, comentarios, CSAT | RF-01, RF-03, RF-05, RF-08, RF-09, RF-11 |
| `svc-campo` | La visita técnica | visita, agenda, informe, firmas | RF-04, RF-05 |
| `svc-inventario` | Los repuestos | ítem, stock, movimiento, consumo por ticket | RF-12 |
| `svc-directorio` | Los datos maestros | empresa, sucursal, cliente, técnico, catálogo, geografía | RF-02, RF-07 |
| `svc-documentos` | Las evidencias | documento, versión, hash, URL firmada | RF-06 |
| `svc-notificaciones` | El aviso | notificación web, correo, plantilla, preferencia | RF-03, RF-05, RF-09 |
| `svc-analitica` | La lectura | proyección de tickets, SLA, CSAT, mapa de calor | RF-08 |
| `svc-auditoria` | La constancia | evento auditado, línea de tiempo, exportación | RF-11 |

**RF-12** se incorpora en la E2: «Como técnico, quiero registrar los repuestos consumidos al cerrar
la visita, para que el stock refleje lo que realmente se usó». Proviene del análisis del dominio del
GA-TL-03 y se valida en la entrevista del 3/12 (pregunta P16 del guion). Si la entrevista no confirma
que el entrevistado gestiona repuestos, `svc-inventario` se retira y el C4 se regenera con ocho
servicios; la decisión se registra en este mismo ADR.

## Justificación por área de negocio

- **Identidad y directorio se separan** porque tienen distinta sensibilidad y distinto ciclo de vida:
  una credencial comprometida no debe exponer la tabla de clientes, y un cambio de tarifa no debe
  tocar las sesiones.
- **Incidencias y campo se separan** porque la mesa de ayuda y el técnico en la calle son actores
  distintos; solo campo necesita operar sin conexión (RNF-09) y su ritmo de cambio es el de la
  aplicación móvil, no el del núcleo transaccional.
- **Incidencias y notificaciones se separan** porque un proveedor de correo lento no puede arrastrar
  el alta de un ticket; es el riesgo R-03 convertido en frontera.
- **Analítica y auditoría se separan** porque son lecturas pesadas y *append-only*: no comparten el
  perfil de escritura del ticket y pueden reconstruirse desde eventos.
- **Inventario y documentos se separan** porque el stock es un recurso compartido por muchos tickets
  y los bytes de una evidencia tienen un perfil de almacenamiento distinto al de una fila.

## Alternativas descartadas

| Alternativa | Por qué no |
|---|---|
| Monolito modular con réplicas | El despliegue sigue siendo conjunto y el reporte compite por las mismas conexiones (RNF-06, RNF-10) |
| Cinco servicios de la E1 | `svc-campo` e `svc-inventario` quedaban dentro de incidencias y arrastraban su escalado y su despliegue |
| Doce servicios (separar comentarios, SLA y catálogos) | Genera servicios sin actor ni ciclo de vida propio; multiplica bases y operaciones sin beneficio medible |
| Una base con un esquema por servicio | Separa nombres, pero no recursos: el reporte sigue compitiendo con el alta (ver ADR-001 del GA-TL-03) |

## Consecuencias

**Positivas.** Cada servicio se despliega y escala solo; el radio de fallo de una base se limita a su
servicio; la analítica deja de tocar la base transaccional; la trazabilidad requisito–servicio queda
explícita.

**Negativas y cómo se asumen.** Se pierden las claves foráneas entre dominios: la integridad pasa a
ser responsabilidad de la aplicación y de las sagas. Hay nueve bases que respaldar y vigilar, lo que
se acota con Docker Compose y un *healthcheck* por contenedor. Las consultas que antes eran un `JOIN`
pasan a ser dos llamadas o una proyección local; se resuelven con copias mínimas alimentadas por
eventos y con idempotencia en los reintentos.

**Qué invalidaría la decisión.** Que la entrevista no confirme el uso de repuestos (se retira
`svc-inventario`) o que el equipo no logre levantar al menos dos servicios con su base y el gateway
antes del cierre (se degrada a cinco servicios y se registra aquí).
