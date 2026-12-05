# ADR-004 — Comunicación sincrónica y asincrónica

- **Estado:** aceptado
- **Fecha:** 2026-12-02
- **Decisores:** Zambrano Yong Angel (Arquitecto), Mendoza Bermello Angello (Líder de Desarrollo), Macías Vásquez César (Calidad)
- **Requisitos afectados:** RNF-01, RNF-02, RNF-07, RNF-09
- **Reemplaza:** ADR-002 (mecanismo de comunicación de la E1)
- **Relacionado:** ADR-003, `docs/adr/ADR-002-mecanismo-de-comunicacion.md`

## Contexto

La E1 decidió REST/JSON para las consultas y dejó abierto el uso de gRPC «en E2 entre servicios
internos». El GA-TL-03 propuso gRPC para C2, C4 y C5 y dos intermediarios: Kafka para eventos de
dominio y RabbitMQ para comandos. Al llevar el diseño a código aparecen tres hechos que obligan a
revisar esa decisión:

1. La medición de PE-U1 mostró que gRPC fue más lento que TCP con JSON en el mismo equipo (0,62 ms
   frente a 0,10 ms de mediana con 100 B); el costo de HTTP/2 y del códec desaparece frente al
   presupuesto de 300 ms, pero no hay ganancia que justifique el costo de mantener `.proto`.
2. El equipo implementa en Java/Spring Boot; generar y versionar clientes gRPC añade una herramienta
   que nadie del equipo domina y que la defensa oral tendría que explicar.
3. Las llamadas internas del alcance (validar cliente, validar técnico) son consultas simples de un
   solo recurso, no *streaming* ni contratos binarios complejos.

## Decisión

Se adopta un modelo **híbrido en dos planos**:

**Plano sincrónico.** REST/JSON en el borde y **también entre servicios**. El gateway termina TLS,
valida el JWT y reenvía la petición original; los servicios internos se llaman por HTTP con
`X-Correlation-Id`, tiempo límite de 2 s, dos reintentos solo para `GET` o para `POST` con
`Idempotency-Key`, y disyuntor de 5 fallos con 15 s de recuperación. gRPC se descarta para la E2 y
queda como opción si en la E3 alguna llamada necesita *streaming*.

**Plano asincrónico.** Dos intermediarios con responsabilidades distintas:

| Intermediario | Para qué | Canales del C4 | Garantía |
|---|---|---|---|
| RabbitMQ | Comandos y avisos con un destinatario: notificar, programar visita, enviar correo | C6, C7, C11 | Cola durable, confirmación individual, reintento con retroceso y cola de mensajes muertos |
| Kafka | Hechos de dominio que varios consumidores necesitan y que deben poder releerse: auditoría y proyecciones de analítica | C8, C9, C10 | Registro ordenado y retenido; la proyección se reconstruye releyendo |

El sobre de todo evento es el mismo, en JSON:

```json
{
  "eventId": "8f1c2a9e-0b7a-4d5e-9c1a-2b3c4d5e6f70",
  "eventType": "ticket.estado_cambiado",
  "occurredAt": "2026-12-02T15:04:05-05:00",
  "producer": "svc-incidencias",
  "version": 1,
  "data": {
    "ticketId": "7f1c2a9e-0b7a-4d5e-9c1a-2b3c4d5e6f70",
    "from": "ASIGNADO",
    "to": "EN_PROCESO",
    "actorId": "195565a0-d7fb-45d1-b647-6bda9f6c3aa2"
  }
}
```

Los eventos de RabbitMQ que implementa la POC son `ticket.creado`, `ticket.asignado` y
`ticket.estado_cambiado`; el consumidor es `svc-notificaciones`, que los escribe en su bandeja. Los
eventos de Kafka (`ticket.*`, `visita.finalizada`, `documento.cargado`) quedan definidos y el broker
aprovisionado; sus consumidores (`svc-analitica`, `svc-auditoria`) se implementan en la E3.

## Qué pasa si un consumidor está caído

- **RabbitMQ:** el mensaje se publica en un exchange `topic` durable y la cola del consumidor también
  es durable. Si `svc-notificaciones` está detenido, el mensaje queda en la cola y se entrega cuando
  el consumidor vuelve; no se pierde. Si el consumidor lo recibe y falla al procesarlo, se hace
  `nack` sin reencolado y el mensaje va a la cola de mensajes muertos `sgiri.dlx`, donde se revisa.
- **Kafka:** el evento queda en el topic con retención de siete días. Si la proyección de analítica se
  cae, al volver se pone al día releyendo desde el último *offset* confirmado; si se corrompe, se
  reconstruye desde cero sin pedirle datos a los servicios transaccionales.
- **El producto no depende del consumidor:** la respuesta al usuario se devuelve cuando la escritura
  local termina, no cuando el consumidor procesa el evento. Por eso una notificación caída no
  convierte un alta exitosa en un error.

## Alternativas descartadas

| Alternativa | Por qué no |
|---|---|
| gRPC en todo el interior | Añade `.proto`, generación de clientes y una herramienta más, sin ganancia medible frente a 300 ms de presupuesto |
| Solo Kafka | Para un aviso con un destinatario habría que implementar a mano reintentos y cola de muertos |
| Solo RabbitMQ | La auditoría y la analítica no podrían releer el pasado para reconstruir una proyección |
| Llamadas directas sin gateway | Se pierde el punto único de autenticación, cuota y correlación |

## Consecuencias

**Positivas.** Un solo estilo de contrato para el equipo (OpenAPI), depuración con `curl`, y un
camino asincrónico justificado por riesgos reales. La POC se puede demostrar sin gRPC.

**Negativas.** Hay dos intermediarios que operar; se acota a un solo *cluster* de cada uno y a los
canales declarados. La consistencia entre servicios es eventual: se acepta solo en notificaciones,
analítica y auditoría, nunca en el estado del ticket.

**Qué invalidaría la decisión.** Que en la E3 una llamada interna necesite *streaming* o un contrato
binario con validación en compilación; en ese caso se introduce gRPC solo para esa llamada y se
registra en un ADR nuevo.
