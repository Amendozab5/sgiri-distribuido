# Verificación de referencias

Regla del curso: **una sola referencia cuyos datos no correspondan a la obra real anula la
entrega**. La E1 se calificó con cero precisamente por eso. Aquí no se transcribe ningún dato a
mano: cada entrada con DOI se genera o se comprueba contra la respuesta de Crossref, y esa respuesta
queda versionada.

## Estado al 2 de diciembre de 2026

| Comprobación | Requisito | Estado |
|---|---|---|
| Referencias totales | ≥ 12 | **24** |
| Entradas con DOI verificadas contra Crossref | 100 % | **23/23** |
| Artículos de revista indexada con DOI | ≥ 6 | **19** |
| Referencias de los últimos cinco años (2021–2026) | ≥ 4 nuevas; total ≥ 12 | **21** |

## Cómo se comprueba

```bash
python docs/referencias/verificar.py             # usa la caché versionada
python docs/referencias/verificar.py --refrescar # vuelve a consultar Crossref
python docs/referencias/verificar.py --bib otra.bib
```

Para cada entrada con campo `doi`, el script consulta
`https://api.crossref.org/works/<DOI>` (o lee la caché de `crossref/`) y compara **título, primer
autor, año, volumen, número, páginas y revista/libro**. Si algo difiere, termina con código 1 y
muestra la diferencia. Salida esperada: `23/23 entradas coinciden con Crossref.`

El año se acepta si coincide con cualquiera de las fechas que publica Crossref (`issued`,
`published-print`, `published-online`), porque un artículo puede salir en línea un año y en el
número impreso al siguiente.

## Cómo se generó

1. Cada obra se consultó en Crossref y la respuesta completa se guardó en
   `crossref/<DOI>.json` (caché que usa el verificador) y, para las entradas del equipo, también en
   `<clave>.json`.
2. Los campos del `.bib` salen de esa respuesta; no se copian de otra cita ni de un resumen.
3. Cualquier referencia nueva debe añadirse al `.bib` y volver a pasar por el verificador **antes**
   de citarla en el documento.

## Entradas

| Clave | Obra | Revista / congreso | Año | DOI |
|---|---|---|---|---|
| `fastly2021` | Summary of the June 8, 2021 Outage | Informe oficial de Fastly | 2021 | — (URL) |
| `alhawari2021` | A machine learning based help desk system for IT service management | Journal of King Saud University – Computer and Information Sciences | 2021 | 10.1016/j.jksuci.2019.04.001 |
| `helland2021` | Don't Get Stuck in the “Con” Game | Queue | 2021 | 10.1145/3475965.3480470 |
| `li2022incident` | An Intelligent Framework for Timely, Accurate, and Comprehensive Cloud Incident Detection | ACM SIGOPS Operating Systems Review | 2022 | 10.1145/3544497.3544499 |
| `pourjavad2022` | Optimization of the technician routing and scheduling problem for a telecommunication industry | Annals of Operations Research | 2022 | 10.1007/s10479-022-04658-8 |
| `swain2023` | Key Factors in Achieving Service Level Agreements (SLA) for IT Incident Resolution | Information Systems Frontiers | 2023 | 10.1007/s10796-022-10266-5 |
| `sharma2023` | SLA Management in Intent-Driven Service Management Systems | ACM Computing Surveys | 2023 | 10.1145/3589339 |
| `velepucha2023` | A Survey on Microservices Architecture: Principles, Patterns and Migration Challenges | IEEE Access | 2023 | 10.1109/ACCESS.2023.3305687 |
| `oumoussa2024` | Evolution of Microservices Identification in Monolith Decomposition | IEEE Access | 2024 | 10.1109/ACCESS.2024.3365079 |
| `gilbert2012` | Perspectives on the CAP Theorem | Computer | 2012 | 10.1109/MC.2011.389 |
| `abadi2012` | Consistency Tradeoffs in Modern Distributed Database System Design | Computer | 2012 | 10.1109/MC.2012.33 |
| `basiri2016` | Chaos Engineering | IEEE Software | 2016 | 10.1109/MS.2016.60 |
| `rfc9110` | HTTP Semantics | RFC Editor | 2022 | 10.17487/RFC9110 |
| `nist2021abac` | Attribute-based access control for microservices-based applications using a service mesh | NIST SP 800-204B | 2021 | 10.6028/NIST.SP.800-204B |
| `harsh2023murphy` | Murphy: Performance Diagnosis of Distributed Cloud Applications | ACM SIGCOMM | 2023 | 10.1145/3603269.3604877 |
| `li2023identifying` | Identifying Root-Cause Changes for User-Reported Incidents in Online Service Systems | IEEE ISSRE | 2023 | 10.1109/ISSRE59848.2023.00028 |
| `blinowski2022` | Monolithic vs. Microservice Architecture: A Performance and Scalability Evaluation | IEEE Access | 2022 | 10.1109/ACCESS.2022.3152803 |
| `soylemez2022` | Challenges and Solution Directions of Microservice Architectures | Applied Sciences | 2022 | 10.3390/app12115507 |
| `abgaz2023` | Decomposition of Monolith Applications Into Microservices Architectures | IEEE Transactions on Software Engineering | 2023 | 10.1109/TSE.2023.3287297 |
| `bacao2026` | Consistency challenges in event-driven microservices | Computing | 2026 | 10.1007/s00607-026-01701-5 |
| `usman2022` | A Survey on Observability of Distributed Edge & Container-Based Microservices | IEEE Access | 2022 | 10.1109/ACCESS.2022.3193102 |
| `choi2024` | Uncovering Threats in Container Systems | IEEE Access | 2024 | 10.1109/ACCESS.2024.3514751 |
| `zhong2023` | On measuring coupling between microservices | Journal of Systems and Software | 2023 | 10.1016/j.jss.2023.111670 |
| `navarro2025` | Local, Global, and Saga Transactions for SOA Services and Microservices | IEEE Access | 2025 | 10.1109/ACCESS.2025.3566230 |

## Errores de la E1 que quedaron corregidos

| Entrada | Dato de la E1 | Dato real (Crossref) |
|---|---|---|
| `li2022incident` | páginas 54–61 | **1–7** |
| `li2023identifying` | autores Li, Chen, Zhang, Kang, Dang; páginas 28–39 | **Zhao, Jiang, Tao, Zhang, Wu, Jia et al.; páginas 287–297** |
| `basiri2016` | autores Basiri, Blohowiak, Hochstein, Jones, Rosenthal | **Basiri, Behnam, de Rooij, Hochstein, Kosewski, Reynolds, Rosenthal** |

Los tres se detectaron al consultar Crossref, no al comparar contra otra cita. Por eso el
procedimiento es obligatorio para cualquier referencia nueva.

## Archivos

- `crossref/<DOI>.json` — respuesta de Crossref indexada por DOI; la usa `verificar.py`.
- `<clave>.json` — respuesta de Crossref indexada por clave, para revisión manual.
- `verificar.py` — verificador reproducible (sin dependencias externas).
- `../referencias.bib` — bibliografía que consume biblatex.
