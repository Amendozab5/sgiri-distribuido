# Acta de entrevista de levantamiento: SGIRI

| Dato | Detalle |
|---|---|
| Fecha | 6 de diciembre de 2026 |
| Lugar | Local de SM Soluciones Informáticas, calle Salomón Gómez, cerca de Estenio Burgos, San Carlos, Quevedo (en persona) |
| Entrevistador | Angel Daniel Zambrano Yong (equipo MMZ) |
| Entrevistado | Adrián Cruz Zambrano, socio y técnico de SM Soluciones Informáticas. Es técnico empírico: aprendió el oficio trabajando en el negocio y no tiene título universitario |
| Negocio | SM Soluciones Informáticas, proveedor de internet en la parroquia San Carlos, con unos 5 años de funcionamiento y local propio |
| Evidencia | Audio de la entrevista, foto de la reunión y copia firmada (cédula y teléfono redactados) en `evidencias/acta/` |

## Respuestas

**1. Qué hace el negocio y cuántos clientes tiene.**
Da soluciones informáticas y soporte técnico de red, y vende internet con marca propia. Tiene unos 50 clientes fijos, solo en San Carlos. Quieren invertir en servidores antes de crecer.

**2. Cuántos técnicos hay y en qué se especializan.**
Son 2 técnicos, el entrevistado y su socio. Los dos saben lo mismo (routers, cambio de fibra, telemática en general). No hay especialidades.

**3. Cómo se enteran de que un cliente se quedó sin internet.**
Los clientes avisan por WhatsApp o llamando al número de la empresa. El caso más común es el corte de luz: prenden un generador para mantener el servicio y la caída suele durar unos 10 minutos. En esos casos se quedan sin internet unos 5 clientes.

**4. Cómo deciden qué técnico va.**
Por quién está libre y quién está más cerca de la zona en ese momento. No por especialidad.

**5. Cómo sabe el cliente que su reclamo avanza o se resolvió.**
El cliente llama, el técnico va y el caso se cierra cuando el cliente confirma que ya tiene internet. El horario de atención termina a las 8 de la noche, aunque a veces han ido de madrugada.

**6. Cuántos reclamos reciben.**
En una semana normal, unos 10, casi todos de internet lento. La causa suele ser un plan bajo para muchos usuarios en la misma casa, y se resuelve ofreciendo un plan mayor. Los días malos son los de cortes de luz: los mensajes llegan todos juntos cuando vuelve la señal.

**7. Qué es lo que más se complica.**
Organizarse cuando llegan muchos reclamos a la vez de varios sectores de San Carlos, siendo solo 2 técnicos. No saben por dónde empezar.

**8. Si llevan registro.**
Sí, en un Excel, junto con la contabilidad. No tienen sistema.

**9. Qué debería hacer primero un sistema.**
Mostrar en qué zonas de San Carlos hay más problemas o peor cobertura, para decidir dónde invertir y dónde se puede dar servicio.

**10. Qué no debería pasar nunca.**
Descuidar la atención al cliente. Con pocos clientes, perder a uno pesa mucho. Entre técnicos no ven problemas de acceso a datos.

## Hallazgos para los requisitos

- La asignación de técnico debe considerar disponibilidad y cercanía a la zona. La especialidad no aplica en este negocio (revisar RF-02).
- Hace falta registrar la zona o sector de cada incidencia y ver un resumen por zona (respuesta 9).
- Un corte de luz genera muchos reclamos juntos del mismo problema; conviene poder agruparlos (respuestas 3, 6 y 7).
- El cierre de una incidencia depende de la confirmación del cliente (respuesta 5).
- El canal real de entrada hoy es WhatsApp y llamada (respuesta 3).
- Hay un horario de atención hasta las 20:00 (respuesta 5).

## Firma

La copia firmada, con cédula y teléfono redactados, está en
`evidencias/acta/acta-entrevista-2026-12-06-firmada-redactada.pdf`. El original firmado se entrega al
docente y no se versiona. La conversación de firma está en
`evidencias/acta/2026-12-06_whatsapp-firma.png`.
