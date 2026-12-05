# Plan de implementación — TA-PFC-E2

**Proyecto:** SGIRI Distribuido — Sistema de Gestión de Incidencias
**Entrega:** TA-PFC-E2 — arquitectura de microservicios, contrato del API y estrategia de contenerización
**Cierre:** sábado 5 de diciembre de 2026, 23:59 (America/Guayaquil)
**Documento base:** `docs/main.tex` (acumulativo; la E2 agrega secciones, no reescribe la E1)
**Formativa previa:** GA-TL-03 (antes FORM-TL-02), repositorio <https://github.com/jcedenoi4/FORM-TL-02>

---

## 0. Diagnóstico de partida

La E1 se calificó con **0,0** por el criterio de piso P6: dos referencias con datos que no
correspondían a la obra real. El resto de la retroalimentación explica el mismo patrón: contenido
sin fuente verificable.

| Problema de la E1 | Efecto | Cómo se corrige en la E2 |
|---|---|---|
| Referencias con autores y páginas inventados | P6 → 0,0 para todo el equipo | `docs/referencias.bib` se comprueba con `docs/referencias/verificar.py` (23/23 con DOI OK al 2/12) |
| Sin levantamiento real | D3 = 0 y requisitos sin origen | Entrevista formal el jueves 3/12, con consentimiento y acta; si no se concreta, encuesta con respuestas crudas |
| C4 generado por IA y sin bosquejo | D2/D3 bajos | Bosquejo a mano el viernes 4/12, foto con fecha; el C4 se dibuja a partir de ese bosquejo |
| 359 desbordes de línea y 1 referencia sin resolver | D5 en nivel 1 | Compilar con `-interaction=nonstopmode` y corregir todo `Overfull \hbox` antes del cierre |
| Solo 2 días con commits y 3 integrantes | A5 bajo y requisito de 4 días incumplido | Commits los cuatro días (2, 3, 4 y 5 de diciembre), mínimo 4 por integrante |
| Esqueleto generado por un asistente | A3/A5 bajos | El código de la E2 lo escribe y lo explica el equipo; la declaración de IA dice exactamente qué se usó |

**Decisión de trabajo:** ninguna evidencia se fabrica. Ni fotos, ni capturas, ni actas, ni respuestas
de entrevista, ni commits de otra persona. Si un requisito de evidencia no se puede cumplir, se
declara en el documento y se asume la consecuencia; inventarlo lleva la entrega a cero.

---

## 1. Alcance técnico decidido

### 1.1 Arquitectura

Se continúa el diseño del **GA-TL-03**, que ya tiene C4 de nivel 3, nueve servicios, una base por
servicio y catorce canales síncronos y asíncronos:

| Servicio | Responsabilidad | Base de datos |
|---|---|---|
| `svc-identidad` | autenticación, cuentas, roles, revocación | `sgiri_identidad` |
| `svc-incidencias` | ticket, estados, SLA, asignación, CSAT | `sgiri_incidencias` |
| `svc-campo` | agenda de visitas, informe, firmas, trabajo sin conexión | `sgiri_campo` |
| `svc-inventario` | repuestos, stock, kardex | `sgiri_inventario` |
| `svc-directorio` | empresas, sucursales, clientes, empleados, catálogos | `sgiri_directorio` |
| `svc-documentos` | archivos, metadatos, URL firmadas | `sgiri_documentos` |
| `svc-notificaciones` | bandeja web y correo, reintentos | `sgiri_notificaciones` |
| `svc-analitica` | proyecciones CQRS, reportes, mapas | `sgiri_analitica` |
| `svc-auditoria` | registro inmutable de cambios | `sgiri_auditoria` |
| `gateway` | rutas, JWT, cuotas, cortocircuito | Redis (contadores) |

La revisión de la E2 debe resolver una tensión de trazabilidad: la E1 tiene **RF-01 a RF-11** y el
taller tiene **RF-01 a RF-18** con otra numeración. Se conserva la numeración de la E1 como
canónica y se añaden, solo si la entrevista los confirma, **RF-12** (consumo de repuestos) y
**RF-13** (agenda de visitas). Si la entrevista no los confirma, `svc-inventario` y `svc-campo` se
retiran o se fusionan y el C4 se regenera con 7 u 8 servicios. **Ningún servicio puede quedar sin
requisito ni ningún requisito sin servicio.**

### 1.2 Prueba de concepto (lo que debe levantar `docker compose up`)

Mínimo exigido: **gateway + dos microservicios con su base + broker**, y **un endpoint del contrato
respondiendo a través del gateway con JWT**.

Alcance comprometido:

- `gateway` con rutas, validación JWT, límite de solicitudes y respuesta 503 ante servicio caído.
- `svc-identidad` con PostgreSQL y `POST /api/v1/auth/login` que emite el JWT.
- `svc-incidencias` con PostgreSQL y `GET /api/v1/tickets/{id}` protegido.
- `svc-directorio` con PostgreSQL, consultado por incidencias para resolver el técnico.
- RabbitMQ con un evento `ticket.creado` publicado y consumido por `svc-notificaciones`.
- Los servicios restantes se declaran en `docker-compose.yml` con su healthcheck; si no alcanza el
  tiempo, se marcan con `profiles` y se explica en el documento por qué no están en el camino de la
  demostración.

### 1.3 Stack

Java 21/Spring Boot 3.5 para el núcleo (gateway, identidad, incidencias, directorio, notificaciones y
esqueletos de soporte) y Python 3.12/FastAPI para analítica y documentos. Java usa Spring Data JPA,
Spring AMQP y JJWT; Python usa FastAPI, SQLAlchemy y PyJWT. PostgreSQL 16 + RabbitMQ 3.13 + Redis 7.
Un `Dockerfile` multi-stage por servicio (Java: Maven + JRE 21; Python: `pip wheel` + `python:3.12-slim`).
El gateway se implementa con Spring Boot y `java.net.http.HttpClient`. Nada de secretos en el
repositorio: todo por variables de entorno y `.env.example` sin valores reales.

---

## 2. Ruta crítica

Solo quedan **cuatro días de calendario** y el requisito de trabajo en **cuatro días distintos**
obliga a que hoy mismo haya commits de los tres integrantes. Si hoy no commitan los tres, el
requisito ya no se puede cumplir.

### Miércoles 2 de diciembre (hoy)

| Hora | Quién | Acción | Terminado cuando |
|---|---|---|---|
| 20:00 | Angello | Commit del plan E2 y de las referencias verificadas | `git log` muestra 2 commits de hoy |
| 20:00 | Angel y César | Primer commit de E2 (aunque sea una línea): rama `docs/e2-<nombre>` | Cada uno tiene 1 commit hoy |
| 21:00 | Angello | Confirmar por escrito la entrega de GA-TL-03 en el SGA y guardar captura | `evidencias/acta/2026-12-02_ga-tl-03.png` |
| 21:30 | Angel | Agendar la entrevista del jueves con su contacto y enviar consentimiento + guion | Fecha y hora confirmadas por el entrevistado |
| 22:00 | Angel | Crear los issues de E2 en GitHub Projects y asignarlos | Issues #… con criterio de aceptación |
| 23:00 | Los tres | Revisar que el `.bib` compile y que el PDF siga compilando | `docs/main.pdf` regenerado |

### Jueves 3 de diciembre

| Hora | Quién | Acción | Terminado cuando |
|---|---|---|---|
| 10:00 | César | Publicar la encuesta (respaldo) y empezar a recolectar | Enlace activo |
| 18:00 | Los tres | **Entrevista formal** (40–50 min), con consentimiento grabado | Audio guardado en `evidencias/acta/` |
| 19:00 | César | Vaciar respuestas al acta y firmarla ese mismo día | Acta firmada o audio + transcripción |
| 19:00 | Angel | Actualizar requisitos con citas `[Acta, P#]`; decidir si entran RF-12 y RF-13 | Requisitos con origen real |
| 20:00 | Angello | Servicios `identidad`, `incidencias`, `directorio` + `docker-compose.yml` | `docker compose up` levanta los tres |
| 22:00 | Los tres | Segundo commit del día | 3 commits nuevos por integrante acumulados |

### Viernes 4 de diciembre (sesión presencial)

| Hora | Quién | Acción | Terminado cuando |
|---|---|---|---|
| 09:00 | Los tres | **Sesión de diseño**: bosquejo a mano del C4 o de las rutas del gateway | Foto 1: equipo trabajando, fecha visible |
| 10:00 | Los tres | Foto 2: equipo con el bosquejo en la mano, fecha visible | `evidencias/fotos/2026-12-04_*.jpg` |
| 11:00 | Angello | `docker compose up` completo y deja la terminal con `docker compose ps` | Contenedores arriba |
| 11:30 | César | Captura de contenedores en estado saludable | `evidencias/capturas/e2-01-compose.png` |
| 12:00 | César | Validación de `openapi.yaml` en Swagger Editor + captura sin errores | `evidencias/capturas/e2-02-openapi.png` |
| 13:00 | Angello y César | Llamada con token (200) y sin token (401); César toma las capturas | `e2-03-token.png`, `e2-04-sin-token.png` |
| 15:00 | Angel | Integrar secciones al `.tex` y compilar | `main.pdf` con las secciones nuevas |
| 16:30 | Los tres | Revisar el guion del video y repartir las partes | Guion acordado |
| 20:00 | Los tres | Tercer commit del día + cerrar issues | 3 commits más por integrante |

### Sábado 5 de diciembre

| Hora | Quién | Acción | Terminado cuando |
|---|---|---|---|
| 09:00 | Angel | Compilar desde un clon limpio (pdflatex → biber → pdflatex ×2) | 0 errores, 0 referencias sin resolver |
| 10:00 | César | Revisar matriz de trazabilidad contra OpenAPI y C4 | Cada RF con servicio y endpoint |
| 11:00 | Angello | Verificar `docker compose up` desde cero en otra carpeta | Levanta y responde |
| 12:00 | Angel | PDF de **una página** para el SGA con la URL completa en una línea | `docs/sga.pdf` de 1 página |
| 14:00 | Los tres | Últimos commits, issues cerrados, tabla de aportes con enlaces | Tablero en «Hecho» |
| 15:00 | Los tres | **Grabar el video** de 5–7 min, cada uno su parte, con la POC en vivo | Enlace de YouTube en `README.md` |
| 18:00 | Angello | Subir el PDF al SGA y verificar el enlace | Captura de la confirmación |
| 22:00 | — | Congelar el repositorio | Nada después de las 23:59 |

---

## 3. Reparto por rol

| Integrante | Rol | Responsabilidad en la E2 | Entregables |
|---|---|---|---|
| Angel Daniel Zambrano Yong | Arquitecto y Documentación | C4 nivel 3 dibujado desde su bosquejo, justificación de la descomposición y de la base por servicio, ADR-003/004/005, registro de cambios, matriz de trazabilidad, CAP/PACELC y riesgos, integración del `.tex`, BITACORA, entrevista de levantamiento y PDF del SGA | `docs/secciones/08-*.tex` a `18-*.tex`, `docs/adr/ADR-003..005`, `docs/main.pdf`, `docs/sga.pdf` |
| Angello Agustín Mendoza Bermello | Líder de Desarrollo | Dockerfile multi-stage por servicio, `docker-compose.yml`, gateway con rutas/JWT/límite de solicitudes, `.env.example`, código de los servicios de la POC y prueba de concepto | `src/*`, `gateway/*`, `docker-compose.yml`, `.env.example` |
| César Abraham Macías Vásquez | Responsable de Calidad | Validación del `openapi.yaml` en Swagger Editor, colección de Postman, las 4 capturas, referencias de la E1 corregidas más 4 nuevas, y resiliencia (timeouts, reintentos y disyuntor) | `api/openapi.yaml` (validación), `evidencias/capturas/e2-*`, `docs/referencias/`, `docs/secciones/15` |

El contrato OpenAPI se reparte entre los tres: **cada integrante escribe al menos dos endpoints y los
confirma con su propia cuenta**. La propuesta de reparto es: Angello, `POST /tickets` y
`POST /tickets/{id}/assign`; César, `GET /analytics/sla` y `GET /reports/sla`; Angel,
`GET /technicians` y `GET /clients`. El archivo se integra una vez y cada uno revisa, corrige y
commitea su parte.

Este reparto es el que el equipo acordó el 1 de diciembre (BITACORA #8). El plan no lo cambia; solo
lo traduce a fechas y a criterios de terminado.

### 3.1 Traspaso de borradores y autoría

Hay material redactado como apoyo que **no debe confirmarse con la cuenta equivocada**. La tabla dice
quién es el dueño y qué tiene que hacer antes de commitear.

| Artefacto | Dueño | Estado | Acción antes de commitear |
|---|---|---|---|
| `docs/adr/ADR-003..005` | Angel | Borrador de apoyo | Revisar, corregir y reescribir con su criterio; declarar la asistencia de IA |
| `docs/secciones/08..14, 16..18, 21` | Angel | Borrador de apoyo | Ídem; el C4 y el bosquejo son suyos |
| `docs/secciones/15` (resiliencia) | César | Borrador de apoyo | Revisar los valores y las tablas; commitear con su cuenta |
| `docs/referencias.bib` y `docs/referencias/` | César | Ya tiene commits propios (7112f4c, c53b5db, e5c4403) | El verificador `verificar.py` es una herramienta de apoyo, no un aporte suyo |
| `api/openapi.yaml` | Los tres | Contrato completo redactado como borrador | Cada uno reescribe y confirma al menos dos endpoints con su cuenta |
| `src/*`, `gateway/*`, `docker-compose.yml`, `.env.example` | Angello | Implementado y probado en local | Commitear y grabar la POC |
| `docs/secciones/19` (POC) | Angello | Borrador con resultados locales | Agregar las capturas de César y el resultado de `docker compose up` |
| `docs/diagramas/C4-nivel-3-SGIRI.*` | Angel | Proviene del GA-TL-03 de Angello | **No presentarlo como dibujado por Angel**: o Angel lo redibuja desde su bosquejo, o el equipo lo atribuye a Angello en la portada y en la tabla de aportes |

La regla de la E1 se mantiene: nada generado por IA se presenta como propio. Todo lo que se use se
declara en la sección de IA, con la herramienta, para qué se usó y cómo se verificó. Cada integrante
debe poder explicar su parte en la verificación oral, incluido el endpoint que agregó al contrato.

La tabla de aportes se llena con enlaces reales a commits e issues. No se escribe un aporte que no
tenga un commit o un issue verificable.

---

## 4. Entregables y estructura

```
/api/openapi.yaml                  contrato OpenAPI 3.1 validado
/gateway/                          código y Dockerfile del API Gateway
/src/<servicio>/                   código y Dockerfile de cada microservicio
/docker-compose.yml                todos los servicios, bases, gateway y brokers
/.env.example                      variables sin valores reales
/docs/main.tex                     documento acumulativo
/docs/secciones/08..14             secciones nuevas de la E2
/docs/adr/ADR-003..005             descomposición, comunicación, contenedores
/docs/diagramas/                   C4 nivel 3 editable y exportado
/docs/referencias/                 verificar.py, caché de Crossref y README
/docs/sga.tex, sga.pdf             PDF de una página para el SGA
/evidencias/fotos/                 2 fotos de la sesión con fecha
/evidencias/capturas/              4 capturas de ejecución
/evidencias/acta/                  acta o audio de la entrevista
/README.md                         cómo levantar, video, cómo compilar
/BITACORA.md                       sesiones del 2 al 5 de diciembre
```

---

## 5. Documento: secciones nuevas y presupuesto de páginas

| # | Sección | Páginas | Responsable |
|---|---|---|---|
| 08 | Registro de cambios respecto de la E1 | 2 | Angel |
| 09 | Arquitectura de microservicios (C4 L3, descomposición, una base por servicio) | 4 | Angel |
| 10 | API Gateway (rutas, JWT, límites, errores) | 2 | Angello |
| 11 | Contrato del API (reglas, 3 endpoints representativos) | 4 | César |
| 12 | Comunicación asincrónica (eventos, esquemas, consumidor caído) | 3 | Angello |
| 13 | Seguridad entre servicios (emisión, verificación, renovación, secretos) | 2 | Angel |
| 14 | Estrategia de contenerización | 4 | Angello |
| 15 | Resiliencia (timeouts, reintentos, circuit breaker, qué ve el usuario) | 2 | César |
| 16 | Matriz de trazabilidad | 2 | César |
| 17 | CAP/PACELC y riesgos actualizados | 3 | Angel |
| 18 | ADR-003, ADR-004 y ADR-005 | 1 (resumen) | Angel |
| 19 | Prueba de concepto funcional | 3 | Angello |
| 20 | Aportes y declaración de IA | 2 | Los tres |
| — | Anexos: acta, evidencias, verificación de referencias | 3 | César |

Total previsto: **35 páginas nuevas**; el mínimo es 10. Si el tiempo aprieta, se recorta el anexo,
nunca la matriz de trazabilidad ni el contrato.

---

## 6. Evidencias: qué se fotografía y qué no se toca

### 6.1 Fotos de sesión (viernes 4/12)

1. **Foto de equipo trabajando** con los tres integrantes y la fecha visible. La fecha se logra
   incluyendo en el encuadre la pantalla del computador con la barra del sistema, o un reloj, o el
   celular mostrando la fecha. No se agrega la fecha después con un editor.
2. **Foto del bosquejo a mano** de la descomposición en servicios o de las rutas del gateway, con
   al menos dos integrantes sosteniéndolo y la fecha visible.

### 6.2 Capturas de ejecución (mínimo 4)

Cada captura debe mostrar, en la misma imagen: **usuario en el prompt**, **nombre de la máquina**,
**fecha y hora del sistema**. En PowerShell:

```powershell
$Prompt = "$env:USERNAME@$env:COMPUTERNAME $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss') PS> "
```

| # | Captura | Qué debe verse |
|---|---|---|
| 1 | `docker compose up` | Todos los contenedores en `healthy`; `docker compose ps` completo |
| 2 | Validación del contrato | Swagger Editor sin errores, o `openapi-spec-validator` con «0 errors» |
| 3 | Llamada con token | `curl` con `Authorization: Bearer …` y respuesta `200` con datos |
| 4 | Llamada sin token | `curl` sin cabecera y respuesta `401` con el error del contrato |

**Prohibido:** recortar la barra del sistema, cambiar la fecha, pegar respuestas de otra sesión,
usar capturas de la E1 como si fueran de la E2.

### 6.3 Video (sábado 5/12)

5 a 7 minutos, los tres con rostro y voz. Guion: 1 min de contexto, 1 min de arquitectura (Angel),
2 min del contrato y la trazabilidad (César), 2 min de la POC desde `docker compose up` (Angello),
30 s de cierre. Se sube a YouTube como «no listado» y el enlace va en el `README.md`.

### 6.4 Commits e issues

- **Cuatro días distintos:** 2, 3, 4 y 5 de diciembre. Hoy es el día 1; si un integrante no commitea
  hoy, el requisito de cuatro días queda incumplido para él.
- **Mínimo 4 commits significativos por integrante**, con mensaje descriptivo y sin agrupar todo en
  un solo commit final.
- **Issues asignados y cerrados** en GitHub Projects, uno por entregable, con criterio de aceptación.

Plan mínimo de commits por integrante:

| Día | Angel | Angello | César |
|---|---|---|---|
| 2/12 | Sección de cambios (borrador) | Plan E2 + referencias verificadas | Issues y guion de entrevista actualizado |
| 3/12 | Requisitos con acta y CAP/PACELC | Servicios + compose | Acta y contrato OpenAPI inicial |
| 4/12 | C4 y ADR-003/004/005 | POC, capturas y video | Trazabilidad y validación del contrato |
| 5/12 | Compilación limpia y PDF del SGA | Verificación desde cero | Revisión final y referencias |

---

## 7. Verificación de cierre (checklist del sábado)

- [ ] `docs/main.pdf` compila desde un clon limpio con `pdflatex → biber → pdflatex → pdflatex`.
- [ ] Cero `Overfull \hbox` y cero referencias sin resolver en `main.log`.
- [ ] `api/openapi.yaml` valida sin errores y coincide con lo que responde la POC.
- [ ] `docker compose up` levanta gateway, dos servicios con base y broker; el README lo reproduce.
- [ ] `GET /api/v1/tickets/1` con token responde 200 a través del gateway; sin token responde 401.
- [ ] Las 4 capturas muestran usuario, máquina, fecha y hora.
- [ ] Las 2 fotos muestran integrantes y fecha; una tiene el bosquejo a mano.
- [ ] Cada RF de la E1 aparece en la matriz con servicio y endpoint o evento.
- [ ] Cada servicio de la arquitectura aparece en la matriz con al menos un RF.
- [ ] `python docs/referencias/verificar.py` termina con 0 fallas y ≥12 referencias citadas.
- [ ] Al menos 6 artículos de revista indexada con DOI de los últimos cinco años.
- [ ] `BITACORA.md` tiene las sesiones del 2 al 5 de diciembre.
- [ ] `README.md` tiene el enlace del video y las instrucciones de compilación y de ejecución.
- [ ] `docs/sga.pdf` es de una página y la URL completa cabe en una línea.
- [ ] No hay contraseñas, tokens ni claves reales en el repositorio (solo `.env.example`).
- [ ] El repositorio es público y el PDF del SGA está subido antes de las 23:59.

---

## 8. Riesgos del plan

| Riesgo | Señal temprana | Plan B |
|---|---|---|
| No se concreta la entrevista | Jueves 12:00 sin confirmación | Encuesta con ≥15 respuestas y acta que declare el motivo; se citan `[Encuesta, ítem #]` |
| Los tres no commitean hoy | 23:00 con menos de 3 commits del día | Se registra el hecho y se recupera con dos commits diarios; el requisito de 4 días ya no se recupera |
| `docker compose up` no levanta en la máquina de otro | Falla el sábado al clonar | Se reduce la POC al mínimo (gateway + 2 servicios + 1 base + broker) y se documenta |
| El video se graba mal o tarde | Sábado 14:00 sin video | Se graba el sábado a las 15:00; el enlace se sube antes de las 18:00 |
| La compilación arrastra desbordes | `main.log` con `Overfull` el sábado | Se corrige tabla por tabla; se sacrifica el anexo largo, no la matriz |
| Se descubre una referencia mala al final | El verificador falla | Se elimina la referencia y se cita otra ya verificada; nunca se “arregla” el dato a mano |

---

## 9. Comandos de referencia

```bash
# Documento (desde docs/)
pdflatex -interaction=nonstopmode -halt-on-error main.tex
biber main
pdflatex -interaction=nonstopmode -halt-on-error main.tex
pdflatex -interaction=nonstopmode -halt-on-error main.tex

# Referencias
python docs/referencias/verificar.py

# Contrato
python -m pip install openapi-spec-validator
python -m openapi_spec_validator api/openapi.yaml

# POC
docker compose --env-file .env up -d --build
docker compose ps
curl -i -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"agente01","password":"<DEMO>"}'
curl -i http://localhost:8080/api/v1/tickets/1 \
  -H "Authorization: Bearer <TOKEN>"
curl -i http://localhost:8080/api/v1/tickets/1
```
