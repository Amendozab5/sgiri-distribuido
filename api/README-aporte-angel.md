# GA-TL-04: aporte de Angel Zambrano al contrato OpenAPI

Taller de diseño y documentación del API REST con OpenAPI 3 (Aplicaciones Distribuidas, 7.º B).
El contrato del equipo está en `api/openapi.yaml`. Este archivo resume lo que hice yo en él.

## Lo que hice

1. Revisé el contrato y vi que ningún endpoint tenía la respuesta 500, que el taller pide en todos.
2. Agregué una respuesta reutilizable `InternalError` en `components/responses`, con el mismo
   formato de error que usa el resto del contrato (`Problem`, `application/problem+json`).
3. Puse esa respuesta 500 en los 11 endpoints de incidencias: `/tickets`, `/tickets/{ticketId}`,
   asignar, cambiar estado, calificar, historial, comentarios y la consulta pública por número.
4. El contrato quedó válido después de los cambios.

## Commits

- [`b1fffd6`](https://github.com/Amendozab5/sgiri-distribuido/commit/b1fffd6) Agregar respuesta 500 reutilizable al contrato OpenAPI
- [`8c7c3fa`](https://github.com/Amendozab5/sgiri-distribuido/commit/8c7c3fa) Aplicar respuesta 500 a los endpoints de incidencias

## Relación con el C4 nivel 3

Los endpoints de incidencias son los que atiende el controlador REST del diagrama
`docs/diagramas/C4-nivel-3-SGIRI.png`, que hice a partir de mi bosquejo
`evidencias/bosquejo-c4-nivel3.jpeg`.

## Declaración de uso de IA

Usé Claude (Anthropic) para redactar el bloque YAML de la respuesta 500 y aplicarlo a los endpoints
de incidencias, y para validar el archivo. Yo revisé el contrato, decidí qué faltaba, comprobé el
resultado y lo subí con mis commits.
