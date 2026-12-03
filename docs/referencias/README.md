# Verificación de referencias

Regla del curso: **una sola referencia cuyos datos no correspondan a la obra real anula la
entrega**. La E1 se calificó con cero precisamente por eso. Aquí no se transcribe ningún dato a
mano: el `.bib` se genera desde la respuesta de Crossref y se comprueba con un script.

## Estado al 2 de diciembre de 2026

| Comprobación | Requisito | Estado |
|---|---|---|
| Referencias totales | ≥ 12 | **15** |
| Artículos de revista indexada con DOI | ≥ 6 | **12** |
| Referencias de los últimos cinco años (2021–2026) | ≥ 4 nuevas; total ≥ 12 | **12** (9 de revista + 2 de congreso + 1 informe) |
| Entradas con DOI que coinciden con Crossref | 100 % | **14/14** |
| Datos verificados con `verificar.py` | 0 fallas | **0 fallas** |

## Cómo se generó

1. Para cada obra se consultó `https://api.crossref.org/works/<DOI>` y la respuesta completa se
   guardó en `crossref/<DOI>.json`. Esa respuesta es la evidencia: contiene título, autores,
   revista, volumen, número, páginas y año.
2. El `.bib` se construyó con esos campos, sin escribirlos a mano.
3. `verificar.py` vuelve a leer el `.bib`, consulta Crossref (o la caché) y compara título, primer
   autor, año, volumen, número, páginas y revista. Si algo difiere, termina con código 1.

## Cómo se comprueba

```bash
python docs/referencias/verificar.py            # usa la caché versionada
python docs/referencias/verificar.py --refrescar # vuelve a consultar Crossref
```

Salida esperada:

```
[OK]     gilbert2012          10.1109/mc.2011.389
...
14/14 entradas coinciden con Crossref.
```

## Entradas

| Clave | Obra | Revista / congreso | Año | DOI |
|---|---|---|---|---|
| `gilbert2012` | Perspectives on the CAP Theorem | Computer | 2012 | 10.1109/MC.2011.389 |
| `abadi2012` | Consistency Tradeoffs in Modern Distributed Database System Design | Computer | 2012 | 10.1109/MC.2012.33 |
| `basiri2016` | Chaos Engineering | IEEE Software | 2016 | 10.1109/MS.2016.60 |
| `li2022incident` | An Intelligent Framework for Timely, Accurate, and Comprehensive Cloud Incident Detection | ACM SIGOPS Operating Systems Review | 2022 | 10.1145/3544497.3544499 |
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
| `fastly2021` | Summary of the June 8, 2021 Outage | Informe oficial de Fastly | 2021 | — (URL) |

## Errores de la E1 que quedaron corregidos

| Entrada | Dato de la E1 | Dato real (Crossref) |
|---|---|---|
| `li2022incident` | páginas 54–61 | **1–7** |
| `li2023identifying` | autores Li, Chen, Zhang, Kang, Dang; páginas 28–39 | **Zhao, Jiang, Tao, Zhang, Wu, Jia et al.; páginas 287–297** |
| `basiri2016` | autores Basiri, Blohowiak, Hochstein, Jones, Rosenthal | **Basiri, Behnam, de Rooij, Hochstein, Kosewski, Reynolds, Rosenthal** |

Los tres se detectaron al consultar Crossref, no al comparar contra otra cita. Por eso el
procedimiento es obligatorio para cualquier referencia nueva.

## Archivos

- `crossref/<DOI>.json` — respuesta literal de Crossref para cada DOI (14 archivos).
- `verificar.py` — verificador reproducible.
- `../referencias.bib` — bibliografía que consume biblatex.
